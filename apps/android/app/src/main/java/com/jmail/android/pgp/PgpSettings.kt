package com.jmail.android.pgp

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jmail.android.data.JmailApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
private fun Section(title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Note(description, align = TextAlign.Start)
            }
            content()
        }
    }
}

/** Fetches newer versions of keys: renewals, new addresses and revocations. Returns what to tell the user. */
private suspend fun refreshKeys(api: JmailApi, keys: List<KeyInfo>): String {
    var found = 0
    var updated = 0
    for (info in keys) {
        val matches = Pgp.searchKeyservers("0x${info.fingerprint}").flatMap { it.keys }.filter { it.fingerprint == info.fingerprint }
        if (matches.isEmpty()) continue
        found++
        val merged = withContext(Dispatchers.Default) {
            matches.fold(info.record.publicKey) { key, match -> mergeKey(key, match.record.publicKey) }
        }
        if (merged == info.record.publicKey) continue
        Pgp.save(api, info.fingerprint, merged)
        updated++
    }
    return if (found == 0) "The keyservers have no newer version, or could not be reached."
    else "Checked $found of ${keys.size} key${if (keys.size == 1) "" else "s"}; $updated updated."
}

private sealed interface KeyDialog {
    data object Generate : KeyDialog
    data object Import : KeyDialog
    data object Search : KeyDialog
    class ChangePassword(val info: KeyInfo) : KeyDialog
    class Publish(val info: KeyInfo) : KeyDialog
    class Verify(val info: KeyInfo) : KeyDialog
    class Delete(val info: KeyInfo) : KeyDialog
}

