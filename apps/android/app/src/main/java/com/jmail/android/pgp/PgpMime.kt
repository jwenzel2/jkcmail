package com.jmail.android.pgp

import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.Base64
import java.util.UUID

// Just enough MIME for PGP/MIME: building the part that gets signed or
// encrypted, and reading received ones. A counterpart of the web app's
// pgp/mime.ts. Raw messages are handled as "binary strings", one character per
// byte, so that signed bytes are never changed by decoding them.

private const val CRLF = "\r\n"

fun ByteArray.toBinary(): String = String(this, Charsets.ISO_8859_1)

fun String.binaryToBytes(): ByteArray = toByteArray(Charsets.ISO_8859_1)

/** A file inside a message, at hand rather than on the server. */
class MimeFile(val filename: String, val contentType: String, val bytes: ByteArray)

// ---- Building --------------------------------------------------------------

/** Quoted-printable: ASCII lines of at most 76 characters with no trailing spaces. */
fun quotedPrintable(text: String): String =
    text.replace(Regex("\r\n?"), "\n").split("\n").joinToString(CRLF) { line ->
        val out = StringBuilder()
        var length = 0
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val next = index + Character.charCount(codePoint)
            val plain =
                (codePoint in '!'.code..'~'.code && codePoint != '='.code) ||
                    ((codePoint == ' '.code || codePoint == '\t'.code) && next != line.length)
            // "From " and "." at the start of a line get rewritten by some servers.
            val risky = length == 0 && (codePoint == '.'.code || codePoint == 'F'.code)
            val char = line.substring(index, next)
            val piece = if (plain && !risky) char else char.toByteArray().joinToString("") { "=%02X".format(it.toInt() and 0xff) }
            if (length + piece.length > 75) {
                out.append('=').append(CRLF)
                length = 0
            }
            out.append(piece)
            length += piece.length
            index = next
        }
        out
    }

private fun filePart(file: MimeFile): String {
    val type = file.contentType.takeIf { Regex("""[\w.+-]+/[\w.+-]+""").matches(it) } ?: "application/octet-stream"
    val ascii = file.filename.replace(Regex("""[^\x20-\x7e]|["\\]"""), "_")
    val encoded = URLEncoder.encode(file.filename, "UTF-8").replace("+", "%20").replace("*", "%2A")
    return listOf(
        "Content-Type: $type; name=\"$ascii\"",
        "Content-Transfer-Encoding: base64",
        "Content-Disposition: attachment; filename=\"$ascii\";$CRLF filename*=UTF-8''$encoded",
        "",
        Base64.getMimeEncoder(76, CRLF.toByteArray()).encodeToString(file.bytes),
    ).joinToString(CRLF)
}

/** The message body as one MIME entity, in ASCII with CRLF line endings. */
fun buildEntity(text: String, attachments: List<MimeFile>): String {
    val body = listOf(
        "Content-Type: text/plain; charset=utf-8",
        "Content-Transfer-Encoding: quoted-printable",
        "",
        quotedPrintable(text),
    ).joinToString(CRLF)
    if (attachments.isEmpty()) return body
    val mark = "----jmail-${UUID.randomUUID()}"
    return buildList {
        add("Content-Type: multipart/mixed; boundary=\"$mark\"")
        add("")
        (listOf(body) + attachments.map(::filePart)).forEach {
            add("--$mark")
            add(it)
        }
        add("--$mark--")
        add("")
    }.joinToString(CRLF)
}

// ---- Reading ---------------------------------------------------------------

class Entity(val headers: Map<String, String>, val body: String) {
    val contentType: HeaderValue get() = parseHeaderValue(headers["content-type"] ?: "text/plain")
}

private val BLANK_LINE = Regex("^\r?\n|\r?\n\r?\n")
private val LINE_BREAK = Regex("\r?\n")
private val FOLD = Regex("\r?\n[ \t]+")

/** Splits an entity into its unfolded headers and its body. */
fun splitEntity(raw: String): Entity {
    // An entity may start with the blank line, having no headers at all.
    val blank = BLANK_LINE.find(raw)
    val block = if (blank == null) raw else raw.substring(0, blank.range.first)
    val headers = mutableMapOf<String, String>()
    for (line in block.replace(FOLD, " ").split(LINE_BREAK)) {
        val colon = line.indexOf(':')
        if (colon < 1) continue
        val name = line.substring(0, colon).trim().lowercase()
        // Two Content-Type headers could make clients disagree on what was signed.
        require(name !in headers || !name.startsWith("content-")) { "Repeated $name header" }
        headers.getOrPut(name) { line.substring(colon + 1).trim() }
    }
    return Entity(headers, if (blank == null) "" else raw.substring(blank.range.last + 1))
}

