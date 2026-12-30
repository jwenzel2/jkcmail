package com.jmail.android

import com.jmail.android.ui.hasImages
import com.jmail.android.ui.wrapEmailHtml
import org.junit.Assert.assertFalse
import com.jmail.android.ui.InlinePart
import com.jmail.android.ui.embedInlineImages
import com.jmail.android.ui.referencedCids
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineImagesTest {
    @Test
    fun findsReferencedCids() {
        assertEquals(setOf("logo@x", "pic"), referencedCids("""<img src="cid:logo@x"><img src='CID:pic'>"""))
    }

    @Test
    fun embedsMatchingImagesAsDataUris() {
        val html = """<p><img src="cid:logo@x" alt="Logo"></p><img src="cid:missing">"""
        val parts = listOf(InlinePart("2", "logo@x", "image/png"))
        val out = embedInlineImages(html, parts) { partId ->
            assertEquals("2", partId)
            byteArrayOf(1, 2, 3)
        }
        assertTrue(out.contains("""src="data:image/png;base64,AQID""""))
        assertTrue(out.contains("""src="cid:missing""""))
    }

    @Test
    fun leavesHtmlAloneWhenDownloadFails() {
        val html = """<img src="cid:a">"""
        val out = embedInlineImages(html, listOf(InlinePart("2", "a", "image/gif"))) { error("offline") }
        assertEquals(html, out)
    }

    @Test
    fun blocksEveryImageUntilShown() {
        val html = """<img src="data:image/png;base64,AAAA">"""
        assertTrue(wrapEmailHtml(html, showImages = false, linksEnabled = true).contains("img-src 'none';"))
        assertTrue(wrapEmailHtml(html, showImages = true, linksEnabled = true).contains("img-src http: https: data:;"))
    }

    @Test
    fun disabledLinksIgnoreTaps() {
        assertTrue(wrapEmailHtml("", showImages = false, linksEnabled = false).contains("pointer-events: none"))
        assertFalse(wrapEmailHtml("", showImages = false, linksEnabled = true).contains("pointer-events"))
    }

    @Test
    fun detectsImages() {
        assertTrue(hasImages("""<IMG src="cid:a">"""))
        assertTrue(hasImages("""<td style="background:url(&quot;https://x/a.png&quot;)">"""))
        assertFalse(hasImages("<p>imgs and curls</p>"))
    }
}
