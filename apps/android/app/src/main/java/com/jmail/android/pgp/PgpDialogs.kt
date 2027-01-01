package com.jmail.android.pgp

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.jmail.android.data.JmailApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MIN_PASSWORD_LENGTH = 10
private const val MAX_IMPORT_BYTES = 5_000_000

/** Work started by a button: whether it runs, and what went wrong. */
internal class Task(private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    fun run(failure: String = "", work: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                work()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                error = "$failure ${exception.message.orEmpty()}".trim().ifBlank { "Something went wrong." }
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun rememberTask(): Task {
    val scope = rememberCoroutineScope()
    return remember { Task(scope) }
}

/** Lets the user choose where to save a text file. */
@Composable
internal fun rememberFileSaver(): (name: String, content: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    // A plain type, or Android would add an extension of its own to the name.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val content = pending
        pending = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(content!!.toByteArray()) } }.isSuccess
            }
            Toast.makeText(context, if (saved) "File saved." else "The file could not be saved.", Toast.LENGTH_LONG).show()
        }
    }
    return { name, content ->
        pending = content
        launcher.launch(name)
    }
}

@Composable
private fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    confirm: String?,
    enabled: Boolean = true,
    busy: Boolean = false,
    dismiss: String = "Cancel",
    onConfirm: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        // A slip of the finger shouldn't throw away a half-filled form.
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), content = content) },
        confirmButton = {
            if (confirm != null) {
                TextButton(onClick = onConfirm, enabled = enabled && !busy) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(confirm)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(dismiss) } },
    )
}

@Composable
private fun ErrorText(error: String?) {
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun PasswordField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: Boolean = true,
    onDone: (() -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value,
        onChange,
        modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (visible) "Hide password" else "Show password")
            }
        },
    )
}

/** A new password, typed twice. Reports null until it is acceptable. */
@Composable
private fun NewPassword(enabled: Boolean, onChange: (String?) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    fun changed() = onChange(first.takeIf { it.length >= MIN_PASSWORD_LENGTH && it == second })
    PasswordField(
        "Key password",
        first,
        { first = it; changed() },
        enabled = enabled,
        error = if (first.isNotEmpty() && first.length < MIN_PASSWORD_LENGTH) "At least $MIN_PASSWORD_LENGTH characters" else null,
    )
    PasswordField(
        "Repeat the password",
        second,
        { second = it; changed() },
        enabled = enabled,
        error = if (second.isNotEmpty() && second != first) "The passwords differ" else null,
    )
    Note("Several random words work well.", align = TextAlign.Start)
}

/** A labelled choice out of a few. */
@Composable
internal fun <T> Choice(label: String, options: List<Pair<T, String>>, value: T, enabled: Boolean = true, onChange: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f))
        Box {
            OutlinedButton(onClick = { open = true }, enabled = enabled) {
                Text(options.firstOrNull { it.first == value }?.second ?: value.toString())
                Icon(Icons.Default.ArrowDropDown, null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (option, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = {
                        open = false
                        onChange(option)
                    })
                }
            }
        }
    }
}

