package com.jmail.android.pgp

import org.bouncycastle.openpgp.PGPEncryptedDataList
import org.bouncycastle.openpgp.PGPException
import org.bouncycastle.openpgp.PGPKeyRing
import org.bouncycastle.openpgp.PGPPublicKeyEncryptedData
import org.bouncycastle.openpgp.PGPPublicKeyRing
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPUtil
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory
import org.pgpainless.PGPainless
import org.pgpainless.algorithm.DocumentSignatureType
import org.pgpainless.algorithm.HashAlgorithm
import org.pgpainless.algorithm.KeyFlag
import org.pgpainless.algorithm.PublicKeyAlgorithm
import org.pgpainless.decryption_verification.ConsumerOptions
import org.pgpainless.decryption_verification.MessageMetadata
import org.pgpainless.decryption_verification.SignatureVerification
import org.pgpainless.encryption_signing.EncryptionOptions
import org.pgpainless.encryption_signing.ProducerOptions
import org.pgpainless.encryption_signing.SigningOptions
import org.pgpainless.key.generation.KeySpec
import org.pgpainless.key.generation.type.KeyType
import org.pgpainless.key.generation.type.eddsa_legacy.EdDSALegacyCurve
import org.pgpainless.key.generation.type.xdh_legacy.XDHLegacySpec
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.key.util.RevocationAttributes
import org.pgpainless.util.Passphrase
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.Date

// Everything secret about OpenPGP happens here, on the phone. A counterpart of
// the web app's pgp/core.ts, whose keys and messages it must stay able to read.

/** Encrypted data can expand enormously; stop before it exhausts memory. */
private const val MAX_DECRYPTED_BYTES = 100 * 1024 * 1024
private const val MAX_KEYS_READ = 200

/** Why something can't be done, in words for the user. */
class PgpError(message: String) : Exception(message)

// ---- Keys --------------------------------------------------------------------

/** A key as the server stores it. */
data class PgpKeyRecord(
    val fingerprint: String,
    val publicKey: String,
    /** Set for the user's own keys; always encrypted with their password. */
    val privateKey: String?,
    val verified: Boolean,
    val source: String,
)

enum class KeyState { Ok, Expired, Revoked, Invalid }

class KeyInfo(
    val record: PgpKeyRecord,
    val key: PGPPublicKeyRing,
    val fingerprint: String,
    /** Names on the key, e.g. "Jo <jo@example.com>". */
    val userIds: List<String>,
    /** Addresses the key's owner has certified, lower-case. */
    val emails: List<String>,
    val created: Instant,
    val expires: Instant?,
    val state: KeyState,
    val canEncrypt: Boolean,
    val algorithm: String,
) {
    /** Has a private key: belongs to the user. */
    val own: Boolean get() = record.privateKey != null
    val trusted: Boolean get() = own || record.verified
    val name: String get() = userIds.firstOrNull() ?: "(no name)"
    val shortId: String get() = fingerprint.takeLast(16).uppercase()

    fun hasKeyId(id: Long): Boolean = key.publicKeys.asSequence().any { it.keyID == id }
}

private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

private val EMAIL = Regex("""[^\s@<>]+@[^\s@<>]+""")

/** The address in a name like "Jo <jo@example.com>", lower-case. */
fun emailOf(value: String): String? {
    val address = if (value.trimEnd().endsWith(">")) value.substringAfterLast('<').substringBefore('>') else value
    return address.trim().lowercase().takeIf { EMAIL.matches(it) }
}

private fun algorithmName(key: PGPPublicKeyRing): String {
    val primary = key.publicKey
    return when (PublicKeyAlgorithm.fromId(primary.algorithm)) {
        PublicKeyAlgorithm.EDDSA_LEGACY, PublicKeyAlgorithm.ED25519 -> "Ed25519"
        PublicKeyAlgorithm.ED448 -> "Ed448"
        PublicKeyAlgorithm.ECDSA -> "ECDSA"
        PublicKeyAlgorithm.DSA -> "DSA ${primary.bitStrength}"
        PublicKeyAlgorithm.RSA_GENERAL, PublicKeyAlgorithm.RSA_SIGN -> "RSA ${primary.bitStrength}"
        else -> "algorithm ${primary.algorithm}"
    }
}

