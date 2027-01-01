package com.jmail.android.pgp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jmail.android.data.JmailApi
import com.jmail.android.mail.timePattern
import com.jmail.android.ui.TimeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** How a message as the server sent it is protected; null if it isn't. */
fun pgpKind(message: JSONObject): PgpKind? =
    when (if (message.isNull("pgp")) "" else message.optString("pgp")) {
        "encrypted" -> PgpKind.Encrypted
        "signed" -> PgpKind.Signed
        else -> inlinePgp(if (message.isNull("text")) null else message.optString("text"))
    }

class PgpMessageState(
    private val api: JmailApi,
    private val message: JSONObject,
    private val folder: String,
    private val uid: Int,
    private val scope: CoroutineScope,
    private val onOpened: (OpenedMessage) -> Unit,
) {
    val kind: PgpKind? = pgpKind(message)
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var source: ByteArray? = null

    /** Asks for the key's password and decrypts. */
    fun decrypt() {
        if (!busy) scope.launch { open(ask = true) }
    }

    /** Without [ask], does only what works without a password. */
    suspend fun open(ask: Boolean) {
        busy = true
        error = null
        try {
            val keyring = Pgp.keyring
            val getKeys: GetPrivateKeys = { candidates ->
                val unlocked = withContext(Dispatchers.Main) { candidates.mapNotNull { Pgp.unlocked(it.fingerprint) } }
                when {
                    unlocked.isNotEmpty() -> unlocked
                    ask -> Pgp.unlock(candidates.first(), "This message is encrypted.")?.let(::listOf)
                    else -> null
                }
            }
            val opened =
                if (message.isNull("pgp")) {
                    withContext(Dispatchers.Default) { openInline(message.optString("text"), keyring, getKeys) }
                } else {
                    val bytes = source ?: withContext(Dispatchers.IO) { api.messageSource(folder, uid) }.also { source = it }
                    withContext(Dispatchers.Default) { openMessage(bytes, keyring, getKeys) }
                }
            if (opened != null) onOpened(opened)
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            error = failure.message ?: "The message could not be read."
        } finally {
            busy = false
        }
    }
}

/**
 * Decrypts or verifies an OpenPGP message on the phone. Signatures are checked
 * right away; decrypting waits for the user unless their key is unlocked.
 */
@Composable
fun rememberPgpMessage(
    api: JmailApi,
    message: JSONObject,
    folder: String,
    uid: Int,
    opened: OpenedMessage?,
    onOpened: (OpenedMessage) -> Unit,
): PgpMessageState {
    val scope = rememberCoroutineScope()
    val currentOnOpened by rememberUpdatedState(onOpened)
    val state = remember(folder, uid) { PgpMessageState(api, message, folder, uid, scope) { currentOnOpened(it) } }
    // Also runs again when keys were added, which can settle an unknown signature.
    LaunchedEffect(state, Pgp.status, Pgp.keyring) {
        if (state.kind == null || Pgp.status != Pgp.Status.Ready) return@LaunchedEffect
        if (opened != null && opened.signature !is SignatureInfo.Unknown) return@LaunchedEffect
        val readable = Pgp.keyring.any { it.own && Pgp.unlocked(it.fingerprint) != null }
        if (state.kind == PgpKind.Encrypted && !readable) return@LaunchedEffect
        state.open(ask = false)
    }
    return state
}

private enum class Tone(val light: Color, val dark: Color) {
    Good(Color(0xFF2E7D32), Color(0xFF81C784)),
    Info(Color(0xFF1565C0), Color(0xFF90CAF9)),
    Plain(Color(0xFF5F6368), Color(0xFFBDC1C6)),
    Warning(Color(0xFFB45309), Color(0xFFFFB74D)),
    Bad(Color(0xFFC62828), Color(0xFFEF9A9A)),
}

@Composable
private fun Line(tone: Tone, icon: ImageVector, text: String, action: Pair<String, () -> Unit>? = null) {
    val dark = MaterialTheme.colorScheme.surface.run { red + green + blue < 1.5f }
    val color = if (dark) tone.dark else tone.light
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            action?.let { (label, onClick) -> TextButton(onClick = onClick) { Text(label) } }
        }
    }
}

