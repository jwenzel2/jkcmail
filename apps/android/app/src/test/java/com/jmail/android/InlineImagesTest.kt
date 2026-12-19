package com.jmail.android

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
}
