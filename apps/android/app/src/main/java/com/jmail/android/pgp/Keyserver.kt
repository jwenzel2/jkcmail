package com.jmail.android.pgp

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLEncoder

// The phone asks keyservers itself, so the jmail server never has to fetch an
// address a user typed in, nor learns whose keys they look for.

private const val TIMEOUT_MS = 15_000
private const val MAX_ANSWER_BYTES = 5_000_000

const val MAX_KEYSERVERS = 10
val DEFAULT_KEYSERVERS = listOf("https://keys.openpgp.org", "https://keyserver.ubuntu.com").map { Keyserver(it, true) }

data class Keyserver(val url: String, val enabled: Boolean) {
    val host: String get() = url.removePrefix("https://")
}

private val HAS_SCHEME = Regex("^[a-z][a-z0-9+.-]*:(?!\\d)", RegexOption.IGNORE_CASE)
private val KEYSERVER = Regex(
    """(?:https|hkps)://((?:[a-z0-9-]+\.)*[a-z0-9-]+|\[[0-9a-f:]+])(:\d{1,5})?(/[^\s?#]*)?""",
    RegexOption.IGNORE_CASE,
)

/** A keyserver address as entered, normalized: hkps:// and bare host names become https://. */
fun normalizeKeyserver(value: String): String? {
    val trimmed = value.trim()
    // Only encrypted connections: lookups say who the user writes to.
    val match = KEYSERVER.matchEntire(if (HAS_SCHEME.containsMatchIn(trimmed)) trimmed else "https://$trimmed") ?: return null
    val (host, port, path) = match.destructured
    return "https://${host.lowercase()}$port${path.trimEnd('/')}"
}

/** [error] is set when the server could not be asked. */
class ServerAnswer(val server: String, val keys: List<KeyInfo>, val error: String? = null)

private class Answer(val status: Int, val text: String)

private fun request(url: String, contentType: String? = null, body: String? = null): Answer {
    val connection = URI.create(url).toURL().openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        // The default one names the phone's model.
        connection.setRequestProperty("User-Agent", "jmail")
        if (body != null) {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", contentType)
            connection.outputStream.use { it.write(body.toByteArray()) }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        Answer(status, stream?.use { String(it.readAtMost(MAX_ANSWER_BYTES), Charsets.UTF_8) }.orEmpty())
    } finally {
        connection.disconnect()
    }
}

private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

/** Asks one server for an email address or a key ID ("0x…"). Blocks. */
fun askKeyserver(server: String, search: String): ServerAnswer =
    try {
        val answer = request("$server/pks/lookup?op=get&options=mr&search=${encode(search)}")
        when {
            answer.status == 404 -> ServerAnswer(server, emptyList())
            answer.status !in 200..299 -> ServerAnswer(server, emptyList(), "answered with an error (${answer.status})")
            else -> ServerAnswer(server, matchingKeys(answer.text, search, server))
        }
    } catch (_: SocketTimeoutException) {
        ServerAnswer(server, emptyList(), "took too long to answer")
    } catch (_: IllegalStateException) {
        ServerAnswer(server, emptyList(), "sent too much data")
    } catch (_: Exception) {
        ServerAnswer(server, emptyList(), "could not be reached")
    }

/** Uploads a public key. Returns what the user should know or do next. Blocks. */
fun publishKey(server: String, armored: String, email: String): String {
    fun post(path: String, contentType: String, body: String): String {
        val answer = request("$server$path", contentType, body)
        if (answer.status !in 200..299) throw PgpError("The keyserver answered with an error (${answer.status}).")
        return answer.text
    }
    if (URI.create(server).host == "keys.openpgp.org") {
        // This server publishes an address only after its owner confirms it.
        val upload = JSONObject(post("/vks/v1/upload", "application/json", JSONObject().put("keytext", armored).toString()))
        if (upload.optJSONObject("status")?.optString(email) == "published") return "Your key is already published there."
        val verify = JSONObject().put("token", upload.optString("token")).put("addresses", JSONArray().put(email))
        post("/vks/v1/request-verify", "application/json", verify.toString())
        return "Uploaded. Open the confirmation email sent to $email to finish."
    }
    post("/pks/add", "application/x-www-form-urlencoded", "keytext=${encode(armored)}")
    return "Your key was uploaded."
}
