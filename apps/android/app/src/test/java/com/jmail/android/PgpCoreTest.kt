package com.jmail.android

import com.jmail.android.pgp.GetPrivateKeys
import com.jmail.android.pgp.KeyInfo
import com.jmail.android.pgp.KeyState
import com.jmail.android.pgp.OpenedMessage
import com.jmail.android.pgp.PgpBody
import com.jmail.android.pgp.PgpError
import com.jmail.android.pgp.PgpKeyRecord
import com.jmail.android.pgp.Security
import com.jmail.android.pgp.SignatureInfo
import com.jmail.android.pgp.UnlockedKey
import com.jmail.android.pgp.buildEntity
import com.jmail.android.pgp.describeKey
import com.jmail.android.pgp.generateKey
import com.jmail.android.pgp.keyFor
import com.jmail.android.pgp.lockKey
import com.jmail.android.pgp.matchingKeys
import com.jmail.android.pgp.mergeKey
import com.jmail.android.pgp.openInline
import com.jmail.android.pgp.openMessage
import com.jmail.android.pgp.primaryKey
import com.jmail.android.pgp.protectBody
import com.jmail.android.pgp.readKeys
import com.jmail.android.pgp.unlockKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.pgpainless.PGPainless

/**
 * The files in resources/pgp were made with OpenPGP.js as used by the web app ("web-") and GnuPG ("gnu-").
 * Private keys are never among them: those are made anew for every run.
 */
class PgpCoreTest {
    private fun file(name: String): String = javaClass.getResource("/pgp/$name")!!.readText()

    /** Someone else's key, from a file. */
    private fun info(name: String): KeyInfo {
        val public = file("$name-public.asc")
        return describeKey(PgpKeyRecord(readKeys(public.toByteArray()).single().fingerprint, public, null, false, "import"))
    }

    /** A new key of the user's own. */
    private fun ownKey(email: String): KeyInfo =
        generateKey("", email, PASSWORD, 0).let { describeKey(PgpKeyRecord(it.fingerprint, it.publicKey, it.privateKey, true, "generated")) }

    private fun KeyInfo.withoutPrivate(): KeyInfo = describeKey(record.copy(privateKey = null))

    private fun encrypted(to: KeyInfo): String =
        message(protectBody(buildEntity("Secret", emptyList()), Security(encrypt = true), null, listOf(to)))

    private val unlock: GetPrivateKeys = { keys -> keys.map { unlockKey(it.record.privateKey!!, PASSWORD)!! } }

    private fun open(source: String, keyring: List<KeyInfo>, keys: GetPrivateKeys = unlock): OpenedMessage? =
        runBlocking { openMessage(source.toByteArray(Charsets.ISO_8859_1), keyring, keys) }

    /** What the server makes of a body. */
    private fun message(body: PgpBody): String = when (body) {
        is PgpBody.Signed ->
            "Subject: x\r\nContent-Type: multipart/signed; protocol=\"application/pgp-signature\"; boundary=\"o\"\r\n\r\n" +
                "--o\r\n${body.content}\r\n--o\r\nContent-Type: application/pgp-signature\r\n\r\n${body.signature}\r\n--o--\r\n"
        is PgpBody.Encrypted ->
            "Subject: x\r\nContent-Type: multipart/encrypted; protocol=\"application/pgp-encrypted\"; boundary=\"o\"\r\n\r\n" +
                "--o\r\nContent-Type: application/pgp-encrypted\r\n\r\nVersion: 1\r\n" +
                "--o\r\nContent-Type: application/octet-stream\r\n\r\n${body.content}\r\n--o--\r\n"
    }

    @Test
    fun readsWhatTheWebAppWrites() {
        val web = info("web")
        assertEquals(KeyState.Ok, web.state)
        assertTrue(web.canEncrypt)
        assertEquals("Ed25519", web.algorithm)
        assertEquals(listOf("Web User <web@example.org>"), web.userIds)
        assertEquals(listOf("web@example.org"), web.emails)

        val opened = open(file("web-signed.eml"), listOf(info("gnu"), web))!!
        assertEquals("Grüße", opened.text)
        assertEquals("<p>Grüße</p>", opened.html)
        assertEquals("nöte.txt", opened.attachments.single().filename)
        assertEquals("hello", String(opened.attachments.single().bytes))
        assertFalse(opened.encrypted)
        assertEquals(web.fingerprint, (opened.signature as SignatureInfo.Valid).key.fingerprint)

        val clear = runBlocking { openInline(file("web-cleartext.txt"), listOf(web), unlock) }!!
        assertEquals("Hello\n- dashed\nend", clear.text!!.trimEnd().replace("\r\n", "\n"))
        assertTrue(clear.signature is SignatureInfo.Valid)
    }

    @Test
    fun readsGnuPgKeys() {
        val gnu = info("gnu")
        assertTrue(gnu.canEncrypt)
        assertEquals("RSA 3072", gnu.algorithm)
    }

    @Test
    fun readsInlineMessages() {
        val me = ownKey("me@example.org")
        val body = protectBody("Hello", Security(encrypt = true), null, listOf(me)) as PgpBody.Encrypted
        val opened = runBlocking { openInline(body.content, listOf(me), unlock) }!!
        assertEquals("Hello", opened.text)
        assertTrue(opened.encrypted)
    }

