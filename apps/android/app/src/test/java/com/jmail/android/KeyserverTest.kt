package com.jmail.android

import com.jmail.android.pgp.normalizeKeyserver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyserverTest {
    @Test
    fun onlyAcceptsSecureServers() {
        assertEquals("https://keys.openpgp.org", normalizeKeyserver("keys.openpgp.org"))
        assertEquals("https://keys.openpgp.org", normalizeKeyserver(" https://keys.openpgp.org/ "))
        assertEquals("https://keys.example.com:8443", normalizeKeyserver("keys.example.com:8443"))
        listOf("", "http://keys.openpgp.org", "ftp://keys.openpgp.org", "https://user:pass@keys.openpgp.org", "not a server")
            .forEach { assertNull(it, normalizeKeyserver(it)) }
    }
}