/** The user's keys, other people's keys, and what to do with new messages. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PgpSettingsScreen(api: JmailApi, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveFile = rememberFileSaver()
    val refresh = rememberTask()
    var dialog by remember { mutableStateOf<KeyDialog?>(null) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    val prefs = Pgp.prefs
    BackHandler(onBack = back)

    fun tell(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun update(patch: JSONObject, next: PgpPrefs) {
        scope.launch {
            try {
                Pgp.savePrefs(api, patch, next)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                tell("The setting could not be saved. ${error.message.orEmpty()}")
            }
        }
    }
    fun checkForUpdates(keys: List<KeyInfo>) = refresh.run("The keys could not be updated.") { tell(refreshKeys(api, keys)) }

    LaunchedEffect(Unit) { Pgp.load(api) }
    LaunchedEffect(Unit) {
        runCatching {
            withContext(Dispatchers.IO) { api.me().getJSONObject("user") to api.prefs().optJSONObject("compose") }
        }.onSuccess { (user, compose) ->
            email = user.optString("email")
            name = compose?.optString("displayName").orEmpty().ifBlank { if (user.isNull("displayName")) "" else user.optString("displayName") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Encryption") },
                navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (Pgp.status) {
                Pgp.Status.Loading -> {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    return@Column
                }
                Pgp.Status.Failed -> {
                    Text("Your keys could not be loaded.", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { scope.launch { Pgp.load(api) } }) { Text("Try again") }
                    return@Column
                }
                Pgp.Status.Unsupported -> {
                    Text("This server doesn't support OpenPGP yet. Update jmail-api.")
                    return@Column
                }
                Pgp.Status.Ready -> {}
            }
            val own = Pgp.keyring.filter { it.own }
            val others = Pgp.keyring.filterNot { it.own }

            @Composable
            fun KeyItem(info: KeyInfo) = key(info.fingerprint) {
                KeyRow(
                    info = info,
                    primary = info == Pgp.ownKey,
                    onPrimary = { update(JSONObject().put("primaryKey", info.fingerprint), prefs.copy(primaryKey = info.fingerprint)) },
                    onDialog = { dialog = it },
                    onSave = saveFile,
                    onRefresh = { checkForUpdates(listOf(info)) },
                )
            }

            Section(
                "Your keys",
                "Used to sign what you send and to read what others encrypt for you. Your private key is encrypted with its " +
                    "password on this phone before it is stored; the server never sees the password.",
            ) {
                if (own.isEmpty()) Text("You need a key of your own before you can sign or encrypt messages.")
                own.forEach { KeyItem(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (own.isEmpty()) {
                        Button(onClick = { dialog = KeyDialog.Generate }, enabled = email.isNotBlank()) { Text("Create a key") }
                    } else {
                        OutlinedButton(onClick = { dialog = KeyDialog.Generate }, enabled = email.isNotBlank()) { Text("Create a key") }
                    }
                    OutlinedButton(onClick = { dialog = KeyDialog.Import }) { Text("Import a key") }
                }
            }

            Section(
                "New messages",
                if (own.isEmpty()) "Create or import a key first."
                else "You can change this for each message with the buttons next to Send. A message can only be sent encrypted if " +
                    "you have a key for every recipient.",
            ) {
                val mode = if (own.isEmpty()) PgpMode.None else prefs.defaultMode
                Column {
                    PgpMode.entries.forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(mode == option, enabled = own.isNotEmpty(), role = Role.RadioButton) {
                                    update(JSONObject().put("defaultMode", option.value), prefs.copy(defaultMode = option))
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(mode == option, onClick = null, enabled = own.isNotEmpty())
                            Text(option.label)
                        }
                    }
                }
                HorizontalDivider()
                Choice("Remember my key password", REMEMBER_OPTIONS, prefs.rememberMinutes) {
                    update(JSONObject().put("rememberMinutes", it), prefs.copy(rememberMinutes = it))
                }
            }

            Section("Other people's keys", "Needed to encrypt messages to them and to check their signatures.") {
                others.forEach { KeyItem(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { dialog = KeyDialog.Search }) { Text("Find a key") }
                    OutlinedButton(onClick = { dialog = KeyDialog.Import }) { Text("Import a key") }
                }
                if (others.isNotEmpty() && prefs.enabledServers.isNotEmpty()) {
                    TextButton(onClick = { checkForUpdates(others) }, enabled = !refresh.busy) {
                        Text(if (refresh.busy) "Checking..." else "Check all for updates")
                    }
                }
                refresh.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            Keyservers(prefs.keyservers) { servers ->
                update(JSONObject().put("keyservers", PgpPrefs.serversJson(servers)), prefs.copy(keyservers = servers))
            }
        }
    }

    val close = { dialog = null }
    when (val open = dialog) {
        null -> {}
        KeyDialog.Generate -> GenerateKeyDialog(api, name, email, close)
        KeyDialog.Import -> ImportKeysDialog(api, close)
        KeyDialog.Search -> KeySearchDialog(api, close = close)
        is KeyDialog.ChangePassword -> ChangePasswordDialog(api, open.info, close)
        is KeyDialog.Publish -> PublishKeyDialog(open.info, email, close)
        is KeyDialog.Verify -> VerifyKeyDialog(api, open.info, close)
        is KeyDialog.Delete -> DeleteKeyDialog(api, open.info, close)
    }
}

@Composable
private fun DeleteKeyDialog(api: JmailApi, info: KeyInfo, close: () -> Unit) {
    val task = rememberTask()
    AlertDialog(
        onDismissRequest = { if (!task.busy) close() },
        title = { Text(if (info.own) "Delete your private key?" else "Delete this key?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(info.name)
                Text(
                    if (info.own) "Messages encrypted to this key can never be read again, unless you have a backup of it."
                    else "You can add it again later.",
                )
                task.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !task.busy, onClick = {
                task.run {
                    Pgp.delete(api, info.fingerprint)
                    close()
                }
            }) { Text(if (task.busy) "Deleting..." else "Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = close, enabled = !task.busy) { Text("Cancel") } },
    )
}

@Composable
private fun KeyRow(
    info: KeyInfo,
    primary: Boolean,
    onPrimary: () -> Unit,
    onDialog: (KeyDialog) -> Unit,
    onSave: (String, String) -> Unit,
    onRefresh: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val hasServers = Pgp.prefs.enabledServers.isNotEmpty()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KeyDetails(info)
                if (primary) Tag("in use")
                if (Pgp.unlocked(info.fingerprint) != null) {
                    TextButton(onClick = { Pgp.forget(info.fingerprint) }) { Text("Unlocked. Lock now") }
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Actions for ${info.name}") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    @Composable
                    fun Option(label: String, enabled: Boolean = true, onClick: () -> Unit) =
                        DropdownMenuItem(text = { Text(label) }, enabled = enabled, onClick = {
                            menuOpen = false
                            onClick()
                        })
                    val privateKey = info.record.privateKey
                    if (privateKey != null) {
                        if (!primary && info.canEncrypt) Option("Use this key", onClick = onPrimary)
                        Option("Change password") { onDialog(KeyDialog.ChangePassword(info)) }
                        Option("Back up private key") { onSave("private-key-0x${info.shortId}.asc", privateKey) }
                        Option("Publish to a keyserver", hasServers) { onDialog(KeyDialog.Publish(info)) }
                    } else {
                        Option(if (info.record.verified) "Verification" else "Verify") { onDialog(KeyDialog.Verify(info)) }
                    }
                    Option("Save public key") { onSave("public-key-0x${info.shortId}.asc", info.record.publicKey) }
                    Option("Check keyservers for updates", hasServers, onRefresh)
                    HorizontalDivider()
                    Option("Delete") { onDialog(KeyDialog.Delete(info)) }
                }
            }
        }
    }
}

@Composable
private fun Keyservers(servers: List<Keyserver>, onChange: (List<Keyserver>) -> Unit) {
    var draft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    fun add() {
        val url = normalizeKeyserver(draft)
        when {
            url == null -> error = "Enter an address such as keys.example.org. Only https is supported."
            servers.any { it.url == url } -> error = "This server is already in the list."
            else -> {
                onChange(servers + Keyserver(url, true))
                draft = ""
            }
        }
    }
    Section(
        "Keyservers",
        "Searched for other people's keys, only when you ask. The servers see your IP address and what you search for.",
    ) {
        if (servers.isEmpty()) Text("No keyservers. Keys can still be imported from files.")
        servers.forEachIndexed { index, server ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(server.host, Modifier.weight(1f))
                IconButton(enabled = index > 0, onClick = { onChange(servers.toMutableList().apply { add(index - 1, removeAt(index)) }) }) {
                    Icon(Icons.Default.ArrowUpward, "Move ${server.host} up")
                }
                IconButton(onClick = { onChange(servers - server) }) { Icon(Icons.Default.Delete, "Remove ${server.host}") }
                Switch(server.enabled, { on -> onChange(servers.map { if (it == server) it.copy(enabled = on) else it }) })
            }
        }
        OutlinedTextField(
            draft,
            {
                draft = it
                error = null
            },
            Modifier.fillMaxWidth(),
            enabled = servers.size < MAX_KEYSERVERS,
            singleLine = true,
            label = { Text("Add a keyserver") },
            placeholder = { Text("keys.example.org") },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { add() }),
            trailingIcon = { TextButton(onClick = ::add, enabled = draft.isNotBlank()) { Text("Add") } },
        )
        val missing = DEFAULT_KEYSERVERS.filter { default -> servers.none { it.url == default.url } }
        if (missing.isNotEmpty()) {
            TextButton(onClick = { onChange((servers + missing).take(MAX_KEYSERVERS)) }) { Text("Add the standard servers back") }
        }
    }
}