fun describeKey(record: PgpKeyRecord): KeyInfo {
    val key = readPublicKey(record.publicKey)
    val info = PGPainless.inspectKeyRing(key)
    // Anyone can append a name to a public key; only count those its owner signed.
    val certified = info.validAndExpiredUserIds
    val current = info.validUserIds
    val expires = runCatching { info.primaryKeyExpirationDate }.getOrNull()?.toInstant()
    val selfSigned = info.latestDirectKeySelfSignature != null || certified.isNotEmpty()
    val state = when {
        info.revocationSelfSignature != null -> KeyState.Revoked
        expires != null && expires <= Instant.now() -> KeyState.Expired
        selfSigned && info.isKeyValidlyBound(key.publicKey.keyID) -> KeyState.Ok
        else -> KeyState.Invalid
    }
    val shown = current.ifEmpty { certified }
    return KeyInfo(
        record = record,
        key = key,
        fingerprint = key.publicKey.fingerprint.hex(),
        userIds = (listOfNotNull(info.primaryUserId).filter { it in shown } + shown).distinct().ifEmpty { info.userIds },
        emails = shown.mapNotNull(::emailOf).distinct(),
        created = key.publicKey.creationTime.toInstant(),
        expires = expires,
        state = state,
        canEncrypt = state == KeyState.Ok && canEncryptTo(key),
        algorithm = algorithmName(key),
    )
}

/** Tries it out, so that a key shown as usable never fails when a message is sent. */
private fun canEncryptTo(key: PGPPublicKeyRing): Boolean =
    runCatching { EncryptionOptions.get().setAllowEncryptionWithMissingKeyFlags().addRecipient(key) }.isSuccess

/** The keyring; keys that can't be read are left out rather than breaking the rest. */
fun describeKeys(records: List<PgpKeyRecord>): List<KeyInfo> = records.mapNotNull { runCatching { describeKey(it) }.getOrNull() }

private fun readPublicKey(armored: String): PGPPublicKeyRing =
    PGPainless.readKeyRing().publicKeyRing(armored) ?: throw PgpError("This is not a public key.")

private fun readPrivateKey(armored: String): PGPSecretKeyRing =
    PGPainless.readKeyRing().secretKeyRing(armored) ?: throw PgpError("This is not a private key.")

/** An own key whose password was entered. Lives only in memory. */
class UnlockedKey(internal val ring: PGPSecretKeyRing)

class NewKey(val fingerprint: String, val publicKey: String, val privateKey: String, val revocationCertificate: String)

/** [expiresInYears] is 0 for a key that doesn't expire. */
fun generateKey(name: String, email: String, password: String, expiresInYears: Int): NewKey {
    val userId = if (name.isBlank()) email else "${name.trim()} <$email>"
    val expires = if (expiresInYears == 0) null else Date(System.currentTimeMillis() + (expiresInYears * 365.25 * 86_400_000).toLong())
    // The variant of Curve25519 that GnuPG, Thunderbird and the web app can also use.
    val ring = PGPainless.buildKeyRing()
        .setPrimaryKey(KeySpec.getBuilder(KeyType.EDDSA_LEGACY(EdDSALegacyCurve._Ed25519), KeyFlag.CERTIFY_OTHER, KeyFlag.SIGN_DATA))
        .addSubkey(KeySpec.getBuilder(KeyType.XDH_LEGACY(XDHLegacySpec._X25519), KeyFlag.ENCRYPT_COMMS, KeyFlag.ENCRYPT_STORAGE))
        .addUserId(userId)
        .setExpirationDate(expires)
        .setPassphrase(Passphrase.fromPassword(password))
        .build()
    val revocation = PGPainless.modifyKeyRing(ring).createRevocation(
        SecretKeyRingProtector.unlockAnyKeyWith(Passphrase.fromPassword(password)),
        RevocationAttributes.createKeyRevocation().withReason(RevocationAttributes.Reason.NO_REASON).withoutDescription(),
    )
    val public = PGPainless.extractCertificate(ring)
    return NewKey(
        fingerprint = public.publicKey.fingerprint.hex(),
        publicKey = PGPainless.asciiArmor(public),
        privateKey = PGPainless.asciiArmor(ring),
        revocationCertificate = armorRevocation(revocation),
    )
}

