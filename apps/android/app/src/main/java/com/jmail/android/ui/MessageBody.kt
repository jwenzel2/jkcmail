package com.jmail.android.ui

import java.util.Base64
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray

/** An inline (cid:) image part of a message, as listed in its attachments. */
data class InlinePart(val partId: String, val contentId: String, val contentType: String)

private val CID_SRC = Regex("""(src\s*=\s*["'])cid:([^"']+)(["'])""", RegexOption.IGNORE_CASE)

/** Upper bound for inline images embedded into one message, so a huge mail can't exhaust memory. */
private const val MAX_INLINE_BYTES = 5L * 1024 * 1024

private fun normalizeCid(value: String): String = value.trim().removePrefix("<").removeSuffix(">").lowercase()

/** Image parts with a Content-ID, which HTML bodies reference as `cid:`. */
fun inlineParts(attachments: JSONArray?): List<InlinePart> {
    if (attachments == null) return emptyList()
    return (0 until attachments.length()).mapNotNull { index ->
        val part = attachments.optJSONObject(index) ?: return@mapNotNull null
        val contentId = part.optString("contentId").takeIf { it.isNotBlank() && it != "null" } ?: return@mapNotNull null
        val partId = part.optString("partId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        InlinePart(partId, normalizeCid(contentId), part.optString("contentType").ifBlank { "image/png" })
    }
}

/** Content-IDs the HTML body refers to. */
fun referencedCids(html: String): Set<String> =
    CID_SRC.findAll(html).map { normalizeCid(it.groupValues[2]) }.toSet()

/**
 * Replaces `src="cid:…"` with `data:` URIs for the inline images of the message.
 * The WebView blocks network loads (remote images are opt-in), and it can't
 * fetch our authenticated attachment URLs anyway, but `data:` always loads.
 * [download] fetches a part's bytes; images that fail or exceed the size cap stay as they are.
 */
fun embedInlineImages(html: String, parts: List<InlinePart>, download: (String) -> ByteArray): String {
    val wanted = referencedCids(html)
    if (wanted.isEmpty()) return html
    val byCid = parts.filter { it.contentId in wanted && it.contentType.startsWith("image/") }.associateBy { it.contentId }
    var budget = MAX_INLINE_BYTES
    val dataUris = mutableMapOf<String, String>()
    for ((cid, part) in byCid) {
        val bytes = runCatching { download(part.partId) }.getOrNull() ?: continue
        if (bytes.size > budget) continue
        budget -= bytes.size
        dataUris[cid] = "data:${part.contentType};base64," + Base64.getEncoder().encodeToString(bytes)
    }
    if (dataUris.isEmpty()) return html
    return CID_SRC.replace(html) { match ->
        val uri = dataUris[normalizeCid(match.groupValues[2])] ?: return@replace match.value
        "${match.groupValues[1]}$uri${match.groupValues[3]}"
    }
}

/** Wraps sanitized message HTML in a document styled like the web app's message frame. */
fun wrapEmailHtml(html: String): String =
    """
    <!DOCTYPE html>
    <html>
    <head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <style>
      html { background: #ffffff; }
      body { font-family: Roboto, system-ui, sans-serif; margin: 8px; color: #222; word-wrap: break-word; }
      img { max-width: 100%; height: auto; }
      a { color: #2f6fed; }
      pre { white-space: pre-wrap; }
    </style>
    </head>
    <body>$html</body>
    </html>
    """.trimIndent()

/**
 * Renders a message's HTML in a WebView sized to its content.
 *
 * It is meant for a vertically scrolling Column: the WebView doesn't scroll
 * itself, and its height is set from the rendered content height (re-measured
 * as the page and its images finish loading), so long messages are neither cut
 * off nor left blank. JavaScript stays disabled.
 */
@Composable
fun MessageHtmlBody(html: String, showRemoteImages: Boolean, onOpenUrl: (String) -> Unit) {
    val document = remember(html) { wrapEmailHtml(html) }
    var contentHeightDp by remember(html) { mutableIntStateOf(0) }
    AndroidView(
        // Start at 1dp so the first measurement is the content's own height,
        // not the height of a taller viewport.
        modifier = Modifier.fillMaxWidth().height(maxOf(contentHeightDp, 1).dp),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                isVerticalScrollBarEnabled = false
                setBackgroundColor(android.graphics.Color.WHITE)
                with(settings) {
                    javaScriptEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    builtInZoomControls = false
                    setSupportZoom(false)
                    blockNetworkImage = true
                    blockNetworkLoads = true
                }
                fun measure(view: WebView) {
                    // contentHeight is in CSS pixels, which equal dp with width=device-width.
                    val height = view.contentHeight
                    if (height > 0 && height != contentHeightDp) contentHeightDp = height
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        request.url?.let { onOpenUrl(it.toString()) }
                        return true
                    }

                    override fun onPageCommitVisible(view: WebView, url: String?) = measure(view)

                    override fun onPageFinished(view: WebView, url: String?) {
                        measure(view)
                        // Images and web fonts can still change the layout just after load.
                        view.postDelayed({ measure(view) }, 300)
                        view.postDelayed({ measure(view) }, 1200)
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        if (newProgress == 100) measure(view)
                    }
                }
            }
        },
        update = { webView ->
            val signature = "$showRemoteImages:${document.hashCode()}"
            if (webView.tag != signature) {
                webView.tag = signature
                webView.settings.blockNetworkImage = !showRemoteImages
                webView.settings.blockNetworkLoads = !showRemoteImages
                webView.loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
            }
        },
    )
}