/** A header such as Content-Type: a value with parameters. */
class HeaderValue(val value: String, val params: Map<String, String>)

private val PARAMETER = Regex(""";\s*([\w*-]+)\s*=\s*(?:"((?:[^"\\]++|\\.)*+)"|([^\s;]*))""")

fun parseHeaderValue(header: String): HeaderValue {
    val params = mutableMapOf<String, String>()
    for (match in PARAMETER.findAll(header)) {
        val quoted = match.groups[2]?.value
        val text = quoted?.replace(Regex("""\\(.)"""), "$1") ?: match.groupValues[3]
        params.getOrPut(match.groupValues[1].lowercase()) { text }
    }
    return HeaderValue(header.substringBefore(';').trim().lowercase(), params)
}

/** The raw parts of a multipart body. The line break before a boundary belongs to the boundary. */
fun splitParts(body: String, mark: String): List<String> {
    val delimiter = Regex("(?:^|\r?\n)--${Regex.escape(mark)}(--)?[ \t]*(?=\r?\n|$)")
    val parts = mutableListOf<String>()
    var start = -1
    for (match in delimiter.findAll(body)) {
        if (start != -1) parts += body.substring(start, match.range.first).replaceFirst(Regex("^\r?\n"), "")
        if (match.groups[1] != null) return parts
        start = match.range.last + 1
    }
    throw IllegalArgumentException("Incomplete message")
}

private fun decodeBody(entity: Entity): String =
    when (entity.headers["content-transfer-encoding"]?.lowercase()) {
        "base64" -> Base64.getMimeDecoder().decode(entity.body.replace(Regex("[^A-Za-z0-9+/=]"), "")).toBinary()
        "quoted-printable" -> decodeQuoted(entity.body.replace(Regex("=[ \t]*\r?\n"), ""), '=')
        else -> entity.body
    }

/** Replaces every escape character followed by two hex digits with that byte. */
private fun decodeQuoted(text: String, escape: Char): String =
    // The lambda's result is inserted literally, so "$" and "\\" need no escaping.
    Regex("${Regex.escape(escape.toString())}([0-9A-Fa-f]{2})").replace(text) { it.groupValues[1].toInt(16).toChar().toString() }

sealed interface PgpParts {
    class Signed(val content: String, val signature: String) : PgpParts
    class Encrypted(val message: String) : PgpParts
}

/**
 * The parts of a PGP/MIME entity, or null if it isn't one. Anything but the
 * exact structure of RFC 3156 is refused, so that extra parts can't pass for
 * something that was signed or encrypted.
 */
fun pgpParts(raw: String): PgpParts? {
    val entity = splitEntity(raw)
    val type = entity.contentType
    if (type.value != "multipart/signed" && type.value != "multipart/encrypted") return null
    val parts = splitParts(entity.body, type.params["boundary"].orEmpty())
    require(parts.size == 2) { "Unexpected message structure" }
    val (first, second) = parts
    if (type.value == "multipart/signed") {
        val signature = splitEntity(second)
        if (signature.contentType.value != "application/pgp-signature") return null
        return PgpParts.Signed(first, decodeBody(signature))
    }
    if (splitEntity(first).contentType.value != "application/pgp-encrypted") return null
    return PgpParts.Encrypted(decodeBody(splitEntity(second)))
}

enum class PgpKind { Signed, Encrypted }

/** PGP data pasted straight into a text message, as some clients still do. */
fun inlinePgp(text: String?): PgpKind? {
    val body = text?.trim().orEmpty()
    return when {
        body.startsWith("-----BEGIN PGP MESSAGE-----") && body.endsWith("-----END PGP MESSAGE-----") -> PgpKind.Encrypted
        body.startsWith("-----BEGIN PGP SIGNED MESSAGE-----") && body.endsWith("-----END PGP SIGNATURE-----") -> PgpKind.Signed
        else -> null
    }
}

// ---- Contents ----------------------------------------------------------------

/** What there is to show of a MIME entity. */
class MimeContent(val html: String?, val text: String?, val attachments: List<MimeFile>)

private class Leaf(val type: String, val bytes: ByteArray, val name: String?, val contentId: String?, val charset: String?, val attached: Boolean)

private const val MAX_NESTING = 30

private fun charsetOf(name: String?): Charset =
    name?.let { runCatching { Charset.forName(it.trim()) }.getOrNull() } ?: Charsets.UTF_8

private val ENCODED_WORD = Regex("""=\?([^?\s]+)\?([bBqQ])\?([^?\s]*)\?=""")