/** A revocation the way GnuPG writes and imports it: as a public key block. */
private fun armorRevocation(revocation: PGPSignature): String {
    val signature = PGPainless.asciiArmor(revocation)
    return signature
        .replace("BEGIN PGP SIGNATURE", "BEGIN PGP PUBLIC KEY BLOCK")
        .replace("END PGP SIGNATURE", "END PGP PUBLIC KEY BLOCK")
        .replaceFirst("\n", "\nComment: This is a revocation certificate\n")
}

/** Decrypts a private key; null if the password is wrong. */
fun unlockKey(armored: String, password: String): UnlockedKey? {
    val ring = readPrivateKey(armored)
    return try {
        UnlockedKey(
            PGPainless.modifyKeyRing(ring)
                .changePassphraseFromOldPassphrase(Passphrase.fromPassword(password))
                .withSecureDefaultSettings()
                .toNoPassphrase()
                .done(),
        )
    } catch (_: PGPException) {
        null
    }
}

fun lockKey(key: UnlockedKey, password: String): String =
    PGPainless.asciiArmor(
        PGPainless.modifyKeyRing(key.ring)
            .changePassphraseFromOldPassphrase(Passphrase.emptyPassphrase())
            .withSecureDefaultSettings()
            .toNewPassphrase(Passphrase.fromPassword(password))
            .done(),
    )

class ImportedKey(
    val fingerprint: String,
    val publicKey: String,
    /** The private key, if there is one and it has a password. */
    val privateKey: String?,
    /** The private key, if it lacks a password. It must get one before it is stored. */
    val unprotected: UnlockedKey?,
)

private val KEY_BLOCK = Regex("""-----BEGIN PGP (PUBLIC|PRIVATE) KEY BLOCK-----[\s\S]*?-----END PGP \1 KEY BLOCK-----""")

private fun readKeyRings(data: ByteArray): List<PGPKeyRing> =
    KEY_BLOCK.findAll(String(data, Charsets.UTF_8)).map { it.value.toByteArray() }.toList().ifEmpty { listOf(data) }
        .flatMap { block ->
            val found = runCatching { PGPainless.readKeyRing().keyRingCollection(ByteArrayInputStream(block), true) }.getOrNull()
                ?: return@flatMap emptyList()
            found.pgpPublicKeyRingCollection.keyRings.asSequence().toList() + found.pgpSecretKeyRingCollection.keyRings.asSequence().toList()
        }.take(MAX_KEYS_READ)

/** Reads every key from pasted text or a file, armored or binary. */
fun readKeys(data: ByteArray): List<ImportedKey> {
    val found = linkedMapOf<String, ImportedKey>()
    for (ring in readKeyRings(data)) {
        val fingerprint = ring.publicKey.fingerprint.hex()
        // A file can hold both halves of a key; the private one includes the public.
        if (ring is PGPSecretKeyRing) {
            val exposed = ring.secretKeys.asSequence().any { it.keyEncryptionAlgorithm == 0 && !it.isPrivateKeyEmpty }
            found[fingerprint] = ImportedKey(
                fingerprint,
                PGPainless.asciiArmor(PGPainless.extractCertificate(ring)),
                if (exposed) null else PGPainless.asciiArmor(ring),
                if (exposed) UnlockedKey(ring) else null,
            )
        } else if (ring is PGPPublicKeyRing && fingerprint !in found) {
            found[fingerprint] = ImportedKey(fingerprint, PGPainless.asciiArmor(ring), null, null)
        }
    }
    return found.values.toList()
}

