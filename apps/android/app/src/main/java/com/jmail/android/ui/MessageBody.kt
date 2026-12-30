package com.jmail.android.ui

import java.util.Base64
import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.textclassifier.TextClassifier
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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

private val HAS_IMAGES = Regex("""<img\b|\burl\(""", RegexOption.IGNORE_CASE)

/** Whether the body has any images (remote or embedded) that "Show images" would reveal. */
fun hasImages(html: String): Boolean = HAS_IMAGES.containsMatchIn(html)

/**
 * Wraps sanitized message HTML in a document styled like the web app's message
 * frame. The CSP blocks every image, embedded ones included, unless
 * [showImages] is set. With [linksEnabled] off, links look and act like text.
 */
fun wrapEmailHtml(html: String, showImages: Boolean, linksEnabled: Boolean): String {
    val imageSources = if (showImages) "http: https: data:" else "'none'"
    val linkStyle =
        if (linksEnabled) {
            "a { color: #2f6fed; }"
        } else {
            "a, a * { color: inherit !important; text-decoration: none !important; pointer-events: none !important; }"
        }
    return """
    <!DOCTYPE html>
    <html>
    <head>
    <meta charset="utf-8">
    <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src $imageSources; style-src 'unsafe-inline'; font-src data:;">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <style>
      html { background: #ffffff; }
      body { font-family: Roboto, system-ui, sans-serif; margin: 8px; color: #222; word-wrap: break-word; }
      img { max-width: 100%; height: auto; }
      $linkStyle
      pre { white-space: pre-wrap; }
    </style>
    </head>
    <body>$html</body>
    </html>
    """.trimIndent()
}

/**
 * A WebView for a message inside a vertically scrolling parent. At its normal
 * size the parent scrolls it. A pinch zooms it, and while it is zoomed in it
 * handles drags itself, passing on to [scrollParent] whatever goes past its
 * top or bottom edge, so the rest of the message stays reachable.
 */
private class MessageWebView(context: Context) : WebView(context) {
    var scrollParent: (Float) -> Unit = {}
    private var ownsGesture = false
    private var startTop = 0f

    private fun zoomedIn(): Boolean = computeVerticalScrollRange() > height + 2 * resources.displayMetrics.density

    // JavaScript is off and links are ordinary WebView clicks; nothing to forward to performClick.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val top = event.rawY - event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startTop = top
                ownsGesture = zoomedIn()
            }
            MotionEvent.ACTION_POINTER_DOWN -> ownsGesture = true
        }
        if (!ownsGesture) return super.onTouchEvent(event)
        parent?.requestDisallowInterceptTouchEvent(true)
        // Scrolling the parent moves this view under the finger. Report touches
        // relative to where the view was when the gesture began, or the drag
        // would cancel itself out.
        val steady = MotionEvent.obtain(event).apply { offsetLocation(0f, top - startTop) }
        return try {
            super.onTouchEvent(steady)
        } finally {
            steady.recycle()
        }
    }

    override fun overScrollBy(
        deltaX: Int,
        deltaY: Int,
        scrollX: Int,
        scrollY: Int,
        scrollRangeX: Int,
        scrollRangeY: Int,
        maxOverScrollX: Int,
        maxOverScrollY: Int,
        isTouchEvent: Boolean,
    ): Boolean {
        val target = scrollY + deltaY
        val past = target - target.coerceIn(0, maxOf(scrollRangeY, 0))
        if (ownsGesture && past != 0) scrollParent(past.toFloat())
        return super.overScrollBy(
            deltaX, deltaY, scrollX, scrollY, scrollRangeX, scrollRangeY, maxOverScrollX, maxOverScrollY, isTouchEvent,
        )
    }
}

/**
 * Renders a message's HTML in a WebView sized to its content.
 *
 * It is meant for a Column scrolled by [scrollState]: the WebView's height is
 * set from the rendered content height (re-measured as the page and its images
 * finish loading), so long messages are neither cut off nor left blank. Pinch
 * to zoom; see [MessageWebView]. JavaScript stays disabled.
 */
@Composable
fun MessageHtmlBody(
    html: String,
    showImages: Boolean,
    linksEnabled: Boolean,
    scrollState: ScrollState,
    onOpenUrl: (String) -> Unit,
) {
    val document = remember(html, showImages, linksEnabled) { wrapEmailHtml(html, showImages, linksEnabled) }
    // Not keyed on the document: the view and its callbacks outlive a reload.
    var contentHeightDp by remember { mutableIntStateOf(0) }
    val canOpenLinks by rememberUpdatedState(linksEnabled)
    val openUrl by rememberUpdatedState(onOpenUrl)
    AndroidView(
        // Start at 1dp so the first measurement is the content's own height,
        // not the height of a taller viewport.
        modifier = Modifier.fillMaxWidth().height(maxOf(contentHeightDp, 1).dp),
        factory = { context ->
            MessageWebView(context).apply {
                scrollParent = { scrollState.dispatchRawDelta(it) }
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
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    // Honor the viewport tag, so a wide message can also be zoomed out to fit.
                    useWideViewPort = true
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
                        if (canOpenLinks) request.url?.let { openUrl(it.toString()) }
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
            val signature = document.hashCode()
            if (webView.tag != signature) {
                webView.tag = signature
                webView.settings.blockNetworkImage = !showImages
                webView.settings.blockNetworkLoads = !showImages
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    // Otherwise selecting an address offers to open it.
                    webView.setTextClassifier(if (linksEnabled) null else TextClassifier.NO_OP)
                }
                webView.loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
            }
        },
    )
}