    @Test
    fun noticesTampering() {
        val web = info("web")
        val changed = open(file("web-signed.eml").replace("Gr=C3=BC", "Gr=C3=BD"), listOf(web))!!
        assertTrue(changed.signature is SignatureInfo.Invalid)

        val unknown = open(file("web-signed.eml"), listOf(info("gnu")))!!
        assertEquals("0x${web.fingerprint}", (unknown.signature as SignatureInfo.Unknown).search)

        val me = ownKey("me@example.org")
        assertEquals("Secret", open(encrypted(me), listOf(me))!!.text)
        // One changed character of the encrypted data must not go unnoticed.
        val lines = encrypted(me).replace("\r\n", "\n").split("\n").toMutableList()
        val index = lines.indexOfLast { it.length > 50 }
        lines[index] = lines[index].let { (if (it[10] == 'A') 'B' else 'A').let { c -> it.replaceRange(10, 11, c.toString()) } }
        assertThrows(PgpError::class.java) { open(lines.joinToString("\r\n"), listOf(me)) }
    }

    @Test
    fun needsTheRightKey() {
        val me = ownKey("me@example.org")
        val message = encrypted(me)
        assertThrows(PgpError::class.java) { open(message, listOf(ownKey("other@example.org"))) }
        assertThrows(PgpError::class.java) { open(message, listOf(me.withoutPrivate())) }
        assertNull(open(message, listOf(me)) { null })
        assertNull(unlockKey(me.record.privateKey!!, "wrong"))
    }

    @Test
    fun protectsMessages() {
        val keyring = listOf(ownKey("me@example.org"), ownKey("friend@example.org"))
        val (me, friend) = keyring
        val key = runBlocking { unlock(listOf(me)) }!!.single()
        val entity = buildEntity("Grüße\nFrom me \n", emptyList())

        val signed = protectBody(entity, Security(sign = true), key, emptyList()) as PgpBody.Signed
        assertEquals(entity, signed.content)
        assertTrue(Regex("[a-z0-9]{3,20}").matches(signed.hash))
        assertTrue(signed.signature.startsWith("-----BEGIN PGP SIGNATURE-----"))
        assertTrue(open(message(signed), keyring)!!.signature is SignatureInfo.Valid)

        for (hidden in listOf(false, true)) {
            val body = protectBody(entity, Security(sign = true, encrypt = true), key, listOf(me, friend), hidden) as PgpBody.Encrypted
            assertTrue(body.content.startsWith("-----BEGIN PGP MESSAGE-----"))
            for (reader in keyring) {
                val opened = open(message(body), keyring) { unlock(listOf(reader)) }!!
                assertEquals("Grüße\nFrom me \n", opened.text)
                assertEquals(me.fingerprint, (opened.signature as SignatureInfo.Valid).key.fingerprint)
            }
        }
        val unsigned = protectBody(entity, Security(encrypt = true), null, listOf(friend))
        assertTrue(open(message(unsigned), keyring)!!.signature is SignatureInfo.None)
        assertThrows(PgpError::class.java) { protectBody(entity, Security(sign = true), null, emptyList()) }
        assertThrows(PgpError::class.java) { protectBody(entity, Security(encrypt = true), null, emptyList()) }
    }

    @Test
    fun createsKeys() {
        val key = generateKey("Jo Doe", "jo@example.org", PASSWORD, 2)
        val info = describeKey(PgpKeyRecord(key.fingerprint, key.publicKey, key.privateKey, true, "generated"))
        assertEquals(40, key.fingerprint.length)
        assertEquals(key.fingerprint, info.fingerprint)
        assertEquals(listOf("Jo Doe <jo@example.org>"), info.userIds)
        assertTrue(info.canEncrypt)
        assertNotNull(info.expires)
        assertTrue(key.publicKey.startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----"))
        assertTrue(key.privateKey.startsWith("-----BEGIN PGP PRIVATE KEY BLOCK-----"))
        assertNull(describeKey(info.record.copy(publicKey = generateKey("", "a@example.org", PASSWORD, 0).publicKey)).expires)

        assertNull(unlockKey(key.privateKey, "wrong"))
        val relocked = lockKey(unlockKey(key.privateKey, PASSWORD)!!, "another password")
        assertNull(unlockKey(relocked, PASSWORD))
        assertNotNull(unlockKey(relocked, "another password"))
    }

    @Test
    fun importsKeys() {
        val me = ownKey("me@example.org").record
        val both = me.publicKey + "\n" + me.privateKey + "\n" + file("gnu-public.asc")
        val (own, gnu) = readKeys(both.toByteArray())
        assertNotNull(own.privateKey)
        assertNull(own.unprotected)
        assertNull(gnu.privateKey)

        // One without a password has to get one.
        val open: UnlockedKey = unlockKey(own.privateKey!!, PASSWORD)!!
        val bare = PGPainless.asciiArmor(open.ring)
        val imported = readKeys(bare.toByteArray()).single()
        assertNull(imported.privateKey)
        assertNotNull(unlockKey(lockKey(imported.unprotected!!, PASSWORD), PASSWORD))
        assertTrue(readKeys("no key".toByteArray()).isEmpty())
    }

    @Test
    fun choosesKeys() {
        val web = info("web")
        val gnu = info("gnu")
        val me = ownKey("me@example.org")
        assertEquals(web, keyFor("Web User <WEB@example.org>", listOf(gnu, web)))
        assertNull(keyFor("other@example.org", listOf(gnu, web)))
        assertEquals(me, primaryKey(listOf(web, me), null))
        assertNull(primaryKey(listOf(web), web.fingerprint))
        assertEquals(1, matchingKeys(web.record.publicKey, "web@example.org", "x").size)
        assertEquals(1, matchingKeys(web.record.publicKey, "0x${web.shortId}", "x").size)
        assertEquals(0, matchingKeys(web.record.publicKey, "gnu@example.org", "x").size)
        assertEquals(web.record.publicKey, mergeKey(web.record.publicKey, web.record.publicKey))
        assertThrows(IllegalArgumentException::class.java) { mergeKey(web.record.publicKey, gnu.record.publicKey) }
        assertFalse(web.trusted)
    }

    private companion object {
        const val PASSWORD = "some other password"
    }
}