/** RFC 2047 encoded words, as used in file names. */
private fun decodeWords(text: String): String =
    text.replace(Regex("""(\?=)\s+(=\?)"""), "$1$2").let { joined ->
        val out = StringBuilder()
        var last = 0
        for (match in ENCODED_WORD.findAll(joined)) {
            val (charset, encoding, data) = match.destructured
            val decoded = runCatching {
                val bytes =
                    if (encoding.equals("b", ignoreCase = true)) Base64.getMimeDecoder().decode(data)
                    else decodeQuoted(data.replace('_', ' '), '=').binaryToBytes()
                String(bytes, charsetOf(charset.substringBefore('*')))
            }.getOrDefault(match.value)
            out.append(joined, last, match.range.first).append(decoded)
            last = match.range.last + 1
        }
        out.append(joined, last, joined.length).toString()
    }

/** A parameter that may be encoded or split up as in RFC 2231, such as a file name. */
private fun HeaderValue.text(name: String): String? {
    val pieces = StringBuilder()
    var charset: String? = null
    fun decode(value: String, first: Boolean): String {
        var data = value
        if (first && data.count { it == '\'' } >= 2) {
            charset = data.substringBefore('\'')
            data = data.substringAfter('\'').substringAfter('\'')
        }
        return decodeQuoted(data, '%')
    }
    params["$name*"]?.let { return String(decode(it, true).binaryToBytes(), charsetOf(charset)) }
    var index = 0
    while (index < 100) {
        val plain = params["$name*$index"]
        val encoded = params["$name*$index*"]
        if (plain == null && encoded == null) break
        pieces.append(encoded?.let { decode(it, index == 0) } ?: plain)
        index++
    }
    if (index > 0) return String(pieces.toString().binaryToBytes(), charsetOf(charset))
    val plain = params[name] ?: return null
    // Some clients send raw UTF-8 here.
    return decodeWords(String(plain.binaryToBytes(), Charsets.UTF_8))
}

private fun collect(raw: String, depth: Int, into: MutableList<Leaf>) {
    require(depth <= MAX_NESTING) { "The message is nested too deeply" }
    val entity = splitEntity(raw)
    val type = entity.contentType
    val boundary = type.params["boundary"]
    if (type.value.startsWith("multipart/") && boundary != null) {
        splitParts(entity.body, boundary).forEach { collect(it, depth + 1, into) }
        return
    }
    val disposition = entity.headers["content-disposition"]?.let(::parseHeaderValue)
    into += Leaf(
        type = type.value,
        bytes = decodeBody(entity).binaryToBytes(),
        name = disposition?.text("filename") ?: type.text("name"),
        contentId = entity.headers["content-id"]?.trim()?.removePrefix("<")?.removeSuffix(">"),
        charset = type.params["charset"],
        attached = disposition?.value == "attachment",
    )
}

/**
 * Turns a verified or decrypted MIME entity into something to show. Images the
 * HTML refers to by Content-ID become part of it. The HTML is not yet safe.
 */
fun readContent(raw: String): MimeContent {
    val leaves = mutableListOf<Leaf>().also { collect(raw, 0, it) }
    val texts = leaves.filter { !it.attached && it.name == null && it.type == "text/plain" }
    val htmls = leaves.filter { !it.attached && it.name == null && it.type == "text/html" }
    val decode = { leaf: Leaf -> String(leaf.bytes, charsetOf(leaf.charset)).replace("\r\n", "\n") }
    var html = htmls.takeIf { it.isNotEmpty() }?.joinToString("\n", transform = decode)
    val text = texts.takeIf { it.isNotEmpty() }?.joinToString("\n", transform = decode)

    val attachments = mutableListOf<MimeFile>()
    for (leaf in leaves - texts.toSet() - htmls.toSet()) {
        val cid = leaf.contentId
        val current = html
        if (cid != null && current != null && "cid:$cid" in current && Regex("""image/[\w.+-]+""").matches(leaf.type)) {
            html = current.replace("cid:$cid", "data:${leaf.type};base64,${Base64.getEncoder().encodeToString(leaf.bytes)}")
            continue
        }
        if (leaf.bytes.isEmpty()) continue
        attachments += MimeFile(leaf.name?.ifBlank { null } ?: "attachment", leaf.type.ifBlank { "application/octet-stream" }, leaf.bytes)
    }
    return MimeContent(html, text, attachments)
}

/** Copies at most [limit] bytes, so that a tiny message can't expand without end. */
fun java.io.InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val count = read(buffer)
        if (count < 0) return out.toByteArray()
        check(out.size() + count <= limit) { "The data is too large." }
        out.write(buffer, 0, count)
    }
}