@Composable
internal fun Tag(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Surface(color = color.copy(alpha = 0.15f), contentColor = color, shape = RoundedCornerShape(8.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

private fun day(instant: Instant): String = instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))

@Composable
internal fun KeyDetails(info: KeyInfo, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(info.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        info.userIds.drop(1).take(5).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        SelectionContainer {
            Text(formatFingerprint(info.fingerprint), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
        val expiry = info.expires?.let { " · ${if (info.state == KeyState.Expired) "expired" else "expires"} ${day(it)}" }.orEmpty()
        Note("${info.algorithm} · created ${day(info.created)}$expiry", align = TextAlign.Start)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (info.state != KeyState.Ok) Tag(info.state.name.lowercase(), MaterialTheme.colorScheme.error)
            if (!info.own && info.record.verified) Tag("verified")
        }
    }
}

// ---- Unlocking -----------------------------------------------------------------

/** Shows the password prompt when something needs a private key. Belongs at the top of the signed-in app. */
@Composable
fun PgpUnlockHost() {
    val request = Pgp.unlockRequest ?: return
    androidx.compose.runtime.key(request) {
        var password by remember { mutableStateOf("") }
        val task = rememberTask()
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        fun submit() {
            val entered = password
            if (entered.isEmpty()) return
            task.run {
                val key = withContext(Dispatchers.Default) {
                    runCatching { unlockKey(request.info.record.privateKey.orEmpty(), entered) }
                        .getOrElse { throw PgpError("This key could not be read.") }
                }
                if (key == null) throw PgpError("That is not the password of this key.")
                request.finish(key)
            }
        }
        FormDialog("Unlock your key", { request.finish(null) }, "Unlock", password.isNotEmpty(), task.busy, onConfirm = ::submit) {
            Text("${request.reason} Enter the password of your key ${request.info.name}.")
            // Never disabled: that would close the keyboard, just when a wrong password has to be corrected.
            PasswordField("Key password", password, { password = it }, Modifier.focusRequester(focus), task.error, onDone = ::submit)
        }
    }
}

// ---- Own keys --------------------------------------------------------------------

private val EXPIRY_OPTIONS = listOf(1 to "1 year", 2 to "2 years", 5 to "5 years", 0 to "Never")

@Composable
internal fun GenerateKeyDialog(api: JmailApi, initialName: String, email: String, close: () -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var years by remember { mutableStateOf(2) }
    var password by remember { mutableStateOf<String?>(null) }
    var understood by remember { mutableStateOf(false) }
    var created by remember { mutableStateOf<NewKey?>(null) }
    val task = rememberTask()
    val saveFile = rememberFileSaver()

    created?.let { key ->
        val id = key.fingerprint.takeLast(16).uppercase()
        FormDialog("Your key is ready", close, confirm = null, dismiss = "Done") {
            Text(
                "Keep both files somewhere safe, away from this phone. The backup restores your key; it still needs your " +
                    "password. The revocation certificate lets you tell others to stop using the key if you lose it or " +
                    "forget the password.",
            )
            OutlinedButton(onClick = { saveFile("private-key-0x$id.asc", key.privateKey) }, Modifier.fillMaxWidth()) { Text("Save backup") }
            OutlinedButton(onClick = { saveFile("revocation-0x$id.asc", key.revocationCertificate) }, Modifier.fillMaxWidth()) {
                Text("Save revocation certificate")
            }
        }
        return
    }

    FormDialog("Create a key", close, "Create key", password != null && understood, task.busy, onConfirm = {
        val chosen = password ?: return@FormDialog
        task.run("The key could not be created.") {
            val key = withContext(Dispatchers.Default) { generateKey(name, email, chosen, years) }
            Pgp.save(api, key.fingerprint, key.publicKey, key.privateKey, verified = true, source = "generated")
            created = key
        }
    }) {
        OutlinedTextField(
            name,
            { name = it },
            Modifier.fillMaxWidth(),
            enabled = !task.busy,
            singleLine = true,
            label = { Text("Name") },
            supportingText = { Text("Part of the key, so everyone who has it can see it.") },
        )
        Text("Email address: $email")
        Choice("Expires after", EXPIRY_OPTIONS, years, !task.busy) { years = it }
        NewPassword(!task.busy) { password = it }
        Row(
            Modifier.toggleable(understood, enabled = !task.busy, role = Role.Checkbox) { understood = it }.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(understood, onCheckedChange = null, enabled = !task.busy)
            Text(
                "I understand that nobody can reset this password. Without it, my encrypted messages can't be read.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        ErrorText(task.error)
    }
}

private fun readFile(context: Context, uri: Uri): ByteArray =
    context.contentResolver.openInputStream(uri)?.use { it.readAtMost(MAX_IMPORT_BYTES) } ?: throw PgpError("The file could not be opened.")

@Composable
internal fun ImportKeysDialog(api: JmailApi, close: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    // Keys read so far, when one of them still needs a password.
    var unprotected by remember { mutableStateOf<List<ImportedKey>?>(null) }
    var password by remember { mutableStateOf<String?>(null) }
    val task = rememberTask()
    val failure = "The key could not be imported."

    suspend fun store(keys: List<ImportedKey>, newPassword: String?) {
        for (key in keys) {
            val have = Pgp.keyring.firstOrNull { it.fingerprint == key.fingerprint }
            val (publicKey, privateKey) = withContext(Dispatchers.Default) {
                val locked = key.unprotected?.let { lockKey(it, newPassword ?: throw PgpError("A private key needs a password.")) }
                (if (have == null) key.publicKey else mergeKey(have.record.publicKey, key.publicKey)) to (key.privateKey ?: locked)
            }
            Pgp.save(
                api,
                key.fingerprint,
                publicKey,
                privateKey,
                verified = if (privateKey == null) null else true,
                source = if (have == null) "import" else null,
            )
            if (privateKey != null) Pgp.forget(key.fingerprint)
        }
        Toast.makeText(context, "Imported ${keys.size} key${if (keys.size == 1) "" else "s"}.", Toast.LENGTH_SHORT).show()
        close()
    }

    fun read(load: () -> ByteArray) = task.run(failure) {
        val keys = withContext(Dispatchers.IO) { readKeys(load()) }
        if (keys.isEmpty()) throw PgpError("No key was found.")
        if (keys.any { it.unprotected != null }) unprotected = keys else store(keys, null)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) read { readFile(context, uri) }
    }

    unprotected?.let { keys ->
        FormDialog("Protect the private key", close, "Import", password != null, task.busy, onConfirm = {
            task.run(failure) { store(keys, password) }
        }) {
            Text("This private key has no password. Choose one; the key is encrypted with it before it is saved.")
            NewPassword(!task.busy) { password = it }
            ErrorText(task.error)
        }
        return
    }
    FormDialog("Import a key", close, "Import", text.isNotBlank(), task.busy, onConfirm = {
        val pasted = text
        read { pasted.toByteArray() }
    }) {
        Text("Someone's public key, or your own private key from another program. Your private key stays protected by its password.")
        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = !task.busy) { Text("Choose a file") }
        OutlinedTextField(
            text,
            { text = it },
            Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 240.dp),
            enabled = !task.busy,
            label = { Text("Or paste the key") },
            placeholder = { Text("-----BEGIN PGP PUBLIC KEY BLOCK-----") },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        )
        ErrorText(task.error)
    }
}

@Composable
internal fun ChangePasswordDialog(api: JmailApi, info: KeyInfo, close: () -> Unit) {
    val context = LocalContext.current
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf<String?>(null) }
    val task = rememberTask()
    FormDialog("Change key password", close, "Change", current.isNotEmpty() && password != null, task.busy, onConfirm = {
        val next = password ?: return@FormDialog
        task.run {
            val locked = withContext(Dispatchers.Default) {
                lockKey(unlockKey(info.record.privateKey.orEmpty(), current) ?: throw PgpError("The current password is wrong."), next)
            }
            Pgp.save(api, info.fingerprint, info.record.publicKey, locked)
            Pgp.forget(info.fingerprint)
            Toast.makeText(context, "Password changed. Earlier backups still open with the old one.", Toast.LENGTH_LONG).show()
            close()
        }
    }) {
        PasswordField("Current password", current, { current = it }, enabled = !task.busy)
        NewPassword(!task.busy) { password = it }
        ErrorText(task.error)
    }
}