/** Merges newer signatures, expiry dates and revocations into a key we have. */
fun mergeKey(current: String, update: String): String {
    val key = readPublicKey(current)
    val source = readPublicKey(update)
    require(key.publicKey.fingerprint.contentEquals(source.publicKey.fingerprint)) { "Not the same key" }
    val merged = PGPainless.mergeCertificate(key, source)
    // Armoring again can differ in its comments; an unchanged key should stay the same text.
    return if (merged.encoded.contentEquals(key.encoded)) current else PGPainless.asciiArmor(merged)
}

/** Usable keys found in a keyserver's answer that really match the search. */
fun matchingKeys(armored: String, search: String, source: String): List<KeyInfo> {
    val infos = describeKeys(
        readKeys(armored.toByteArray()).take(20).map { PgpKeyRecord(it.fingerprint, it.publicKey, null, false, source) },
    )
    val id = Regex("0x([0-9a-f]+)", RegexOption.IGNORE_CASE).matchEntire(search)?.groupValues?.get(1)?.lowercase()
    return infos.filter { info ->
        if (id != null) info.key.publicKeys.asSequence().any { it.fingerprint.hex().endsWith(id) }
        else search.lowercase() in info.emails
    }
}

/** "ABCD 1234 …", the way fingerprints are read out and compared. */
fun formatFingerprint(fingerprint: String): String = fingerprint.uppercase().chunked(4).joinToString(" ")

/** The best key for writing to an address: verified before unverified, then the newest. */
fun keyFor(email: String, keyring: List<KeyInfo>): KeyInfo? =
    keyring.filter { it.canEncrypt && emailOf(email) in it.emails }
        .maxWithOrNull(compareBy<KeyInfo> { it.trusted }.thenBy { it.created })

/** The own key to sign with: the chosen one if usable, else the first. */
fun primaryKey(keyring: List<KeyInfo>, chosen: String?): KeyInfo? {
    val usable = keyring.filter { it.own && it.canEncrypt }
    return usable.firstOrNull { it.fingerprint == chosen } ?: usable.firstOrNull()
}

// ---- Writing -------------------------------------------------------------------

data class Security(val sign: Boolean = false, val encrypt: Boolean = false) {
    val any: Boolean get() = sign || encrypt
}

/** A body for the server to put into a message, which it must not alter. */
sealed interface PgpBody {
    class Signed(val content: String, val signature: String, val hash: String) : PgpBody
    class Encrypted(val content: String) : PgpBody
}

/**
 * Signs and/or encrypts a message body. [recipients] are the keys that can read
 * it. [hideRecipients] leaves out which keys those are, which would otherwise
 * tell everyone about the people in Bcc.
 */
fun protectBody(
    entity: String,
    security: Security,
    signingKey: UnlockedKey?,
    recipients: List<KeyInfo>,
    hideRecipients: Boolean = false,
): PgpBody {
    if (security.sign && signingKey == null) throw PgpError("There is no key to sign with.")
    val signing = signingKey?.takeIf { security.sign }?.ring
    val protector = SecretKeyRingProtector.unprotectedKeys()
    val out = ByteArrayOutputStream()

    if (security.encrypt) {
        if (recipients.isEmpty()) throw PgpError("There are no keys to encrypt to.")
        val encryption = EncryptionOptions.get().setAllowEncryptionWithMissingKeyFlags()
        recipients.forEach { if (hideRecipients) encryption.addHiddenRecipient(it.key) else encryption.addRecipient(it.key) }
        val options =
            if (signing == null) ProducerOptions.encrypt(encryption)
            else {
                ProducerOptions.signAndEncrypt(
                    encryption,
                    SigningOptions.get().addInlineSignature(protector, signing, DocumentSignatureType.BINARY_DOCUMENT),
                )
            }
        PGPainless.encryptAndOrSign().onOutputStream(out).withOptions(options.setHideArmorHeaders(true))
            .use { it.write(entity.binaryToBytes()) }
        return PgpBody.Encrypted(out.toString("US-ASCII"))
    }

    if (signing == null) throw PgpError("There is nothing to do.")
    val options = ProducerOptions.sign(SigningOptions.get().addDetachedSignature(protector, signing, DocumentSignatureType.BINARY_DOCUMENT))
    val stream = PGPainless.encryptAndOrSign().onOutputStream(out).withOptions(options)
    stream.use { it.write(entity.binaryToBytes()) }
    val signature = stream.result.detachedSignatures.flatten().first()
    val hash = HashAlgorithm.requireFromId(signature.hashAlgorithm).algorithmName.lowercase().replace("-", "")
    return PgpBody.Signed(entity, PGPainless.asciiArmor(signature), hash)
}

