package com.jmail.android.pgp

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.safety.Cleaner
import org.jsoup.safety.Safelist

private val LAYOUT = arrayOf("style", "class", "align", "valign", "width", "height", "bgcolor", "color", "dir", "lang", "title")

/** Same rules as the server's sanitizer: no scripts, forms, frames, or anything that loads or navigates by itself. */
private val SAFE = Safelist.relaxed()
    .addTags("style", "font", "center", "hr", "s", "del", "ins", "big", "tt", "address", "abbr", "bdi", "bdo", "mark", "wbr", "section", "article", "header", "footer", "main", "figure", "figcaption")
    .addAttributes(":all", *LAYOUT)
    .addAttributes("font", "face", "size")
    .addAttributes("table", "border", "cellpadding", "cellspacing")
    .addAttributes("img", "border")
    .addProtocols("a", "href", "tel")
    .removeProtocols("a", "href", "ftp")
    .addProtocols("img", "src", "data", "cid")

/**
 * HTML from inside an encrypted or signed message, made safe to show. The
 * server cleans what it can read, but it never sees this.
 */
fun sanitizeHtml(html: String): String {
    val dirty = Jsoup.parse(html)
    // Cleaning keeps only the body, and styles usually sit in the head.
    dirty.head().select("style").reversed().forEach { dirty.body().prependChild(it) }
    val clean = Cleaner(SAFE).clean(dirty).outputSettings(Document.OutputSettings().prettyPrint(false))
    // Images may carry their data, but only as an image.
    clean.select("img[src]").filter {
        val src = it.attr("src").trim().lowercase()
        src.startsWith("data:") && !src.startsWith("data:image/")
    }.forEach { it.removeAttr("src") }
    clean.select("style").forEach { style ->
        style.dataNodes().forEach { it.setWholeData(it.wholeData.replace(Regex("@import\\b[^;<]*;?", RegexOption.IGNORE_CASE), "")) }
    }
    return clean.body().html()
}
