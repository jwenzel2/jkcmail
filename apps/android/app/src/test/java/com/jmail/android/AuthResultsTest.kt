package com.jmail.android

import com.jmail.android.mail.authSummary
import com.jmail.android.mail.parseHeaders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthResultsTest {
    @Test
    fun unfoldsHeaders() {
        val headers = parseHeaders("Subject: Hello\r\n  world\r\nFrom: a@b.c\r\n")
        assertEquals("subject" to "Hello world", headers[0])
        assertEquals("from" to "a@b.c", headers[1])
    }

    @Test
    fun passingMessageHasNoFailure() {
        val raw = "Authentication-Results: mx.example.com;\r\n" +
            "\tdkim=pass header.d=example.org;\r\n\tspf=pass smtp.mailfrom=example.org;\r\n\tdmarc=pass (policy=reject) header.from=example.org\r\n" +
            "From: x@example.org\r\n"
        val summary = authSummary(raw)
        assertFalse(summary.hasFailure)
        assertEquals(listOf("dmarc", "dkim", "spf"), summary.checks.map { it.method })
    }

    @Test
    fun dmarcFailureIsFlagged() {
        val raw = "Authentication-Results: mx.example.com; dkim=none; spf=softfail smtp.mailfrom=bank.test; dmarc=fail header.from=bank.test\r\n"
        val summary = authSummary(raw)
        assertTrue(summary.hasFailure)
        assertEquals(setOf("dmarc", "spf"), summary.failures.map { it.method }.toSet())
    }

    @Test
    fun onlyTopmostHeaderIsTrusted() {
        // A sender-forged header further down must not hide our server's failing verdict.
        val raw = "Authentication-Results: mx.example.com; dmarc=fail header.from=bank.test\r\n" +
            "Received: from somewhere\r\n" +
            "Authentication-Results: forged; dmarc=pass; dkim=pass; spf=pass\r\n"
        assertTrue(authSummary(raw).hasFailure)
    }

    @Test
    fun anyPassingDkimSignatureWins() {
        val raw = "Authentication-Results: mx; dkim=fail header.d=a.test; dkim=pass header.d=b.test\r\n"
        assertFalse(authSummary(raw).hasFailure)
    }

    @Test
    fun commentsCannotFakeResults() {
        val raw = "Authentication-Results: mx; dmarc=fail (dmarc=pass) header.from=x.test\r\n"
        assertTrue(authSummary(raw).hasFailure)
    }

    @Test
    fun fallsBackToRspamdSymbols() {
        val raw = "X-Spamd-Result: default: False [7.10 / 15.00]; DMARC_POLICY_REJECT(2.00)[bank.test : No valid SPF, No valid DKIM,reject]; R_SPF_FAIL(1.00)[-all]; R_DKIM_NA(0.00)[]\r\n"
        val summary = authSummary(raw)
        assertTrue(summary.hasFailure)
        assertEquals("Rspamd", summary.source)
    }

    @Test
    fun noHeadersMeansNoWarning() {
        assertFalse(authSummary("From: a@b.c\r\n").hasFailure)
    }
}
