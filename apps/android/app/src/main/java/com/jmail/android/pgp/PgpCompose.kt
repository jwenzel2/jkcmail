package com.jmail.android.pgp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jmail.android.data.JmailApi
import org.json.JSONObject

/** What applies to a new message: what was [chosen] for it, or else the user's default. */
fun Pgp.securityFor(chosen: Security?): Security =
    chosen ?: if (hasOwnKey) prefs.defaultMode.security else Security()

/** Answers to an encrypted message are encrypted too: they quote it. */
fun Pgp.securityForAnswer(kind: PgpKind?): Security? =
    if (kind == PgpKind.Encrypted && supported) prefs.defaultMode.security.copy(encrypt = true) else null

/** The user chose not to unlock their key after all. */
class UnlockCancelled : Exception()

/** Everything needed to sign or encrypt one message. */
class Protection(
    private val security: Security,
    private val signingKey: UnlockedKey?,
    private val recipients: List<KeyInfo>,
    private val hideRecipients: Boolean,
) {
    /** The body for the server. Slow; not for the main thread. */
    fun apply(text: String, attachments: List<MimeFile>): JSONObject =
        when (val body = protectBody(buildEntity(text, attachments), security, signingKey, recipients, hideRecipients)) {
            is PgpBody.Encrypted -> JSONObject().put("type", "encrypted").put("content", body.content)
            is PgpBody.Signed ->
                JSONObject().put("type", "signed").put("content", body.content).put("signature", body.signature).put("hash", body.hash)
        }
}

/**
 * Checks that a message can go out as [chosen], asking for the key's password
 * if it will be signed. Null if it goes out as it is. Throws [PgpError] with
 * the reason if it can't be sent like this.
 */
suspend fun Pgp.prepare(api: JmailApi, chosen: Security?, recipients: List<String>, hasBcc: Boolean): Protection? {
    // Until these are loaded, a message could go out without the protection
    // the user has set as their default.
    if (status == Pgp.Status.Loading || status == Pgp.Status.Failed) load(api)
    if (status == Pgp.Status.Unsupported) return null
    if (status != Pgp.Status.Ready) throw PgpError("Your keys and settings could not be loaded. Try again in a moment.")
    val security = securityFor(chosen)
    if (!security.any) return null
    val own = ownKey ?: throw PgpError(
        "None of your keys can be used. Check them in Settings > Encryption, or turn off signing and encryption for this message.",
    )
    val keys = recipients.map { keyFor(it, keyring) }
    if (security.encrypt && null in keys) throw PgpError("Some recipients have no key. Find their keys, or turn off encryption.")
    val signingKey = if (security.sign) unlock(own, "This message will be signed.") ?: throw UnlockCancelled() else null
    // Encrypting to ourselves too keeps the copy in Sent readable.
    return Protection(security, signingKey, (listOf(own) + keys.filterNotNull()).distinctBy { it.fingerprint }, hasBcc)
}

/** Sign and encrypt switches for one message. */
@Composable
fun SecurityToggles(security: Security, enabled: Boolean, onUnavailable: () -> Unit, onChange: (Security) -> Unit) {
    if (!Pgp.supported) return
    fun toggle(next: Security) = if (Pgp.hasOwnKey || security.any) onChange(next) else onUnavailable()
    IconToggleButton(security.encrypt, { toggle(security.copy(encrypt = it)) }, enabled = enabled) {
        Icon(if (security.encrypt) Icons.Default.Lock else Icons.Default.LockOpen, if (security.encrypt) "Encrypted" else "Not encrypted")
    }
    IconToggleButton(security.sign, { toggle(security.copy(sign = it)) }, enabled = enabled) {
        Icon(Icons.Default.Draw, if (security.sign) "Signed" else "Not signed")
    }
}

/** Recipients without a key, or a note on what encryption leaves readable. */
@Composable
fun EncryptionNotice(api: JmailApi, recipients: List<String>, onTurnOff: () -> Unit) {
    var searching by remember { mutableStateOf<String?>(null) }
    val missing = recipients.filter { keyFor(it, Pgp.keyring) == null }
    if (missing.isEmpty()) {
        Note("The message and attachments will be encrypted. The subject and the recipients will not.", align = TextAlign.Start)
    } else {
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp)) {
                Text("You have no usable key for ${missing.joinToString(", ")}.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { searching = missing.first() }) { Text("Find key") }
                    TextButton(onClick = onTurnOff) { Text("Don't encrypt") }
                }
            }
        }
    }
    searching?.let { KeySearchDialog(api, it) { searching = null } }
}