@Composable
private fun SignatureLine(api: JmailApi, signature: SignatureInfo, from: List<String>) {
    var searching by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf<KeyInfo?>(null) }
    when (signature) {
        SignatureInfo.None -> {}
        is SignatureInfo.Invalid ->
            Line(Tone.Bad, Icons.Default.GppBad, "The signature is not valid. The message may have been changed. ${signature.reason}".trim())
        is SignatureInfo.Unknown ->
            Line(
                Tone.Plain,
                Icons.Default.GppMaybe,
                "Signed, but you don't have the key to check the signature.",
                "Find key" to { searching = signature.search },
            )
        is SignatureInfo.Valid -> {
            // It may have been verified since.
            val key = Pgp.keyring.firstOrNull { it.fingerprint == signature.key.fingerprint } ?: signature.key
            val date = signature.date?.atZone(ZoneId.systemDefault())
                ?.format(DateTimeFormatter.ofPattern("MMM d, yyyy, ${timePattern(TimeFormat.use24Hour)}"))
            val on = if (date == null) "" else " on $date"
            when {
                // The From line itself isn't signed: compare it with who signed.
                from.size != 1 || emailOf(from.single()) !in key.emails ->
                    Line(Tone.Warning, Icons.Default.Warning, "Signed by ${key.name}, which is not the sender shown above.")
                key.trusted -> Line(Tone.Good, Icons.Default.VerifiedUser, "Signed by ${key.name}$on.")
                else ->
                    Line(
                        Tone.Info,
                        Icons.Default.VerifiedUser,
                        "Valid signature by ${key.name}$on. You haven't verified that this key is theirs.",
                        "Verify key" to { verifying = key },
                    )
            }
        }
    }
    searching?.let { KeySearchDialog(api, it) { searching = null } }
    verifying?.let { VerifyKeyDialog(api, it) { verifying = null } }
}

/** What is known about a message's encryption and signature, above its content. */
@Composable
fun PgpBanner(api: JmailApi, message: JSONObject, pgp: PgpMessageState, opened: OpenedMessage?) {
    if (pgp.kind == null || !Pgp.supported) return
    val error = pgp.error
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (error != null) {
            if (opened == null && pgp.kind == PgpKind.Signed) {
                Line(Tone.Warning, Icons.Default.Warning, "This message is signed, but the signature could not be checked. $error")
            } else {
                Line(if (opened == null) Tone.Bad else Tone.Warning, Icons.Default.Warning, error)
            }
        }
        if (opened == null) return@Column
        if (opened.encrypted) {
            val unsigned = if (opened.signature is SignatureInfo.None) ", but not signed" else ""
            Line(Tone.Good, Icons.Default.LockOpen, "This message was encrypted$unsigned. Its subject was not.")
        }
        val from = message.optJSONArray("from")
        SignatureLine(api, opened.signature, List(from?.length() ?: 0) { from!!.getJSONObject(it).optString("address") })
    }
}

/** In place of the content of a message that hasn't been decrypted. */
@Composable
fun EncryptedPlaceholder(api: JmailApi, pgp: PgpMessageState) {
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Default.Lock, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
        Text("This message is encrypted.", style = MaterialTheme.typography.titleMedium)
        when {
            pgp.busy || Pgp.status == Pgp.Status.Loading -> CircularProgressIndicator(Modifier.size(28.dp))
            Pgp.status == Pgp.Status.Failed -> {
                Note("Your keys could not be loaded.")
                TextButton(onClick = { scope.launch { Pgp.load(api) } }) { Text("Try again") }
            }
            Pgp.hasOwnKey -> Button(onClick = pgp::decrypt) { Text("Decrypt") }
            Pgp.supported -> Note("To read it, import the key it was encrypted to in Settings > Encryption.")
            else -> Note("This server is too old for reading encrypted messages.")
        }
    }
}

@Composable
internal fun Note(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
    )
}