@Composable
internal fun PublishKeyDialog(info: KeyInfo, email: String, close: () -> Unit) {
    val servers = Pgp.prefs.enabledServers
    var server by remember { mutableStateOf(servers.first()) }
    var result by remember { mutableStateOf<String?>(null) }
    val task = rememberTask()
    FormDialog("Publish your public key", close, "Publish", result == null, task.busy, dismiss = "Close", onConfirm = {
        task.run("The key may not have been uploaded.") {
            result = withContext(Dispatchers.IO) { publishKey(server, info.record.publicKey, email) }
        }
    }) {
        Text(
            "Others can then find your public key by your email address. Many keyservers never delete a key, and your name " +
                "and address on it become public.",
        )
        Choice("Keyserver", servers.map { it to it.removePrefix("https://") }, server, !task.busy) {
            server = it
            result = null
        }
        result?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        ErrorText(task.error)
    }
}

// ---- Other people's keys -----------------------------------------------------------

@Composable
internal fun VerifyKeyDialog(api: JmailApi, info: KeyInfo, close: () -> Unit) {
    val verified = info.record.verified
    val task = rememberTask()
    FormDialog("Verify this key", close, if (verified) "Mark as not verified" else "It matches", busy = task.busy, onConfirm = {
        task.run {
            Pgp.save(api, info.fingerprint, info.record.publicKey, verified = !verified)
            close()
        }
    }) {
        Text(
            "Ask the owner for their key's fingerprint in a way you trust, such as a phone call, and compare it with this " +
                "one. Don't use an email for it.",
        )
        KeyDetails(info)
        ErrorText(task.error)
    }
}