// ---- Reading -------------------------------------------------------------------

sealed interface SignatureInfo {
    data object None : SignatureInfo

    /** The key that made it isn't in the keyring. [search] finds it on a keyserver. */
    class Unknown(val search: String) : SignatureInfo
    class Invalid(val reason: String) : SignatureInfo
    class Valid(val key: KeyInfo, val date: Instant?) : SignatureInfo
}

/** What a message says once decrypted or verified, which comes only from the bytes that were. */
class OpenedMessage(
    val encrypted: Boolean,
    val signature: SignatureInfo,
    /** Safe to show. */
    val html: String?,
    val text: String?,
    val attachments: List<MimeFile>,
)

private fun signatureInfo(metadata: MessageMetadata, keyring: List<KeyInfo>): SignatureInfo {
    for (verified in metadata.verifiedSignatures) {
        val key = keyring.firstOrNull { it.hasKeyId(verified.signingKey.keyId) } ?: continue
        return SignatureInfo.Valid(key, verified.signature.creationTime?.toInstant())
    }
    // A signature by a known key that fails says more than one by an unknown key.
    val rejected = metadata.rejectedSignatures
    rejected.firstOrNull { it.signingKey != null }?.let { return SignatureInfo.Invalid(it.reason()) }
    val unknown = rejected.firstOrNull() ?: return SignatureInfo.None
    val issuer = unknown.signature.hashedSubPackets?.issuerFingerprint?.fingerprint?.hex()
    return SignatureInfo.Unknown("0x${issuer ?: "%016x".format(unknown.signature.keyID)}")
}

private fun SignatureVerification.Failure.reason(): String = validationException.message?.trim()?.trimEnd('.')?.plus(".").orEmpty()

private fun consumerOptions(keyring: List<KeyInfo>): ConsumerOptions =
    ConsumerOptions.get().also { options -> keyring.forEach { options.addVerificationCert(it.key) } }

private class Processed(val data: ByteArray, val metadata: MessageMetadata)

private fun process(data: ByteArray, options: ConsumerOptions): Processed {
    val stream = PGPainless.decryptAndOrVerify().onInputStream(ByteArrayInputStream(data)).withOptions(options)
    val content = stream.use { it.readAtMost(MAX_DECRYPTED_BYTES) }
    return Processed(content, stream.metadata)
}

private fun verifyDetached(content: String, armored: String, keyring: List<KeyInfo>): SignatureInfo {
    // Signatures cover CRLF line endings, whatever the message was stored with.
    val canonical = content.replace(Regex("\r?\n"), "\r\n").binaryToBytes()
    val options = consumerOptions(keyring)
        // The content is only what was signed, even if it looks like OpenPGP itself.
        .forceNonOpenPgpData()
        .addVerificationOfDetachedSignatures(ByteArrayInputStream(armored.toByteArray()))
    return signatureInfo(process(canonical, options).metadata, keyring)
}

