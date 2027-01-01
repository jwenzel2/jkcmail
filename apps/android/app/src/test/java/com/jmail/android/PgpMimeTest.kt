package com.jmail.android

import com.jmail.android.pgp.MimeFile
import com.jmail.android.pgp.PgpKind
import com.jmail.android.pgp.PgpParts
import com.jmail.android.pgp.buildEntity
import com.jmail.android.pgp.inlinePgp
import com.jmail.android.pgp.pgpParts
import com.jmail.android.pgp.quotedPrintable
import com.jmail.android.pgp.readContent
import com.jmail.android.pgp.sanitizeHtml
import com.jmail.android.pgp.splitParts
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PgpMimeTest {
    @Test
    fun quotedPrintableIsSafeToSign() {
        val text = "From here\n.dot\ntrailing \nünï 😀 = " + "x".repeat(200)
        val encoded = quotedPrintable(text)
        encoded.split("\r\n").forEach {
            assertTrue(it.length <= 76)
            assertFalse(it.endsWith(" "))
        }
        assertTrue(encoded.all { it.code in 0x20..0x7e || it == '\r' || it == '\n' })
        assertTrue(encoded.startsWith("=46rom here\r\n=2Edot\r\ntrailing=20\r\n"))
    }

    @Test
    fun entityRoundTrips() {
        val text = "Grüße\n\nFrom me 😀 \n" + "long ".repeat(60)
        val bytes = ByteArray(5000) { it.toByte() }
        val entity = buildEntity(text, listOf(MimeFile("Übersicht \"1\" + 100%.bin", "application/x-test", bytes)))
        assertTrue(entity.all { it.code < 0x7f })
        assertFalse(Regex("(?<!\r)\n|\r(?!\n)").containsMatchIn(entity))
        val content = readContent(entity)
        assertEquals(text, content.text)
        assertNull(content.html)
        val file = content.attachments.single()
        assertEquals("Übersicht \"1\" + 100%.bin", file.filename)
        assertEquals("application/x-test", file.contentType)
        assertArrayEquals(bytes, file.bytes)
    }

    @Test
    fun embedsImagesTheHtmlRefersTo() {
        val raw = listOf(
            "Content-Type: multipart/related; boundary=r", "",
            "--r", "Content-Type: text/html; charset=iso-8859-1", "", "<img src=\"cid:a@b\"> \u00fc",
            "--r", "Content-Type: image/png", "Content-ID: <a@b>", "Content-Transfer-Encoding: base64", "", "AAEC",
            "--r", "Content-Type: application/pdf; name=\"=?utf-8?B?w7wucGRm?=\"", "", "%PDF",
            "--r--", "",
        ).joinToString("\r\n")
        val content = readContent(raw)
        assertEquals("<img src=\"data:image/png;base64,AAEC\"> ü", content.html)
        assertEquals("ü.pdf", content.attachments.single().filename)
    }

    @Test
    fun refusesUnexpectedStructures() {
        fun signed(vararg parts: String) =
            "Content-Type: multipart/signed; protocol=\"application/pgp-signature\"; boundary=b\r\n\r\n" +
                parts.joinToString("") { "--b\r\n$it\r\n" } + "--b--\r\n"
        val text = "Content-Type: text/plain\r\n\r\nhi"
        val signature = "Content-Type: application/pgp-signature\r\n\r\nSIG"
        val parts = pgpParts(signed(text, signature)) as PgpParts.Signed
        assertEquals(text, parts.content)
        assertEquals("SIG", parts.signature)
        assertThrows(IllegalArgumentException::class.java) { pgpParts(signed(text, signature, text)) }
        assertThrows(IllegalArgumentException::class.java) { pgpParts(signed(text, signature).removeSuffix("--b--\r\n")) }
        assertThrows(IllegalArgumentException::class.java) { pgpParts("Content-Type: text/html\r\n" + signed(text, signature)) }
        assertNull(pgpParts(signed(text, text)))
        assertNull(pgpParts(text))
    }

    @Test
    fun splitsEmptyParts() {
        assertEquals(listOf("", "x"), splitParts("--b\r\n\r\n--b\r\nx\r\n--b--", "b"))
    }

    @Test
    fun findsInlinePgp() {
        assertEquals(PgpKind.Encrypted, inlinePgp("\n-----BEGIN PGP MESSAGE-----\n\nx\n-----END PGP MESSAGE-----\n"))
        assertEquals(PgpKind.Signed, inlinePgp("-----BEGIN PGP SIGNED MESSAGE-----\nx\n-----END PGP SIGNATURE-----"))
        assertNull(inlinePgp("See:\n-----BEGIN PGP MESSAGE-----\n\nx\n-----END PGP MESSAGE-----"))
        assertNull(inlinePgp(null))
    }

    @Test
    fun cleansHtml() {
        val html = sanitizeHtml(
            """<html><head><meta http-equiv="refresh" content="0;url=https://evil.example"><base href="https://evil.example">
            <style>@import url(https://evil.example/a.css); p { color: red }</style></head>
            <body onload="x()"><p style="color:blue" onclick="x()">Hi</p><script>alert(1)</script><iframe src="https://evil.example"></iframe>
            <form action="https://evil.example"><input name="a"><button>Go</button></form>
            <a href="javascript:x()">bad</a><a href="https://ok.example/">good</a>
            <img src="https://ok.example/a.png"><img src="data:text/html,x" alt="b"><img src="data:image/png;base64,AAEC"></body></html>""",
        )
        listOf("evil", "script", "onload", "onclick", "meta", "form", "input", "button", "iframe", "text/html", "@import").forEach {
            assertFalse("$it in $html", it in html)
        }
        listOf("p { color: red }", "style=\"color:blue\"", "https://ok.example/\"", "https://ok.example/a.png", "data:image/png;base64,AAEC").forEach {
            assertTrue("$it in $html", it in html)
        }
    }
}