private val BARE_KEY_ID = Regex("""(?:0x)?([0-9a-f\s]{16,})""", RegexOption.IGNORE_CASE)

/** Finds keys on the user's keyservers and adds the chosen ones to the keyring. */
@Composable
internal fun KeySearchDialog(api: JmailApi, initial: String = "", close: () -> Unit) {
    var query by remember { mutableStateOf(initial) }
    var answers by remember { mutableStateOf<List<ServerAnswer>?>(null) }
    val task = rememberTask()
    val saving = rememberTask()
    fun search() {
        val term = query.trim().let { text -> BARE_KEY_ID.matchEntire(text)?.let { "0x" + it.groupValues[1].filterNot(Char::isWhitespace) } ?: text }
        if (term.isNotEmpty()) task.run { answers = Pgp.searchKeyservers(term) }
    }
    LaunchedEffect(Unit) { if (initial.isNotBlank()) search() }

    if (Pgp.prefs.enabledServers.isEmpty()) {
        FormDialog("Find a key", close, confirm = null, dismiss = "Close") {
            Text("No keyservers are turned on. Add one in Settings > Encryption.")
        }
        return
    }
    FormDialog("Find a key", close, "Search", query.isNotBlank(), task.busy, dismiss = "Close", onConfirm = ::search) {
        OutlinedTextField(
            query,
            { query = it },
            Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Email address or key ID") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Search, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onSearch = { search() }),
        )
        val shown = answers
        if (shown != null && !task.busy) {
            // The same key is often on several servers.
            val found = shown.flatMap { answer -> answer.keys.map { it to answer.server.removePrefix("https://") } }.groupBy { it.first.fingerprint }
            if (found.isEmpty()) {
                Text("No matching keys were found.")
            } else {
                Note(
                    "Many keyservers let anyone upload a key under any name. Compare the fingerprint with its owner, by phone " +
                        "or in person, before relying on it.",
                    align = TextAlign.Start,
                )
            }
            found.values.forEach { matches ->
                val info = matches.first().first
                val have = Pgp.keyring.any { it.fingerprint == info.fingerprint }
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        KeyDetails(info)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Note("From ${matches.joinToString(", ") { it.second }}", Modifier.weight(1f), TextAlign.Start)
                            TextButton(
                                enabled = !have && !saving.busy && info.state != KeyState.Invalid,
                                onClick = {
                                    saving.run("The key could not be saved.") {
                                        Pgp.save(api, info.fingerprint, info.record.publicKey, source = info.record.source)
                                    }
                                },
                            ) { Text(if (have) "Added" else "Add key") }
                        }
                    }
                }
            }
            shown.forEach { answer -> answer.error?.let { Note("${answer.server.removePrefix("https://")} $it.", align = TextAlign.Start) } }
        }
        ErrorText(task.error ?: saving.error)
    }
}