/** The key IDs a message is encrypted to; 0 stands for one the sender left out. */
private fun recipientIds(armored: String): List<Long> {
    val objects = BcPGPObjectFactory(PGPUtil.getDecoderStream(ByteArrayInputStream(armored.toByteArray())))
    while (true) {
        val next = objects.nextObject() ?: return emptyList()
        if (next is PGPEncryptedDataList) {
            return next.encryptedDataObjects.asSequence().filterIsInstance<PGPPublicKeyEncryptedData>().map { it.keyID }.toList()
        }
    }
}

/** Finds the own keys a message is encrypted to; all of them if it doesn't say. */
private fun candidates(armored: String, keyring: List<KeyInfo>): List<KeyInfo> {
    val own = keyring.filter { it.own }
    val ids = recipientIds(armored)
    if (0L in ids) return own
    return own.filter { info -> ids.any(info::hasKeyId) }
}

/** Unlocks keys out of those that can read a message; null if the user would rather not. */
typealias GetPrivateKeys = suspend (candidates: List<KeyInfo>) -> List<UnlockedKey>?

/** Decrypts armored data; null if the user didn't unlock a key. */
private suspend fun decryptArmored(text: String, keyring: List<KeyInfo>, getKeys: GetPrivateKeys): Processed? {
    val start = text.indexOf("-----BEGIN PGP MESSAGE-----")
    if (start == -1) throw PgpError("This message has no encrypted content.")
    val armored = text.substring(start)
    val candidates = candidates(armored, keyring)
    if (candidates.isEmpty()) throw PgpError("This message is not encrypted to any of your keys.")
    val keys = getKeys(candidates) ?: return null
    val options = consumerOptions(keyring)
    keys.forEach { options.addDecryptionKey(it.ring, SecretKeyRingProtector.unprotectedKeys()) }
    return try {
        process(armored.toByteArray(), options).also {
            if (!it.metadata.isEncrypted) throw PgpError("This message was not really encrypted.")
        }
    } catch (error: PgpError) {
        throw error
    } catch (error: Exception) {
        throw PgpError("This message could not be decrypted. ${error.message.orEmpty()}".trim())
    }
}

private fun opened(entity: String, encrypted: Boolean, signature: SignatureInfo): OpenedMessage {
    val content = readContent(entity)
    return OpenedMessage(encrypted, signature, content.html?.let(::sanitizeHtml), content.text, content.attachments)
}

/** Decrypts or verifies a PGP/MIME message. Null means the user didn't unlock the key. */
suspend fun openMessage(source: ByteArray, keyring: List<KeyInfo>, getKeys: GetPrivateKeys): OpenedMessage? {
    val parts = pgpParts(source.toBinary()) ?: throw PgpError("This message is not a valid OpenPGP message.")
    if (parts is PgpParts.Signed) return opened(parts.content, false, verifyDetached(parts.content, parts.signature, keyring))

    val decrypted = decryptArmored((parts as PgpParts.Encrypted).message, keyring, getKeys) ?: return null
    var entity = decrypted.data.toBinary()
    var signature = signatureInfo(decrypted.metadata, keyring)
    // Some clients sign first and encrypt the signed message as a whole.
    if (signature is SignatureInfo.None && splitEntity(entity).contentType.value == "multipart/signed") {
        val signed = pgpParts(entity)
        if (signed is PgpParts.Signed) {
            signature = verifyDetached(signed.content, signed.signature, keyring)
            entity = signed.content
        }
    }
    return opened(entity, true, signature)
}

/** The same for PGP data that is the text of an ordinary message. */
suspend fun openInline(text: String, keyring: List<KeyInfo>, getKeys: GetPrivateKeys): OpenedMessage? {
    val encrypted = inlinePgp(text) == PgpKind.Encrypted
    val result =
        if (encrypted) decryptArmored(text.trim(), keyring, getKeys) ?: return null
        else process(text.trim().toByteArray(), consumerOptions(keyring))
    return OpenedMessage(encrypted, signatureInfo(result.metadata, keyring), null, String(result.data, Charsets.UTF_8), emptyList())
}
