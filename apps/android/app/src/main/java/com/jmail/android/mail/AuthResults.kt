package com.jmail.android.mail

/** Outcome of one sender-authentication check (DMARC, DKIM or SPF). */
data class AuthCheck(val method: String, val result: String) {
    val failed: Boolean get() = result in FAILING
}

/**
 * Sender authentication for a message, read from the headers our own mail
 * server added: the topmost Authentication-Results header (headers are
 * prepended, so anything below it may have been forged by the sender), or
 * Rspamd's X-Spamd-Result symbols when that header is missing.
 */
data class AuthSummary(val checks: List<AuthCheck>, val source: String?) {
    val failures: List<AuthCheck> get() = checks.filter { it.failed }
    val hasFailure: Boolean get() = failures.isNotEmpty()
}

private val FAILING = setOf("fail", "softfail", "permerror", "reject", "quarantine")
private val METHODS = listOf("dmarc", "dkim", "spf")

/** Splits raw RFC 5322 headers into (lowercased name, unfolded value), in order. */
fun parseHeaders(raw: String): List<Pair<String, String>> {
    val result = mutableListOf<Pair<String, String>>()
    var name: String? = null
    val value = StringBuilder()
    fun flush() {
        name?.let { result += it.lowercase() to value.toString().trim() }
        name = null
        value.setLength(0)
    }
    for (line in raw.replace("\r\n", "\n").split('\n')) {
        if (line.isEmpty()) {
            if (name != null) flush()
            continue
        }
        if ((line[0] == ' ' || line[0] == '\t') && name != null) {
            value.append(' ').append(line.trim())
            continue
        }
        flush()
        val colon = line.indexOf(':')
        if (colon <= 0) continue
        name = line.substring(0, colon).trim()
        value.append(line.substring(colon + 1).trim())
    }
    flush()
    return result
}

/** Results per method in an Authentication-Results value; for repeated methods (several DKIM signatures) a pass wins. */
fun parseAuthenticationResults(value: String): List<AuthCheck> {
    // Drop comments like "(signature was verified)" so they can't fake a result.
    val clean = value.replace(Regex("\\([^)]*\\)"), " ")
    val byMethod = linkedMapOf<String, MutableList<String>>()
    Regex("(?i)\\b(dmarc|dkim|spf)\\s*=\\s*([a-z]+)").findAll(clean).forEach { match ->
        byMethod.getOrPut(match.groupValues[1].lowercase()) { mutableListOf() } += match.groupValues[2].lowercase()
    }
    return METHODS.mapNotNull { method ->
        val results = byMethod[method] ?: return@mapNotNull null
        val result = when {
            "pass" in results -> "pass"
            else -> results.first()
        }
        AuthCheck(method, result)
    }
}

/** Failed checks named by Rspamd symbols in an X-Spamd-Result value. */
fun parseSpamdResult(value: String): List<AuthCheck> {
    val symbols = Regex("([A-Z0-9_]+)\\s*\\(").findAll(value).map { it.groupValues[1] }.toSet()
    val checks = mutableListOf<AuthCheck>()
    when {
        "DMARC_POLICY_REJECT" in symbols -> checks += AuthCheck("dmarc", "reject")
        "DMARC_POLICY_QUARANTINE" in symbols -> checks += AuthCheck("dmarc", "quarantine")
        "DMARC_POLICY_SOFTFAIL" in symbols -> checks += AuthCheck("dmarc", "fail")
        "DMARC_POLICY_ALLOW" in symbols -> checks += AuthCheck("dmarc", "pass")
    }
    when {
        "R_DKIM_REJECT" in symbols -> checks += AuthCheck("dkim", "fail")
        "R_DKIM_ALLOW" in symbols -> checks += AuthCheck("dkim", "pass")
    }
    when {
        "R_SPF_FAIL" in symbols -> checks += AuthCheck("spf", "fail")
        "R_SPF_SOFTFAIL" in symbols -> checks += AuthCheck("spf", "softfail")
        "R_SPF_ALLOW" in symbols -> checks += AuthCheck("spf", "pass")
    }
    return checks
}

fun authSummary(rawHeaders: String): AuthSummary {
    val headers = parseHeaders(rawHeaders)
    headers.firstOrNull { it.first == "authentication-results" }?.let { (_, value) ->
        val checks = parseAuthenticationResults(value)
        if (checks.isNotEmpty()) return AuthSummary(checks, "Authentication-Results")
    }
    headers.firstOrNull { it.first == "x-spamd-result" }?.let { (_, value) ->
        val checks = parseSpamdResult(value)
        if (checks.isNotEmpty()) return AuthSummary(checks, "Rspamd")
    }
    return AuthSummary(emptyList(), null)
}

fun authMethodLabel(method: String): String = when (method) {
    "dmarc" -> "DMARC"
    "dkim" -> "DKIM"
    "spf" -> "SPF"
    else -> method.uppercase()
}
