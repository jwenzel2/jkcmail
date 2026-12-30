package com.jmail.android

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.TimePicker
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.messaging.FirebaseMessaging
import android.widget.Toast
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jmail.android.data.EventInput
import com.jmail.android.data.JmailApi
import com.jmail.android.data.SEARCH_PAGE_SIZE
import com.jmail.android.mail.Participant
import com.jmail.android.mail.ThreadRow
import com.jmail.android.mail.authMethodLabel
import com.jmail.android.mail.authSummary
import com.jmail.android.mail.formatFullDate
import com.jmail.android.mail.formatListDate
import com.jmail.android.mail.participantNames
import com.jmail.android.mail.replyRecipients
import com.jmail.android.mail.timePattern
import com.jmail.android.mail.without
import com.jmail.android.push.JmailMessagingService
import com.jmail.android.push.MailEvents
import com.jmail.android.reminders.REMINDER_MINUTES_OPTIONS
import com.jmail.android.reminders.ReminderCenter
import com.jmail.android.reminders.ReminderScheduler
import com.jmail.android.reminders.reminderLabel
import com.jmail.android.ui.MessageHtmlBody
import com.jmail.android.ui.MailSettings
import com.jmail.android.ui.TimeFormat
import com.jmail.android.ui.embedInlineImages
import com.jmail.android.ui.hasImages
import com.jmail.android.ui.inlineParts
import com.jmail.android.ui.referencedCids
import com.jmail.android.data.OutgoingAttachment
import com.jmail.android.data.SessionStore
import com.jmail.android.data.SessionStore.Companion.normalizeServerUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

// Browsers known to expose USB/NFC FIDO2 security keys to WebAuthn pages. The
// user's default browser still wins when it supports Custom Tabs; this is the
// preference order when it does not.
private val WEBAUTHN_CAPABLE_BROWSERS = listOf(
    "com.android.chrome",
    "com.chrome.beta",
    "com.chrome.dev",
    "com.brave.browser",
    "com.microsoft.emmx",
    "org.mozilla.firefox",
)

class MainActivity : ComponentActivity() {
    private lateinit var session: SessionStore
    private lateinit var api: JmailApi
    private var authCode by mutableStateOf<String?>(null)
    private var openMessage by mutableStateOf<OpenMessageRequest?>(null)
    private var openReminders by mutableStateOf(false)
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) registerPushDevice()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionStore(this)
        api = JmailApi(session)
        readIntent(intent)
        setContent {
            var darkTheme by remember { mutableStateOf(session.darkTheme) }
            JmailTheme(darkTheme = darkTheme) {
                JmailApp(
                    session,
                    api,
                    authCode,
                    ::registerPush,
                    onThemeChanged = { darkTheme = it },
                    login = ::launchLogin,
                    openMessage = openMessage,
                    onOpenMessageHandled = { openMessage = null },
                    openReminders = openReminders,
                    onOpenRemindersHandled = { openReminders = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (!session.isSignedIn) return
        // Re-register on every return: the server may have been rebuilt (losing
        // its device table) or FCM may have rotated the token since last time.
        if (session.notificationsEnabled && hasNotificationPermission()) registerPushDevice()
        ReminderScheduler.syncAsync(this)
    }

    private fun readIntent(intent: Intent) {
        intent.data?.getQueryParameter("code")?.let { authCode = it }
        val folder = intent.getStringExtra(JmailMessagingService.EXTRA_OPEN_FOLDER)
        val uid = intent.getIntExtra(JmailMessagingService.EXTRA_OPEN_UID, 0)
        if (!folder.isNullOrBlank() && uid > 0) openMessage = OpenMessageRequest(folder, uid)
        if (intent.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_REMINDERS, false)) openReminders = true
        intent.removeExtra(JmailMessagingService.EXTRA_OPEN_FOLDER)
        intent.removeExtra(JmailMessagingService.EXTRA_OPEN_UID)
        intent.removeExtra(ReminderScheduler.EXTRA_OPEN_REMINDERS)
    }

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun launchLogin() {
        val uri = Uri.parse(api.loginUrl().toString())
        // Roaming security keys (USB/NFC) only reach the OS FIDO2 stack from a
        // real browser. A Custom Tab qualifies; an in-app WebView does not. Pin
        // the tab to a WebAuthn-capable browser when one is available, falling
        // back to the system browser if no Custom Tabs provider is present.
        val browser = CustomTabsClient.getPackageName(this, WEBAUTHN_CAPABLE_BROWSERS, false)
        val tab = CustomTabsIntent.Builder().build()
        if (browser != null) tab.intent.setPackage(browser)
        runCatching { tab.launchUrl(this, uri) }
            .onFailure { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }

    fun registerPush() {
        if (!session.notificationsEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        registerPushDevice()
    }

    @Suppress("DEPRECATION")
    private fun registerPushDevice() {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                Thread {
                    runCatching { api.registerDevice(session.installationId, token) }
                        .onFailure { android.util.Log.e("JmailPush", "registerDevice PUT failed", it) }
                }.start()
            }
            .addOnFailureListener { android.util.Log.e("JmailPush", "FCM getToken() failed", it) }
    }
}

private enum class Destination(val label: String, val icon: ImageVector) {
    Mail("Mail", Icons.Default.Email),
    Calendar("Calendar", Icons.Default.CalendarMonth),
    Contacts("Contacts", Icons.Default.Contacts),
    Settings("Settings", Icons.Default.Settings),
}

private enum class MailFilter(val label: String) {
    All("All"),
    Unread("Unread"),
    Starred("Starred"),
}

private val LightBlueScheme = lightColorScheme(
    primary = Color(0xFF0D47A1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBBDEFB),
    onPrimaryContainer = Color(0xFF001B3F),
    secondary = Color(0xFF1976D2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3F2FD),
    onSecondaryContainer = Color(0xFF002F6C),
    tertiary = Color(0xFF42A5F5),
    surface = Color(0xFFFAFCFF),
    background = Color(0xFFFAFCFF),
)

private val DarkBlueScheme = darkColorScheme(
    primary = Color(0xFF90CAF9),
    onPrimary = Color(0xFF002F6C),
    primaryContainer = Color(0xFF0D47A1),
    onPrimaryContainer = Color(0xFFD7E3FF),
    secondary = Color(0xFF64B5F6),
    onSecondary = Color(0xFF00315F),
    secondaryContainer = Color(0xFF0B3D75),
    onSecondaryContainer = Color(0xFFD5E3FF),
    tertiary = Color(0xFF2196F3),
    surface = Color(0xFF0B1220),
    background = Color(0xFF050B14),
)

@Composable
private fun JmailTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }
    MaterialTheme(colorScheme = if (darkTheme) DarkBlueScheme else LightBlueScheme) {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}

@Composable
private fun JmailApp(
    session: SessionStore,
    api: JmailApi,
    authCode: String?,
    registerPush: () -> Unit,
    onThemeChanged: (Boolean) -> Unit,
    login: () -> Unit,
    openMessage: OpenMessageRequest?,
    onOpenMessageHandled: () -> Unit,
    openReminders: Boolean,
    onOpenRemindersHandled: () -> Unit,
) {
    var loggedIn by remember { mutableStateOf(session.isSignedIn) }
    var error by remember { mutableStateOf<String?>(null) }
    var exchangingAuthCode by remember { mutableStateOf(false) }
    val context = LocalContext.current
    DisposableEffect(api) {
        api.onSessionExpired = { message ->
            runOnMain {
                error = message
                loggedIn = false
            }
        }
        onDispose { api.onSessionExpired = null }
    }
    LaunchedEffect(Unit) {
        if (session.accessToken != null && !session.isSignedIn) {
            session.clearAccessToken()
            error = "Your mobile session expired. Sign in again."
            loggedIn = false
        }
    }
    LaunchedEffect(authCode) {
        if (authCode != null && session.serverUrl != null && !exchangingAuthCode) {
            exchangingAuthCode = true
            error = null
            runCatching { withContext(Dispatchers.IO) { api.exchange(authCode) } }
                .onSuccess {
                    val token = it.optString("accessToken")
                    val expiresAt = it.optString("expiresAt").takeIf { value -> value.isNotBlank() }
                    if (token.isBlank()) {
                        error = "Login completed, but the server did not return a mobile token."
                    } else {
                        session.saveAccessToken(token, expiresAt)
                        error = null
                        loggedIn = true
                        registerPush()
                        ReminderScheduler.syncAsync(context)
                    }
                    exchangingAuthCode = false
                }.onFailure {
                    exchangingAuthCode = false
                    error = it.message
                }
        }
    }
    if (!loggedIn) {
        Onboarding(session, api, error, login)
    } else {
        LaunchedEffect(Unit) { registerPush() }
        MainShell(
            api,
            registerPush,
            onThemeChanged,
            openMessage = openMessage,
            onOpenMessageHandled = onOpenMessageHandled,
            openReminders = openReminders,
            onOpenRemindersHandled = onOpenRemindersHandled,
        ) {
            session.clear()
            loggedIn = false
        }
    }
}

@Composable
private fun Onboarding(session: SessionStore, api: JmailApi, error: String?, login: () -> Unit) {
    var server by remember { mutableStateOf(session.serverUrl ?: "") }
    var status by remember { mutableStateOf(error) }
    var connecting by remember { mutableStateOf(false) }
    LaunchedEffect(error) {
        if (error != null) {
            connecting = false
            status = error
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp), verticalArrangement = Arrangement.Center) {
        Text("Connect to jmail", style = MaterialTheme.typography.headlineMedium)
        Text("Your organization server provides identity, mail accounts, calendar, contacts, and push.")
        OutlinedTextField(
            server,
            { server = it },
            Modifier.fillMaxWidth().padding(top = 24.dp),
            enabled = !connecting,
            label = { Text("Server URL") },
        )
        Button(onClick = {
            val normalized = normalizeServerUrl(server)
            if (normalized == null) {
                status = "Enter a valid server URL."
                return@Button
            }
            connecting = true
            status = null
            Thread {
                runCatching {
                    api.compatibility(normalized)
                    normalized
                }
                    .onSuccess {
                        session.serverUrl = it
                        runOnMain {
                            runCatching(login).onFailure { failure ->
                                connecting = false
                                status = failure.message ?: "Unable to open browser for sign-in."
                            }
                        }
                    }.onFailure {
                        runOnMain {
                            connecting = false
                            status = it.message
                        }
                    }
            }.start()
        }, enabled = !connecting, modifier = Modifier.padding(top = 16.dp)) {
            Text(if (connecting) "Checking server..." else "Continue with Keycloak")
        }
        status?.let {
            Text(
                it,
                color = if (connecting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

private fun runOnMain(block: () -> Unit) {
    android.os.Handler(android.os.Looper.getMainLooper()).post(block)
}

private fun runOnMainDelayed(delayMs: Long, block: () -> Unit) {
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(block, delayMs)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(
    api: JmailApi,
    registerPush: () -> Unit,
    onThemeChanged: (Boolean) -> Unit,
    openMessage: OpenMessageRequest?,
    onOpenMessageHandled: () -> Unit,
    openReminders: Boolean,
    onOpenRemindersHandled: () -> Unit,
    logout: () -> Unit,
) {
    var destination by remember { mutableStateOf(Destination.Mail) }
    var composeDraft by remember { mutableStateOf<ComposeDraft?>(null) }
    LaunchedEffect(openMessage) {
        if (openMessage != null) {
            composeDraft = null
            destination = Destination.Mail
        }
    }
    LaunchedEffect(Unit) {
        fun applyPrefs() {
            TimeFormat.use24Hour = api.use24HourTime
            MailSettings.groupConversations = api.groupConversations
        }
        applyPrefs()
        runCatching { withContext(Dispatchers.IO) { api.loadPrefs() } }.onSuccess { applyPrefs() }
    }
    LaunchedEffect(Unit) {
        MailSettings.selfEmail = ""
        runCatching { withContext(Dispatchers.IO) { api.me().optJSONObject("user")?.cleanString("email") } }
            .onSuccess { MailSettings.selfEmail = it.orEmpty() }
    }
    ReminderCenter(api, openRequested = openReminders, onOpenHandled = onOpenRemindersHandled)
    composeDraft?.let {
        ComposeScreen(api, it) { composeDraft = null }
        return
    }
    Scaffold(
        topBar = {
            if (destination != Destination.Mail) {
                TopAppBar(title = { Text(destination.label) })
            }
        },
        bottomBar = {
            NavigationBar {
                Destination.entries.forEach {
                    NavigationBarItem(destination == it, { destination = it }, { Icon(it.icon, it.label) }, label = { Text(it.label) })
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (destination) {
                Destination.Mail -> AccountScreen(
                    api,
                    compose = { composeDraft = it },
                    openRequest = openMessage,
                    onOpenHandled = onOpenMessageHandled,
                )
                Destination.Calendar -> CalendarScreen(api)
                Destination.Contacts -> ContactsScreen(api, compose = { composeDraft = it })
                Destination.Settings -> SettingsScreen(api, registerPush, onThemeChanged, logout)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountScreen(
    api: JmailApi,
    compose: (ComposeDraft) -> Unit,
    openRequest: OpenMessageRequest? = null,
    onOpenHandled: () -> Unit = {},
) {
    val context = LocalContext.current
    val accounts = remember { mutableStateListOf<JSONObject>() }
    val folders = remember { mutableStateListOf<JSONObject>() }
    val messages = remember { mutableStateListOf<JSONObject>() }
    var addingAccount by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<JSONObject?>(null) }
    var viewingAccount by remember { mutableStateOf<JSONObject?>(null) }
    var folder by remember { mutableStateOf("INBOX") }
    var drawerOpen by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var currentPage by remember { mutableStateOf(1) }
    var hasMoreMessages by remember { mutableStateOf(false) }
    // What's typed in the search box, and the search last submitted with Enter.
    var searchInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var searchGroupOf by remember { mutableStateOf(mapOf<Int, String>()) }
    var searchContacts by remember { mutableStateOf(listOf<JSONObject>()) }
    // Per search group: the cursor for its next page (absent at the end), and
    // whether a page is loading or failed to.
    var searchNext by remember { mutableStateOf(mapOf<String, String>()) }
    var searchLoading by remember { mutableStateOf(setOf<String>()) }
    var searchErrors by remember { mutableStateOf(mapOf<String, String>()) }
    // Counts searches, so a page that arrives after a newer search is dropped.
    var searchRun by remember { mutableStateOf(0) }
    val searchScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var mailFilter by remember { mutableStateOf(MailFilter.All) }
    var selectingMessages by remember { mutableStateOf(false) }
    var movingSelected by remember { mutableStateOf(false) }
    var confirmingBulkDelete by remember { mutableStateOf(false) }
    var bulkActionInFlight by remember { mutableStateOf(false) }
    var messageActionUids by remember { mutableStateOf(setOf<Int>()) }
    var selectedMessageUids by remember { mutableStateOf(setOf<Int>()) }
    var selectedAccount by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val activeSearch = searchQuery.trim()
    val visibleMessages = messages.filter { message ->
        when (mailFilter) {
            MailFilter.All -> true
            MailFilter.Unread -> !message.optBoolean("seen")
            MailFilter.Starred -> message.optBoolean("flagged")
        }
    }
    // Drafts are opened one by one for editing.
    val threads = MailSettings.groupConversations && !isDraftsFolder(folder, folders)
    val mailBusy = loading || loadingMore || bulkActionInFlight || messageActionUids.isNotEmpty()
    // A new-mail push reloads the list straight away when it's for this folder.
    // Collected here, before the early returns below, so it also runs while a
    // message is open.
    LaunchedEffect(Unit) {
        MailEvents.newMail.collect { arrivedIn ->
            if (arrivedIn == folder && searchQuery.isBlank()) refreshNonce++
        }
    }
    // A tapped new-mail notification names the message to open.
    LaunchedEffect(openRequest) {
        val request = openRequest ?: return@LaunchedEffect
        if (folder != request.folder) {
            folder = request.folder
            messages.clear()
        }
        searchQuery = ""
        searchInput = ""
        selected = JSONObject().put("uid", request.uid)
        onOpenHandled()
    }
    // Refresh on every return to the foreground so newly-arrived mail (e.g. the
    // message a push notification just announced) shows up without a manual
    // pull. The initial load is already handled by the LaunchedEffect below, so
    // skip the first resume to avoid a redundant fetch on cold start.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var skipInitialResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skipInitialResume) skipInitialResume = false
                // Search results stay put; pull down to run the search again.
                else if (searchQuery.isBlank()) refreshNonce++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    /** Adds the matches [result] holds for [group] and returns how many were new. */
    fun addSearchMatches(group: String, result: JSONObject): Int {
        val groupOf = searchGroupOf.toMutableMap()
        val added = result.optJSONArray(group)?.objects().orEmpty().filter { message ->
            val uid = message.messageUid()
            uid != null && groupOf.putIfAbsent(uid, group) == null
        }
        searchGroupOf = groupOf
        messages.addAll(added)
        val next = result.optJSONObject("next")?.cleanString(group)
        searchNext = if (next == null) searchNext - group else searchNext + (group to next)
        return added.size
    }
    /** Loads up to [SEARCH_PAGE_SIZE] more matches of [group], showing them as they come in. */
    suspend fun loadSearchGroup(group: String) {
        if (group in searchLoading) return
        val run = searchRun
        val query = searchQuery.trim()
        val searchedFolder = folder
        searchLoading = searchLoading + group
        searchErrors = searchErrors - group
        try {
            var wanted = SEARCH_PAGE_SIZE
            do {
                val cursor = searchNext[group]
                val result = withContext(Dispatchers.IO) { api.searchPage(searchedFolder, query, group, wanted, cursor) }
                if (run != searchRun) return
                wanted -= addSearchMatches(group, result)
            } while (wanted > 0 && searchNext[group] != null)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (run == searchRun) searchErrors = searchErrors + (group to (failure.message ?: "The search failed."))
        } finally {
            if (run == searchRun) searchLoading = searchLoading - group
        }
    }
    /** Takes messages that left the folder off the list. */
    fun removeMessages(uids: Set<Int>) {
        // Header cursors count matches, and these no longer match.
        searchNext = searchNext.mapValues { (group, cursor) ->
            val position = cursor.toIntOrNull()
            if (group == "body" || position == null) {
                cursor
            } else {
                maxOf(0, position - uids.count { searchGroupOf[it] == group }).toString()
            }
        }
        searchGroupOf = searchGroupOf - uids
        // A conversation keeps its row while any of its messages are left here.
        val left = messages.mapNotNull { row ->
            if (row.rowUids().none { it in uids }) {
                row
            } else {
                ThreadRow(row.rowUids(), row.threadCount()).without(uids)?.let { row.withThread(it) }
            }
        }
        messages.clear()
        messages.addAll(left)
    }
    LaunchedEffect(Unit, folder, refreshNonce, activeSearch, threads) {
        loading = true
        error = null
        searchRun++
        searchNext = emptyMap()
        searchLoading = emptySet()
        searchErrors = emptyMap()
        runCatching { withContext(Dispatchers.IO) { api.accounts() } }.onSuccess { accounts.replace(it) }.onFailure { error = it.message }
        runCatching { withContext(Dispatchers.IO) { api.folders() } }.onSuccess { folders.replace(it) }
        if (activeSearch.isBlank()) {
            runCatching {
                withContext(Dispatchers.IO) { api.messagePage(folder, 1, fresh = true, threads = threads) }
            }.onSuccess { page ->
                val pageMessages = page.messagePageItems()
                messages.replace(pageMessages)
                currentPage = page.optInt("page", 1)
                val total = page.optInt("total", pageMessages.length())
                val pageSize = page.optInt("pageSize", pageMessages.length())
                hasMoreMessages = currentPage * pageSize < total
            }.onFailure { if (it is CancellationException) throw it else error = it.message }
        } else {
            // Subject, To and From come back quickly and show first; the body
            // search takes longer, so its matches are added as they are found.
            var headersLoaded = false
            runCatching { withContext(Dispatchers.IO) { api.searchHeaders(folder, activeSearch) } }
                .onSuccess { result ->
                    messages.clear()
                    searchGroupOf = emptyMap()
                    listOf("subject", "to", "from").forEach { addSearchMatches(it, result) }
                    searchContacts = result.optJSONArray("contacts")?.objects().orEmpty()
                    currentPage = 1
                    hasMoreMessages = false
                    headersLoaded = true
                }.onFailure { if (it is CancellationException) throw it else error = it.message }
            loading = false
            if (headersLoaded) loadSearchGroup("body")
        }
        loading = false
    }
    fun loadMoreMessages() {
        if (loadingMore || activeSearch.isNotBlank() || !hasMoreMessages) return
        loadingMore = true
        Thread {
            runCatching { api.messagePage(folder, currentPage + 1, threads = threads) }
                .onSuccess { page ->
                    runOnMain {
                        val pageMessages = page.messagePageItems()
                        messages.addAll(pageMessages.objects())
                        currentPage = page.optInt("page", currentPage + 1)
                        val total = page.optInt("total", messages.size)
                        val pageSize = page.optInt("pageSize", pageMessages.length())
                        hasMoreMessages = currentPage * pageSize < total
                        loadingMore = false
                    }
                }
                .onFailure { runOnMain { error = it.message; loadingMore = false } }
        }.start()
    }
    fun replaceMessage(uid: Int, patch: JSONObject.() -> Unit) {
        val index = messages.indexOfFirst { uid in it.rowUids() }
        if (index >= 0) {
            messages[index] = JSONObject(messages[index].toString()).apply(patch)
        }
    }
    /** Follows read and starred changes made while reading [read], the open conversation's messages in this folder. */
    fun syncRows(read: List<JSONObject>) {
        messages.toList().forEachIndexed { index, row ->
            val uids = row.rowUids()
            val covered = read.filter { it.messageUid() in uids }
            if (covered.isEmpty()) return@forEachIndexed
            val seen = covered.all { it.optBoolean("seen") }
            val flagged = covered.any { it.optBoolean("flagged") }
            if (seen != row.optBoolean("seen") || flagged != row.optBoolean("flagged")) {
                messages[index] = JSONObject(row.toString()).put("seen", seen).put("flagged", flagged)
            }
        }
    }
    /** Runs [action] on [uids], by default just the newest message of the row. */
    fun runMessageAction(
        message: JSONObject,
        action: String,
        uids: List<Int> = listOfNotNull(message.messageUid()),
        patch: (JSONObject.() -> Unit)? = null,
    ) {
        val uid = message.messageUid()
        if (uid == null) {
            error = "Message is missing its UID."
            return
        }
        if (messageActionUids.contains(uid)) return
        messageActionUids = messageActionUids + uid
        error = null
        Thread {
            runCatching { api.action(folder, uids, action) }
                .onSuccess {
                    runOnMain {
                        patch?.let { replaceMessage(uid, it) }
                        messageActionUids = messageActionUids - uid
                        if (searchQuery.isBlank()) refreshNonce++
                    }
                }
                .onFailure {
                    runOnMain {
                        messageActionUids = messageActionUids - uid
                        error = it.message
                    }
                }
        }.start()
    }
    fun runBulkMessageAction(
        action: String,
        removeFromList: Boolean = false,
        targetFolder: String? = null,
        patch: (JSONObject.() -> Unit)? = null,
        onResult: ((JSONObject) -> Unit)? = null,
    ) {
        if (bulkActionInFlight) return
        val uidSet = selectedMessageUids
        val uids = uidSet.toList()
        if (uids.isEmpty()) return
        bulkActionInFlight = true
        error = null
        Thread {
            runCatching { api.action(folder, uids, action, targetFolder) }
                .onSuccess { result ->
                    runOnMain {
                        onResult?.invoke(result)
                        if (removeFromList) removeMessages(uidSet)
                        patch?.let {
                            uids.forEach { uid -> replaceMessage(uid, patch) }
                        }
                        bulkActionInFlight = false
                        selectedMessageUids = emptySet()
                        selectingMessages = false
                        movingSelected = false
                        confirmingBulkDelete = false
                        if (searchQuery.isBlank()) refreshNonce++
                    }
                }
                .onFailure {
                    runOnMain {
                        bulkActionInFlight = false
                        error = it.message
                    }
                }
        }.start()
    }
    if (addingAccount) {
        AccountEditorScreen(
            api = api,
            close = { addingAccount = false },
            done = { account ->
                accounts.add(account)
                selectedAccount = account.accountLabel()
                addingAccount = false
            },
        )
        return
    }
    editingAccount?.let { account ->
        AccountEditorScreen(
            api = api,
            account = account,
            close = { editingAccount = null },
            done = { updated ->
                val index = accounts.indexOfFirst { it.optString("id") == updated.optString("id") }
                if (index >= 0) accounts[index] = updated
                selectedAccount = updated.accountLabel()
                viewingAccount = updated
                editingAccount = null
            },
        )
        return
    }
    viewingAccount?.let { account ->
        AccountDetailScreen(
            api = api,
            account = account,
            back = { viewingAccount = null },
            edit = {
                editingAccount = account
                viewingAccount = null
            },
            deleted = {
                accounts.removeAll { it.optString("id") == account.optString("id") }
                if (selectedAccount == account.accountLabel()) selectedAccount = null
                viewingAccount = null
            },
        )
        return
    }
    selected?.let {
        val selectedUid = it.messageUid()
        if (selectedUid == null) {
            error = "Message is missing its UID."
            selected = null
            return@let
        }
        val single: @Composable () -> Unit = {
            MessageDetailScreen(
                api = api,
                summary = it,
                folder = folder,
                folders = folders,
                isJunk = isJunkFolder(folder, folders),
                back = { selected = null },
                compose = { draft ->
                    selected = null
                    compose(draft)
                },
                afterAction = {
                    removeMessages(setOf(selectedUid))
                    selected = null
                },
                afterPatch = { patch ->
                    replaceMessage(selectedUid, patch)
                    selected = JSONObject(it.toString()).apply(patch)
                },
            )
        }
        // Search results and notifications name a single message, so only the
        // server knows whether it's part of a conversation.
        val isLoneMessage = activeSearch.isNotBlank() || !it.has("date")
        if (threads && (isLoneMessage || it.threadCount() > 1)) {
            key(folder, selectedUid) {
                ConversationScreen(
                    api = api,
                    folder = folder,
                    uid = selectedUid,
                    focusUid = selectedUid.takeIf { isLoneMessage },
                    folders = folders,
                    refreshKey = refreshNonce,
                    back = { selected = null },
                    compose = { draft ->
                        selected = null
                        compose(draft)
                    },
                    onChanged = { read -> syncRows(read) },
                    onRemoved = { uids, close ->
                        removeMessages(uids)
                        if (close && selected?.messageUid() == selectedUid) selected = null
                        // The row may now stand for another message.
                        if (searchQuery.isBlank()) refreshNonce++
                    },
                    single = single,
                )
            }
        } else {
            single()
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = loading,
            onRefresh = { if (!mailBusy) refreshNonce++ },
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { drawerOpen = !drawerOpen }) {
                        Icon(Icons.Default.Menu, "Mail menu")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(folderDisplayName(folder), style = MaterialTheme.typography.headlineSmall)
                        selectedAccount?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = {
                        selectingMessages = !selectingMessages
                        selectedMessageUids = emptySet()
                        movingSelected = false
                        confirmingBulkDelete = false
                    }, enabled = !mailBusy) {
                        Icon(
                            if (selectingMessages) Icons.Default.Close else Icons.Default.Checklist,
                            if (selectingMessages) "Cancel selection" else "Select messages",
                        )
                    }
                    IconButton(onClick = { refreshNonce++ }, enabled = !mailBusy) {
                        Icon(Icons.Default.Refresh, "Refresh")
                    }
                }
            }
            item {
                // Typing only edits the box; Enter (the keyboard's search key) runs
                // the search. The box stays enabled while mail loads so it never
                // loses focus mid-word.
                OutlinedTextField(
                    searchInput,
                    { searchInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        val submitted = searchInput.trim()
                        if (submitted == searchQuery) refreshNonce++ else searchQuery = submitted
                        focusManager.clearFocus()
                    }),
                    trailingIcon = {
                        if (searchInput.isNotEmpty() || searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchInput = ""; searchQuery = "" }) {
                                Icon(Icons.Default.Close, "Clear search")
                            }
                        }
                    },
                    placeholder = { Text("Search this folder") },
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MailFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = mailFilter == filter,
                            onClick = {
                                mailFilter = filter
                                selectedMessageUids = emptySet()
                                movingSelected = false
                                confirmingBulkDelete = false
                            },
                            enabled = !mailBusy,
                            label = { Text(filter.label) },
                        )
                    }
                }
            }
            if (loading) item { Text("Loading mail...") }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            if (!loading && visibleMessages.isEmpty()) {
                item {
                    Text(
                        when {
                            messages.isEmpty() && activeSearch.isBlank() -> "No messages"
                            messages.isEmpty() && "body" in searchLoading -> "No subject, To or From matches yet"
                            messages.isEmpty() && searchContacts.isNotEmpty() -> "No messages match \"$activeSearch\""
                            messages.isEmpty() -> "No messages or contacts match \"$activeSearch\""
                            else -> "No ${mailFilter.label.lowercase()} messages"
                        },
                    )
                }
            }
            if (selectingMessages && selectedMessageUids.isNotEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${selectedMessageUids.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            BulkAction(Icons.Default.MarkEmailRead, "Mark read", !bulkActionInFlight) {
                                runBulkMessageAction("markSeen", patch = { put("seen", true) })
                            }
                            BulkAction(Icons.Default.MarkEmailUnread, "Mark unread", !bulkActionInFlight) {
                                runBulkMessageAction("markUnseen", patch = { put("seen", false) })
                            }
                            BulkAction(Icons.Default.Star, "Star", !bulkActionInFlight) {
                                runBulkMessageAction("flag", patch = { put("flagged", true) })
                            }
                            BulkAction(Icons.Default.StarBorder, "Unstar", !bulkActionInFlight) {
                                runBulkMessageAction("unflag", patch = { put("flagged", false) })
                            }
                            BulkAction(Icons.AutoMirrored.Filled.DriveFileMove, "Move", !bulkActionInFlight) {
                                movingSelected = !movingSelected
                            }
                            val inJunk = isJunkFolder(folder, folders)
                            BulkAction(Icons.Default.Report, if (inJunk) "Not spam" else "Spam", !bulkActionInFlight) {
                                runBulkMessageAction(if (inJunk) "notSpam" else "markSpam", removeFromList = true) { result ->
                                    showSpamReport(context, !inJunk, result)
                                }
                            }
                            BulkAction(Icons.Default.Delete, "Delete", !bulkActionInFlight) {
                                confirmingBulkDelete = true
                            }
                        }
                    }
                }
                if (movingSelected) {
                    item {
                        Text(
                            "Move ${selectedMessageUids.size} to",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(folders.filter { it.optBoolean("selectable", true) && it.optString("path") != folder }) { target ->
                        val targetPath = target.optString("path")
                        val targetName = target.optString("name").ifBlank { targetPath }
                        Surface(
                            onClick = { if (!bulkActionInFlight) runBulkMessageAction("move", removeFromList = true, targetFolder = targetPath) },
                            enabled = !bulkActionInFlight,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(folderIcon(targetName, targetPath), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(targetName)
                            }
                        }
                    }
                }
                if (confirmingBulkDelete) {
                    item {
                        AlertDialog(
                            onDismissRequest = { if (!bulkActionInFlight) confirmingBulkDelete = false },
                            icon = { Icon(Icons.Default.Delete, null) },
                            title = { Text("Delete ${selectedMessageUids.size} message(s)?") },
                            text = { Text("This moves the selected message(s) out of the current folder.") },
                            confirmButton = {
                                TextButton(
                                    onClick = { runBulkMessageAction("delete", removeFromList = true) },
                                    enabled = !bulkActionInFlight,
                                ) { Text(if (bulkActionInFlight) "Deleting..." else "Delete") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmingBulkDelete = false }, enabled = !bulkActionInFlight) { Text("Cancel") }
                            },
                        )
                    }
                }
            }
            fun contactMatches() {
                if (activeSearch.isNotBlank() && !loading && searchContacts.isNotEmpty()) {
                    item { SearchSectionHeader("Contacts", searchContacts.size) }
                    items(searchContacts) { contact ->
                        val address = contact.optString("email")
                        val name = contact.optString("displayName").ifBlank { address }
                        Surface(
                            onClick = { compose(ComposeDraft(to = address)) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SenderAvatar(label = name, selected = false, enabled = true, onClick = { compose(ComposeDraft(to = address)) })
                                Column(Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (address != name) {
                                        Text(
                                            address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(Icons.Default.Edit, "Write to $name", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            // A search shows its matches grouped by the field that matched.
            val sections: List<Triple<String?, String, List<JSONObject>>> =
                if (activeSearch.isBlank()) {
                    listOf(Triple(null, "", visibleMessages))
                } else {
                    SEARCH_GROUPS.map { (key, label) ->
                        Triple(key, label, visibleMessages.filter { searchGroupOf[it.messageUid()] == key })
                    }.filter { (key, _, matches) ->
                        matches.isNotEmpty() || key in searchNext || key in searchLoading || key in searchErrors
                    }
                }
            sections.forEach { (group, sectionLabel, sectionMessages) ->
            if (group == "body") contactMatches()
            if (group != null) {
                item { SearchSectionHeader(sectionLabel, sectionMessages.size, more = group in searchNext) }
            }
            items(sectionMessages) { message ->
                val seen = message.optBoolean("seen")
                val flagged = message.optBoolean("flagged")
                val hasAttachments = message.optBoolean("hasAttachments")
                val uid = message.messageUid()
                val rowUids = message.rowUids()
                val threadCount = message.threadCount()
                val selectedForBulk = rowUids.any { it in selectedMessageUids }
                val actionInFlight = uid != null && messageActionUids.contains(uid)
                val rowEnabled = uid != null && !mailBusy && !actionInFlight
                val sender = message.senderDisplay()
                val senders = if (threadCount > 1) message.participantDisplay().ifBlank { sender } else sender
                fun toggleSelection() {
                    if (uid == null) return
                    selectedMessageUids =
                        if (selectedForBulk) selectedMessageUids - rowUids.toSet() else selectedMessageUids + rowUids
                    if (!selectingMessages) selectingMessages = true
                    confirmingBulkDelete = false
                }
                Surface(
                    onClick = {
                        if (rowEnabled) {
                            if (selectingMessages) toggleSelection() else selected = message
                        }
                    },
                    enabled = rowEnabled,
                    shape = RoundedCornerShape(16.dp),
                    color = if (selectedForBulk) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else if (!seen) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        SenderAvatar(
                            label = sender,
                            selected = selectedForBulk,
                            enabled = rowEnabled,
                            onClick = { if (rowEnabled) toggleSelection() },
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        senders,
                                        modifier = Modifier.weight(1f, fill = false),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (seen) FontWeight.Normal else FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (threadCount > 1) {
                                        Text(
                                            "$threadCount",
                                            modifier = Modifier.semantics { contentDescription = "$threadCount messages" },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (hasAttachments) {
                                    Icon(
                                        Icons.Default.AttachFile,
                                        "Has attachments",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    formatListDate(message.optString("date"), TimeFormat.use24Hour),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (seen) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                            Text(
                                message.optString("subject").ifBlank { "(No subject)" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (seen) FontWeight.Normal else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    message.optString("preview"),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = {
                                        runMessageAction(
                                            message,
                                            if (flagged) "unflag" else "flag",
                                            // Any starred message stars the row, so unstarring covers them all.
                                            uids = if (flagged) rowUids else listOfNotNull(uid),
                                            patch = { put("flagged", !flagged) },
                                        )
                                    },
                                    enabled = rowEnabled,
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        if (flagged) Icons.Default.Star else Icons.Default.StarBorder,
                                        if (flagged) "Unstar" else "Star",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (flagged) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (group != null) {
                item {
                    SearchSectionFooter(
                        searching = group in searchLoading,
                        error = searchErrors[group],
                        more = group in searchNext,
                        onLoadMore = { searchScope.launch { loadSearchGroup(group) } },
                    )
                }
            }
            }
            if (sections.none { it.first == "body" }) contactMatches()
            if (hasMoreMessages && activeSearch.isBlank()) {
                item {
                    Button(
                        onClick = { loadMoreMessages() },
                        enabled = !loadingMore,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (loadingMore) "Loading..." else "Load more")
                    }
                }
            }
            item { Box(Modifier.height(72.dp)) }
        }
        }
        if (drawerOpen) {
            MailDrawer(
                accounts = accounts,
                folders = folders,
                selectedFolder = folder,
                enabled = !mailBusy,
                onClose = { drawerOpen = false },
                onAccountSelected = {
                    selectedAccount = it.accountLabel()
                    viewingAccount = it
                    drawerOpen = false
                },
                onAddAccount = {
                    drawerOpen = false
                    addingAccount = true
                },
                onFolderSelected = {
                    folder = it
                    selected = null
                    searchQuery = ""
                    searchInput = ""
                    selectedMessageUids = emptySet()
                    selectingMessages = false
                    confirmingBulkDelete = false
                    messages.clear()
                    drawerOpen = false
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        ExtendedFloatingActionButton(
            onClick = { if (!mailBusy) compose(ComposeDraft()) },
            icon = { Icon(Icons.Default.Edit, null) },
            text = { Text("Compose") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 40.dp),
        )
    }
}

/** Search result groups, in display order: response key to heading. */
private val SEARCH_GROUPS = listOf(
    "subject" to "Subject",
    "to" to "To",
    "from" to "From",
    // Slow, so it runs after the others and shows below them and the contacts.
    "body" to "Message contents",
)

@Composable
private fun SearchSectionHeader(label: String, count: Int, more: Boolean = false) {
    Text(
        "$label ($count${if (more) "+" else ""})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
    )
}

/** The end of a search group: its progress, its error, or a link for more matches. */
@Composable
private fun SearchSectionFooter(searching: Boolean, error: String?, more: Boolean, onLoadMore: () -> Unit) {
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    if (searching) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
                "Searching…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else if (error != null || more) {
        TextButton(onClick = onLoadMore) {
            Text(if (error != null) "Try again" else "Load more")
        }
    }
}

@Composable
private fun MailDrawer(
    accounts: List<JSONObject>,
    folders: List<JSONObject>,
    selectedFolder: String,
    enabled: Boolean,
    onClose: () -> Unit,
    onAccountSelected: (JSONObject) -> Unit,
    onAddAccount: () -> Unit,
    onFolderSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrimInteraction = remember { MutableInteractionSource() }
    Row(modifier) {
        ModalDrawerSheet(
            modifier = Modifier.fillMaxHeight().width(308.dp),
            drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState())) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Default.Email, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "jmail",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close menu") }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                DrawerSectionLabel("Accounts")
                accounts.forEach { account ->
                    val label = account.cleanString("displayName") ?: account.cleanString("email") ?: "Mail account"
                    NavigationDrawerItem(
                        label = {
                            Column {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${account.optString("protocol").uppercase()} · ${account.optString("status")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        selected = false,
                        onClick = { if (enabled) onAccountSelected(account) },
                        icon = { SenderAvatar(label = label, selected = false, enabled = false, onClick = {}) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
                if (accounts.isEmpty()) {
                    Text(
                        "Current jmail account",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
                    )
                }
                NavigationDrawerItem(
                    label = { Text("Add mail account") },
                    selected = false,
                    onClick = { if (enabled) onAddAccount() },
                    icon = { Icon(Icons.Default.Add, null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                DrawerSectionLabel("Folders")
                folders.forEach { entry ->
                    val path = entry.optString("path")
                    val name = entry.optString("name").ifBlank { path }
                    NavigationDrawerItem(
                        label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = path == selectedFolder,
                        onClick = { if (enabled && path != selectedFolder) onFolderSelected(path) },
                        icon = { Icon(folderIcon(name, path), null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
                Box(Modifier.height(16.dp))
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f))
                .clickable(interactionSource = scrimInteraction, indication = null) { onClose() },
        )
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 28.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun BulkAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(icon, label) }
}

private fun folderIcon(name: String, path: String): ImageVector {
    val key = name.ifBlank { path }.lowercase()
    return when {
        key.contains("inbox") -> Icons.Default.Inbox
        key.contains("sent") -> Icons.AutoMirrored.Filled.Send
        key.contains("draft") -> Icons.Default.Drafts
        key.contains("trash") || key.contains("deleted") -> Icons.Default.Delete
        key.contains("spam") || key.contains("junk") -> Icons.Default.Report
        key.contains("archive") -> Icons.Default.Archive
        key.contains("star") || key.contains("flag") -> Icons.Default.Star
        else -> Icons.Default.Folder
    }
}

@Composable
private fun AccountDetailScreen(
    api: JmailApi,
    account: JSONObject,
    back: () -> Unit,
    edit: () -> Unit,
    deleted: () -> Unit,
) {
    var confirmingDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val accountId = account.cleanString("id")
    val settings = account.optJSONObject("settings")
    val capabilities = account.optJSONObject("capabilities")

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Button(back, enabled = !deleting) { Text("Back") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!confirmingDelete) {
                        Button(onClick = edit, enabled = !deleting) { Text("Edit") }
                        Button(onClick = { confirmingDelete = true }, enabled = !deleting) { Text("Remove") }
                    }
                }
            }
        }
        item { Text(account.accountLabel(), style = MaterialTheme.typography.headlineSmall) }
        account.cleanString("email")?.let { item { AccountInfoRow("Email", it) } }
        account.cleanString("displayName")?.let { item { AccountInfoRow("Display name", it) } }
        item { AccountInfoRow("Status", account.optString("status").ifBlank { "unknown" }) }
        account.cleanString("lastError")?.let { item { AccountInfoRow("Last error", it) } }
        item { AccountInfoRow("Protocol", account.optString("protocol").uppercase()) }
        item { AccountInfoRow("Auth", account.optString("authType").ifBlank { "unknown" }) }
        account.cleanString("username")?.let { item { AccountInfoRow("Username", it) } }
        account.cleanString("imapHost")?.let { host ->
            item { AccountInfoRow("Incoming host", hostWithPort(host, account.optInt("imapPort"))) }
        }
        account.cleanString("smtpHost")?.let { host ->
            item { AccountInfoRow("SMTP host", hostWithPort(host, account.optInt("smtpPort"))) }
        }
        if (settings != null) {
            item { Text("Settings", style = MaterialTheme.typography.titleMedium) }
            item { AccountInfoRow("Notifications", if (settings.optBoolean("notifications", true)) "On" else "Off") }
            item { AccountInfoRow("Sync interval", "${settings.optInt("syncIntervalMinutes", 15)} minutes") }
            item { AccountInfoRow("Remote images", if (settings.optBoolean("showRemoteImages")) "Shown" else "Blocked") }
            item { AccountInfoRow("Leave on server", if (settings.optBoolean("leaveOnServer", true)) "Yes" else "No") }
        }
        if (capabilities != null) {
            item { Text("Capabilities", style = MaterialTheme.typography.titleMedium) }
            item {
                Text(
                    listOf("folders", "push", "rules", "vacation")
                        .filter { capabilities.optBoolean(it) }
                        .joinToString(", ")
                        .ifBlank { "None advertised" },
                )
            }
        }
        if (confirmingDelete) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Remove this mail account?", style = MaterialTheme.typography.titleMedium)
                        Text("This removes the account configuration from jmail. It does not delete messages from the mail server.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { confirmingDelete = false }, enabled = !deleting) { Text("Cancel") }
                            Button(
                                enabled = !deleting,
                                onClick = {
                                    val id = accountId
                                    if (id == null) {
                                        status = "Account is missing its ID."
                                        confirmingDelete = false
                                        return@Button
                                    }
                                    deleting = true
                                    status = "Removing account..."
                                    Thread {
                                        runCatching { api.deleteAccount(id) }
                                            .onSuccess { runOnMain { deleted() } }
                                            .onFailure {
                                                runOnMain {
                                                    deleting = false
                                                    status = it.message
                                                }
                                            }
                                    }.start()
                                },
                            ) { Text("Remove account") }
                        }
                    }
                }
            }
        }
        status?.let {
            item {
                Text(
                    it,
                    color = if (it == "Removing account...") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AccountInfoRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountEditorScreen(
    api: JmailApi,
    account: JSONObject? = null,
    close: () -> Unit,
    done: (JSONObject) -> Unit,
) {
    val accountId = account?.cleanString("id")
    val accountSettings = account?.optJSONObject("settings")
    var email by remember(accountId) { mutableStateOf(account?.cleanString("email").orEmpty()) }
    var displayName by remember(accountId) { mutableStateOf(account?.cleanString("displayName").orEmpty()) }
    var protocol by remember(accountId) { mutableStateOf(account?.cleanString("protocol") ?: "imap") }
    var authType by remember(accountId) { mutableStateOf(account?.cleanString("authType") ?: "keycloak") }
    var incomingHost by remember(accountId) { mutableStateOf(account?.cleanString("imapHost").orEmpty()) }
    var incomingPort by remember(accountId) { mutableStateOf(account?.optInt("imapPort")?.takeIf { it > 0 }?.toString() ?: "993") }
    var smtpHost by remember(accountId) { mutableStateOf(account?.cleanString("smtpHost").orEmpty()) }
    var smtpPort by remember(accountId) { mutableStateOf(account?.optInt("smtpPort")?.takeIf { it > 0 }?.toString() ?: "587") }
    var username by remember(accountId) { mutableStateOf(account?.cleanString("username").orEmpty()) }
    var secret by remember(accountId) { mutableStateOf("") }
    var showSecret by remember(accountId) { mutableStateOf(false) }
    var notifications by remember(accountId) { mutableStateOf(accountSettings?.optBoolean("notifications", true) ?: true) }
    var leaveOnServer by remember(accountId) { mutableStateOf(accountSettings?.optBoolean("leaveOnServer", true) ?: true) }
    var status by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editing = account != null

    fun selectProtocol(next: String) {
        protocol = next
        incomingPort = if (next == "imap") "993" else "995"
    }

    fun submit() {
        val emailText = email.trim()
        val incomingPortNumber = incomingPort.toIntOrNull()
        val smtpPortNumber = smtpPort.toIntOrNull()
        val usernameText = username.trim().ifBlank { emailText }
        when {
            emailText.isBlank() || !emailText.contains("@") -> {
                status = "Enter a valid email address."
                return
            }
            incomingHost.isBlank() -> {
                status = "Enter an incoming mail host."
                return
            }
            incomingPortNumber == null || incomingPortNumber <= 0 -> {
                status = "Enter a valid incoming port."
                return
            }
            smtpHost.isBlank() -> {
                status = "Enter an SMTP host."
                return
            }
            smtpPortNumber == null || smtpPortNumber <= 0 -> {
                status = "Enter a valid SMTP port."
                return
            }
            usernameText.isBlank() -> {
                status = "Enter a username."
                return
            }
            !editing && authType == "password" && secret.isBlank() -> {
                status = "Enter the account password or app password."
                return
            }
        }
        if (editing && accountId == null) {
            status = "Account is missing its ID."
            return
        }
        val body = JSONObject()
            .put("email", emailText)
            .put("displayName", displayName.trim().ifBlank { JSONObject.NULL })
            .put("protocol", protocol)
            .put("authType", authType)
            .put("imapHost", incomingHost.trim())
            .put("imapPort", incomingPortNumber)
            .put("smtpHost", smtpHost.trim())
            .put("smtpPort", smtpPortNumber)
            .put("username", usernameText)
            .put(
                "settings",
                JSONObject()
                    .put("notifications", notifications)
                    .put("syncIntervalMinutes", 15)
                    .put("signature", "")
                    .put("showRemoteImages", false)
                    .put("leaveOnServer", leaveOnServer)
                    .put("archiveFolder", JSONObject.NULL)
                    .put("sentFolder", JSONObject.NULL)
                    .put("trashFolder", JSONObject.NULL)
                    .put("junkFolder", JSONObject.NULL),
            )
        if (authType == "password" && secret.isNotBlank()) body.put("secret", secret)
        saving = true
        status = if (editing) "Saving account..." else "Adding account..."
        Thread {
            runCatching {
                if (editing) api.updateAccount(accountId ?: error("Account is missing its ID."), body) else api.addAccount(body)
            }
                .onSuccess { runOnMain { done(it) } }
                .onFailure {
                    runOnMain {
                        saving = false
                        status = it.message
                    }
                }
        }.start()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editing) "Edit mail account" else "Add mail account") },
                navigationIcon = {
                    IconButton(onClick = close, enabled = !saving) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cancel")
                    }
                },
                actions = {
                    TextButton(onClick = { submit() }, enabled = !saving) {
                        Text(if (saving) "Saving..." else "Save")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard(Icons.Default.Email, "Identity") {
                OutlinedTextField(
                    email,
                    { email = it },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Email address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                OutlinedTextField(
                    displayName,
                    { displayName = it },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Display name") },
                )
            }
            SettingsCard(Icons.Default.Dns, "Servers") {
                Text(
                    "Protocol",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("imap" to "IMAP", "pop3" to "POP3").forEachIndexed { index, (value, label) ->
                        SegmentedButton(
                            selected = protocol == value,
                            onClick = { selectProtocol(value) },
                            enabled = !saving,
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(label) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        incomingHost,
                        { incomingHost = it },
                        Modifier.weight(1f),
                        singleLine = true,
                        enabled = !saving,
                        label = { Text(if (protocol == "imap") "IMAP host" else "POP3 host") },
                    )
                    OutlinedTextField(
                        incomingPort,
                        { incomingPort = it },
                        Modifier.width(110.dp),
                        singleLine = true,
                        enabled = !saving,
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        smtpHost,
                        { smtpHost = it },
                        Modifier.weight(1f),
                        singleLine = true,
                        enabled = !saving,
                        label = { Text("SMTP host") },
                    )
                    OutlinedTextField(
                        smtpPort,
                        { smtpPort = it },
                        Modifier.width(110.dp),
                        singleLine = true,
                        enabled = !saving,
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
            SettingsCard(Icons.Default.Lock, "Authentication") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("keycloak" to "Keycloak", "password" to "Password").forEachIndexed { index, (value, label) ->
                        SegmentedButton(
                            selected = authType == value,
                            onClick = { authType = value },
                            enabled = !saving,
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(label) }
                    }
                }
                OutlinedTextField(
                    username,
                    { username = it },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !saving,
                    label = { Text("Username") },
                    placeholder = { Text("Defaults to email address") },
                )
                if (authType == "password") {
                    OutlinedTextField(
                        secret,
                        { secret = it },
                        Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !saving,
                        label = { Text("Password or app password") },
                        placeholder = { if (editing) Text("Leave blank to keep current secret") },
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showSecret = !showSecret }, enabled = !saving) {
                                Icon(
                                    if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    if (showSecret) "Hide password" else "Show password",
                                )
                            }
                        },
                    )
                } else {
                    Text(
                        "Keycloak auth uses your signed-in jmail identity. No account password is stored on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SettingsCard(Icons.Default.Settings, "Options") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable notifications", modifier = Modifier.weight(1f))
                    Switch(checked = notifications, onCheckedChange = { notifications = it }, enabled = !saving)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Leave mail on server", modifier = Modifier.weight(1f))
                    Switch(checked = leaveOnServer, onCheckedChange = { leaveOnServer = it }, enabled = !saving)
                }
            }
            status?.let {
                Text(
                    it,
                    color = if (it == "Adding account..." || it == "Saving account...") {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
            Box(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageDetailScreen(
    api: JmailApi,
    summary: JSONObject,
    folder: String,
    folders: List<JSONObject>,
    isJunk: Boolean,
    back: () -> Unit,
    compose: (ComposeDraft) -> Unit,
    afterAction: () -> Unit,
    afterPatch: (JSONObject.() -> Unit) -> Unit,
) {
    var detail by remember { mutableStateOf<JSONObject?>(null) }
    var moving by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var acting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showingHeaders by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val uid = summary.optInt("uid")

    fun runDeleteAction() {
        acting = true
        error = null
        Thread {
            runCatching { api.action(folder, uid, "delete") }
                .onSuccess { runOnMain(afterAction) }
                .onFailure {
                    runOnMain {
                        acting = false
                        error = it.message
                    }
                }
        }.start()
    }

    // Same as the web app: no confirmation, the message moves at once and the
    // result of training Rspamd is reported afterwards.
    fun runSpamAction(asSpam: Boolean) {
        acting = true
        error = null
        val action = if (asSpam) "markSpam" else "notSpam"
        Thread {
            runCatching { api.action(folder, uid, action) }
                .onSuccess { result ->
                    runOnMain {
                        showSpamReport(context, asSpam, result)
                        afterAction()
                    }
                }
                .onFailure {
                    runOnMain {
                        acting = false
                        error = it.message
                    }
                }
        }.start()
    }

    fun runDetailPatchAction(action: String, patch: JSONObject.() -> Unit, message: JSONObject) {
        acting = true
        error = null
        Thread {
            runCatching { api.action(folder, uid, action) }
                .onSuccess {
                    runOnMain {
                        detail = JSONObject(message.toString()).apply(patch)
                        afterPatch(patch)
                        acting = false
                    }
                }
                .onFailure {
                    runOnMain {
                        acting = false
                        error = it.message
                    }
                }
        }.start()
    }

    fun runDetailMoveAction(targetPath: String) {
        acting = true
        error = null
        Thread {
            runCatching { api.action(folder, uid, "move", targetPath) }
                .onSuccess { runOnMain(afterAction) }
                .onFailure {
                    runOnMain {
                        acting = false
                        error = it.message
                    }
                }
        }.start()
    }

    LaunchedEffect(uid, folder) {
        detail = null
        error = null
        moving = false
        confirmingDelete = false
        runCatching { withContext(Dispatchers.IO) { api.message(folder, uid) } }
            .onSuccess { message ->
                detail = message
                // Opening marks the message read on the server; show it read in the list too.
                if (!summary.optBoolean("seen") && message.optBoolean("seen")) afterPatch { put("seen", true) }
            }
            .onFailure { error = it.message }
    }

    val message = detail

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(folderDisplayName(folder)) },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    message?.let { message ->
                        val seen = message.optBoolean("seen")
                        val flagged = message.optBoolean("flagged")
                        IconButton(
                            enabled = !acting,
                            onClick = {
                                runDetailPatchAction(
                                    if (flagged) "unflag" else "flag",
                                    { put("flagged", !flagged) },
                                    message,
                                )
                            },
                        ) {
                            Icon(
                                if (flagged) Icons.Default.Star else Icons.Default.StarBorder,
                                if (flagged) "Unstar" else "Star",
                                tint = if (flagged) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        IconButton(onClick = { confirmingDelete = true }, enabled = !acting) {
                            Icon(Icons.Default.Delete, "Delete")
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, enabled = !acting) {
                                Icon(Icons.Default.MoreVert, "More options")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (seen) "Mark as unread" else "Mark as read") },
                                    onClick = {
                                        menuOpen = false
                                        runDetailPatchAction(
                                            if (seen) "markUnseen" else "markSeen",
                                            { put("seen", !seen) },
                                            message,
                                        )
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (moving) "Cancel move" else "Move to folder") },
                                    onClick = {
                                        menuOpen = false
                                        moving = !moving
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isJunk) "Not spam" else "Report spam") },
                                    onClick = {
                                        menuOpen = false
                                        runSpamAction(asSpam = !isJunk)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Show headers") },
                                    onClick = {
                                        menuOpen = false
                                        showingHeaders = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            message?.let { message ->
                ReplyBar(
                    enabled = !acting,
                    onReply = { compose(replyDraft(message, folder, uid)) },
                    onForward = { compose(forwardDraft(message)) },
                )
            }
        },
    ) { padding ->
        // A plain scrolling Column, not a LazyColumn: the HTML body's WebView is
        // sized to its full content height, which a lazy list can't measure.
        val scrollState = rememberScrollState()
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(scrollState).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (message == null) {
                Text("Loading message...")
                return@Column
            }
            Text(
                message.optString("subject").ifBlank { "(No subject)" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            MessageContent(api, message, folder, uid, isJunk, scrollState) {
                if (moving) {
                    Text("Move to", style = MaterialTheme.typography.titleMedium)
                    folders.filter { it.optBoolean("selectable", true) && it.optString("path") != folder }.forEach { target ->
                        val targetPath = target.optString("path")
                        Button(
                            onClick = { runDetailMoveAction(targetPath) },
                            enabled = !acting,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(target.optString("name").ifBlank { targetPath })
                        }
                    }
                }
            }
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { if (!acting) confirmingDelete = false },
            icon = { Icon(Icons.Default.Delete, null) },
            title = { Text("Delete this message?") },
            text = { Text("This moves the message out of the current folder.") },
            confirmButton = {
                TextButton(onClick = { runDeleteAction() }, enabled = !acting) {
                    Text(if (acting) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }, enabled = !acting) { Text("Cancel") }
            },
        )
    }

    if (showingHeaders && message != null) {
        MessageHeadersDialog(message.optString("rawHeaders")) { showingHeaders = false }
    }
}

/**
 * One message's sender, attachments and body, for a Column scrolled by
 * [scrollState]. [belowHeader] goes between the sender and the rest.
 */
@Composable
private fun MessageContent(
    api: JmailApi,
    message: JSONObject,
    folder: String,
    uid: Int,
    isJunk: Boolean,
    scrollState: ScrollState,
    belowHeader: @Composable () -> Unit = {},
) {
    // The HTML being shown and whether it was prepared with its images.
    var body by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attachmentStatus by remember { mutableStateOf<String?>(null) }
    var downloadingPartId by remember { mutableStateOf<String?>(null) }
    var showImages by remember { mutableStateOf(false) }
    var showingAuth by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val auth = remember(message) { authSummary(message.optString("rawHeaders")) }

    val loadedHtml = message.cleanString("html")
    LaunchedEffect(loadedHtml, showImages) {
        val html = loadedHtml ?: return@LaunchedEffect
        // Embedded (cid:) images are message parts. Like remote ones, they are
        // only fetched and shown once the user asks for images.
        val rendered = if (!showImages) html else withContext(Dispatchers.IO) {
            runCatching {
                embedInlineImages(html, inlineParts(message.optJSONArray("attachments"))) { partId ->
                    api.downloadAttachment(folder, uid, partId)
                }
            }.getOrDefault(html)
        }
        body = rendered to showImages
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val sender = message.senderDisplay()
        val senderAddress = message.optJSONArray("from")?.optJSONObject(0)?.cleanString("address")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SenderAvatar(label = sender, selected = false, enabled = false, onClick = {})
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        sender,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (auth.hasFailure) {
                        IconButton(onClick = { showingAuth = true }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Default.Error,
                                "Sender authentication failed",
                                tint = Color(0xFFD32F2F),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (senderAddress != null && !senderAddress.equals(sender, ignoreCase = true)) {
                    SelectionContainer {
                        Text(
                            senderAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    addressLine("To", message.optJSONArray("to")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatFullDate(message.optString("date"), TimeFormat.use24Hour),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider()
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        attachmentStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        belowHeader()
        val html = message.cleanString("html")
        val embeddedCids = remember(html) { html?.let { referencedCids(it) } ?: emptySet() }
        // Inline images shown in the body aren't listed again as attachments.
        val attachments = message.optJSONArray("attachments").let { array ->
            array?.objects().orEmpty().filterNot { part ->
                val cid = part.cleanString("contentId")?.trim('<', '>')?.lowercase()
                part.optBoolean("inline") && cid != null && cid in embeddedCids
            }
        }
        if (attachments.isNotEmpty()) {
            Text("Attachments", style = MaterialTheme.typography.titleMedium)
            attachments.forEach { attachment ->
                val partId = attachment.cleanString("partId")
                val filename = attachment.cleanString("filename") ?: "Attachment"
                val contentType = attachment.optString("contentType").ifBlank { "application/octet-stream" }
                val downloading = downloadingPartId == partId
                val attachmentDownloadInFlight = downloadingPartId != null
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.AttachFile, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(
                                filename,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "$contentType · ${formatBytes(attachment.optLong("size"))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(enabled = partId != null && !attachmentDownloadInFlight, onClick = {
                            val attachmentPartId = partId ?: return@TextButton
                            downloadingPartId = attachmentPartId
                            error = null
                            attachmentStatus = "Downloading $filename..."
                            Thread {
                                runCatching { api.downloadAttachment(folder, uid, attachmentPartId) }
                                    .onSuccess { bytes ->
                                        runOnMain {
                                            runCatching {
                                                shareAttachment(context, filename, contentType, bytes)
                                            }.onSuccess {
                                                downloadingPartId = null
                                                attachmentStatus = "Downloaded $filename (${formatBytes(bytes.size.toLong())})"
                                            }.onFailure {
                                                downloadingPartId = null
                                                error = it.message
                                            }
                                        }
                                    }
                                    .onFailure {
                                        runOnMain {
                                            downloadingPartId = null
                                            error = it.message
                                        }
                                    }
                            }.start()
                        }) { Text(if (downloading) "Downloading..." else "Download") }
                    }
                }
            }
        }
        val text = message.optString("text")
        if (html != null) {
            if (isJunk) {
                Text(
                    "This message is in Junk, so its links are turned off.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val rendered = body
            if (rendered?.second != true && hasImages(html)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Images are hidden.",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { showImages = true }, enabled = !showImages) {
                        Text(if (showImages) "Loading images..." else "Show images")
                    }
                }
            }
            if (rendered == null) {
                Text("Loading message body...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                MessageHtmlBody(
                    html = rendered.first,
                    showImages = rendered.second,
                    linksEnabled = !isJunk,
                    scrollState = scrollState,
                ) { url ->
                    runCatching {
                        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
                    }
                }
            }
        } else {
            SelectionContainer { Text(text) }
        }
    }

    if (showingAuth) {
        AlertDialog(
            onDismissRequest = { showingAuth = false },
            icon = { Icon(Icons.Default.Error, null, tint = Color(0xFFD32F2F)) },
            title = { Text("Sender could not be verified") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "This message failed sender authentication, so it may not really be from " +
                            (message.optJSONArray("from")?.optJSONObject(0)?.cleanString("address") ?: "this sender") +
                            ". Be careful with links and attachments.",
                    )
                    auth.checks.forEach { check ->
                        Text(
                            "${authMethodLabel(check.method)}: ${check.result}",
                            fontWeight = if (check.failed) FontWeight.Bold else FontWeight.Normal,
                            color = if (check.failed) Color(0xFFD32F2F) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    auth.source?.let {
                        Text(
                            "Source: $it header",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showingAuth = false }) { Text("OK") } },
        )
    }
}

@Composable
private fun ReplyBar(enabled: Boolean, onReply: () -> Unit, onForward: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalButton(onClick = onReply, enabled = enabled, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.Reply, null, modifier = Modifier.size(18.dp))
                Text("Reply", modifier = Modifier.padding(start = 8.dp))
            }
            FilledTonalButton(onClick = onForward, enabled = enabled, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.Forward, null, modifier = Modifier.size(18.dp))
                Text("Forward", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

private fun conversationKey(message: JSONObject): String = "${message.optString("folder")}:${message.optInt("uid")}"

/**
 * The conversation around message [uid] of [folder], oldest message first.
 * Unread messages, the newest one and [focusUid] start expanded; expanding a
 * message is what loads it and marks it read. A message on its own, or one
 * whose conversation can't be loaded, is shown by [single] instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationScreen(
    api: JmailApi,
    folder: String,
    uid: Int,
    focusUid: Int?,
    folders: List<JSONObject>,
    refreshKey: Int,
    back: () -> Unit,
    compose: (ComposeDraft) -> Unit,
    /** Called with the listed folder's messages when their read or starred state may have changed. */
    onChanged: (List<JSONObject>) -> Unit,
    /** Called when messages were moved or deleted: those of the listed folder, and whether none are left in it. */
    onRemoved: (Set<Int>, Boolean) -> Unit,
    single: @Composable () -> Unit,
) {
    var messages by remember { mutableStateOf<List<JSONObject>?>(null) }
    var showSingle by remember { mutableStateOf(false) }
    // Decided when a message first appears, so marking it read doesn't fold it again.
    var expanded by remember { mutableStateOf(mapOf<String, Boolean>()) }
    var details by remember { mutableStateOf(mapOf<String, JSONObject>()) }
    var startKey by remember { mutableStateOf<String?>(null) }
    var startY by remember { mutableStateOf<Int?>(null) }
    var acting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<List<JSONObject>?>(null) }
    var pendingMove by remember { mutableStateOf<List<JSONObject>?>(null) }
    var shownHeaders by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val shown = messages.orEmpty()
    // Actions on the conversation cover its messages in this folder only, so
    // deleting it from the Inbox keeps your replies in Sent.
    val own = shown.filter { it.optString("folder") == folder }
    val anchorUid = if (own.isEmpty() || own.any { it.messageUid() == uid }) uid else own.last().optInt("uid")

    LaunchedEffect(anchorUid, refreshKey) {
        if (showSingle) return@LaunchedEffect
        runCatching { withContext(Dispatchers.IO) { api.conversation(folder, anchorUid).objects() } }
            .onSuccess { loaded ->
                if (messages == null && loaded.size <= 1) {
                    showSingle = true
                } else if (loaded.isNotEmpty()) {
                    val isFocus = { message: JSONObject ->
                        focusUid != null && message.optString("folder") == folder && message.messageUid() == focusUid
                    }
                    expanded = loaded.associate { message ->
                        val key = conversationKey(message)
                        key to (expanded[key] ?: (!message.optBoolean("seen") || message === loaded.last() || isFocus(message)))
                    }
                    if (startKey == null) {
                        val start = loaded.firstOrNull(isFocus) ?: loaded.first { expanded[conversationKey(it)] == true }
                        startKey = conversationKey(start)
                    }
                    messages = loaded
                }
            }
            .onFailure {
                if (it is CancellationException) throw it
                // A failed reload keeps what is already shown.
                if (messages == null) showSingle = true
            }
    }
    if (showSingle) {
        single()
        return
    }

    // Start at the first expanded message, past the ones already read. Messages
    // load in one by one, so keep at it for a moment unless the user scrolls.
    LaunchedEffect(startKey) {
        if (startKey == null) return@LaunchedEffect
        var last = scrollState.value
        withTimeoutOrNull(5_000) {
            snapshotFlow { startY?.let { minOf(it, scrollState.maxValue) } }
                .filterNotNull()
                .takeWhile { !scrollState.isScrollInProgress && scrollState.value == last }
                .collect { target ->
                    scrollState.scrollTo(target)
                    last = scrollState.value
                }
        }
    }

    fun patchMessages(keys: Set<String>, patch: JSONObject.() -> Unit) {
        val patched = messages.orEmpty().map { message ->
            if (conversationKey(message) in keys) JSONObject(message.toString()).apply(patch) else message
        }
        messages = patched
        onChanged(patched.filter { it.optString("folder") == folder })
    }

    /** Runs [action] on [targets], which share a folder. Without a [patch] they leave that folder. */
    fun run(targets: List<JSONObject>, action: String, targetFolder: String? = null, patch: (JSONObject.() -> Unit)? = null) {
        val from = targets.firstOrNull()?.optString("folder") ?: return
        val uids = targets.mapNotNull { it.messageUid() }
        val keys = targets.map(::conversationKey).toSet()
        acting = true
        error = null
        Thread {
            runCatching { api.action(from, uids, action, targetFolder) }
                .onSuccess { result ->
                    runOnMain {
                        acting = false
                        pendingDelete = null
                        pendingMove = null
                        if (patch != null) {
                            patchMessages(keys, patch)
                        } else {
                            if (action == "markSpam" || action == "notSpam") {
                                showSpamReport(context, action == "markSpam", result)
                            }
                            val left = messages.orEmpty().filterNot { conversationKey(it) in keys }
                            // Keep the last view while closing, rather than flash an empty one.
                            val close = left.none { it.optString("folder") == folder }
                            if (!close) messages = left
                            onRemoved(if (from == folder) uids.toSet() else emptySet(), close)
                        }
                    }
                }
                .onFailure {
                    runOnMain {
                        acting = false
                        pendingDelete = null
                        pendingMove = null
                        error = it.message
                    }
                }
        }.start()
    }

    fun reply(message: JSONObject, detail: JSONObject) =
        compose(replyDraft(detail, message.optString("folder"), message.optInt("uid")))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(folderDisplayName(folder)) },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    if (own.isNotEmpty()) {
                        IconButton(onClick = { pendingDelete = own }, enabled = !acting) {
                            Icon(Icons.Default.Delete, "Delete conversation")
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, enabled = !acting) {
                                Icon(Icons.Default.MoreVert, "Conversation options")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Move conversation") },
                                    onClick = {
                                        menuOpen = false
                                        pendingMove = own
                                    },
                                )
                                val isJunk = isJunkFolder(folder, folders)
                                DropdownMenuItem(
                                    text = { Text(if (isJunk) "Conversation is not spam" else "Report conversation as spam") },
                                    onClick = {
                                        menuOpen = false
                                        run(own, if (isJunk) "notSpam" else "markSpam")
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            val newest = shown.lastOrNull()
            val detail = newest?.let { details[conversationKey(it)] }
            if (newest != null && detail != null) {
                ReplyBar(
                    enabled = !acting,
                    onReply = { reply(newest, detail) },
                    onForward = { compose(forwardDraft(detail)) },
                )
            }
        },
    ) { padding ->
        // Not a LazyColumn, for the same reason as in MessageDetailScreen.
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(scrollState).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (messages == null) {
                Text("Loading conversation...")
                return@Column
            }
            Column {
                Text(
                    shown.first().optString("subject").ifBlank { "(No subject)" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${shown.size} message${if (shown.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            shown.forEach { message ->
                val messageKey = conversationKey(message)
                val messageFolder = message.optString("folder")
                key(messageKey) {
                    OutlinedCard(
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (messageKey == startKey) {
                                    Modifier.onGloballyPositioned { startY = it.positionInParent().y.roundToInt() }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        // Named only when it differs from the folder being read.
                        val folderLabel = messageFolder.takeIf { it != folder }?.let(::folderDisplayName)
                        if (expanded[messageKey] == true) {
                            val seen = message.optBoolean("seen")
                            val flagged = message.optBoolean("flagged")
                            ExpandedMessage(
                                api = api,
                                message = message,
                                detail = details[messageKey],
                                folderLabel = folderLabel,
                                isJunk = isJunkFolder(messageFolder, folders),
                                enabled = !acting,
                                scrollState = scrollState,
                                onLoaded = { detail ->
                                    details = details + (messageKey to detail)
                                    // Loading marks the message read on the server; show it here and in the list.
                                    if (!seen && detail.optBoolean("seen")) patchMessages(setOf(messageKey)) { put("seen", true) }
                                },
                                onCollapse = { expanded = expanded + (messageKey to false) },
                                onStar = {
                                    run(listOf(message), if (flagged) "unflag" else "flag") { put("flagged", !flagged) }
                                },
                                onToggleSeen = {
                                    run(listOf(message), if (seen) "markUnseen" else "markSeen") { put("seen", !seen) }
                                },
                                onReply = { reply(message, it) },
                                onForward = { compose(forwardDraft(it)) },
                                onMove = { pendingMove = listOf(message) },
                                onDelete = { pendingDelete = listOf(message) },
                                onShowHeaders = { shownHeaders = it.optString("rawHeaders") },
                            )
                        } else {
                            CollapsedMessage(message, folderLabel) { expanded = expanded + (messageKey to true) }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { targets ->
        AlertDialog(
            onDismissRequest = { if (!acting) pendingDelete = null },
            icon = { Icon(Icons.Default.Delete, null) },
            title = { Text(if (targets.size == 1) "Delete this message?" else "Delete ${targets.size} messages?") },
            text = {
                val from = folderDisplayName(targets.first().optString("folder"))
                Text(
                    if (targets.size == 1) {
                        "This moves the message out of $from."
                    } else {
                        "This moves the conversation's messages out of $from. Its messages in other folders stay."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { run(targets, "delete") }, enabled = !acting) {
                    Text(if (acting) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }, enabled = !acting) { Text("Cancel") }
            },
        )
    }

    pendingMove?.let { targets ->
        val from = targets.first().optString("folder")
        AlertDialog(
            onDismissRequest = { if (!acting) pendingMove = null },
            title = { Text(if (targets.size == 1) "Move message to" else "Move ${targets.size} messages to") },
            text = {
                LazyColumn {
                    items(folders.filter { it.optBoolean("selectable", true) && it.optString("path") != from }) { target ->
                        val path = target.optString("path")
                        val name = target.optString("name").ifBlank { path }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !acting) { run(targets, "move", path) }
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(folderIcon(name, path), null)
                            Text(name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingMove = null }, enabled = !acting) { Text("Cancel") }
            },
        )
    }

    shownHeaders?.let { headers -> MessageHeadersDialog(headers) { shownHeaders = null } }
}

@Composable
private fun FolderBadge(label: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CollapsedMessage(message: JSONObject, folderLabel: String?, onExpand: () -> Unit) {
    val seen = message.optBoolean("seen")
    val sender = message.senderDisplay()
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Show message", onClick = onExpand).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SenderAvatar(label = sender, selected = false, enabled = false, onClick = {})
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    sender,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (seen) FontWeight.Normal else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                folderLabel?.let { FolderBadge(it) }
            }
            Text(
                message.optString("preview"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (message.optBoolean("flagged")) {
            Icon(Icons.Default.Star, "Starred", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Text(
            formatListDate(message.optString("date"), TimeFormat.use24Hour),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** An open message of a conversation. Loads its [detail] when that isn't there yet. */
@Composable
private fun ExpandedMessage(
    api: JmailApi,
    message: JSONObject,
    detail: JSONObject?,
    folderLabel: String?,
    isJunk: Boolean,
    enabled: Boolean,
    scrollState: ScrollState,
    onLoaded: (JSONObject) -> Unit,
    onCollapse: () -> Unit,
    onStar: () -> Unit,
    onToggleSeen: () -> Unit,
    onReply: (JSONObject) -> Unit,
    onForward: (JSONObject) -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onShowHeaders: (JSONObject) -> Unit,
) {
    val folder = message.optString("folder")
    val uid = message.optInt("uid")
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    val currentOnLoaded by rememberUpdatedState(onLoaded)
    LaunchedEffect(attempt) {
        if (detail != null) return@LaunchedEffect
        error = null
        runCatching { withContext(Dispatchers.IO) { api.message(folder, uid) } }
            .onSuccess { currentOnLoaded(it) }
            .onFailure { if (it is CancellationException) throw it else error = it.message ?: "The message could not be loaded." }
    }
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            folderLabel?.let { FolderBadge(it) }
            Spacer(Modifier.weight(1f))
            val flagged = message.optBoolean("flagged")
            IconButton(onClick = onStar, enabled = enabled) {
                Icon(
                    if (flagged) Icons.Default.Star else Icons.Default.StarBorder,
                    if (flagged) "Unstar" else "Star",
                    tint = if (flagged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                    Icon(Icons.Default.MoreVert, "Message options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    @Composable
                    fun Option(label: String, onClick: () -> Unit) {
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                menuOpen = false
                                onClick()
                            },
                        )
                    }
                    if (detail != null) {
                        Option("Reply") { onReply(detail) }
                        Option("Forward") { onForward(detail) }
                    }
                    Option(if (message.optBoolean("seen")) "Mark as unread" else "Mark as read", onToggleSeen)
                    Option("Move to folder", onMove)
                    Option("Delete", onDelete)
                    if (detail != null) Option("Show headers") { onShowHeaders(detail) }
                }
            }
            IconButton(onClick = onCollapse) { Icon(Icons.Default.ExpandLess, "Collapse message") }
        }
        if (detail != null) {
            MessageContent(api, detail, folder, uid, isJunk, scrollState)
        } else if (error != null) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { attempt++ }) { Text("Try again") }
        } else {
            Text("Loading message...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MessageHeadersDialog(rawHeaders: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close") }
                    Text(
                        "Message headers",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                        clipboard.setPrimaryClip(ClipData.newPlainText("Message headers", rawHeaders))
                        Toast.makeText(context, "Headers copied", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(18.dp))
                        Text("Copy", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                HorizontalDivider()
                SelectionContainer(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        rawHeaders.ifBlank { "No headers available." },
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** The web app's spam-report notice (useMail.ts notifySpamReport), as a toast. */
private fun showSpamReport(context: Context, asSpam: Boolean, result: JSONObject) {
    val count = result.optInt("learned") + result.optInt("failed")
    val moved = if (asSpam) "Moved to Junk" else "Moved to Inbox"
    val text = when {
        !result.has("rspamdConfigured") -> "$moved."
        !result.optBoolean("rspamdConfigured") -> "$moved. Rspamd is not configured, so the filter was not trained."
        result.optInt("failed") > 0 ->
            "$moved, but Rspamd learning failed: ${result.optInt("failed")} of $count message(s) could not be learned as ${if (asSpam) "spam" else "ham"}."
        else -> "$moved and reported to Rspamd as ${if (asSpam) "spam" else "not spam"}."
    }
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
}

private data class ComposeDraft(
    val to: String = "",
    val cc: String = "",
    val bcc: String = "",
    val subject: String = "",
    val body: String = "",
    val inReplyToUid: Int? = null,
    val inReplyToFolder: String? = null,
)

private data class ComposeAttachment(
    val uri: Uri,
    val name: String,
    val size: Long,
    val mime: String,
)

private const val MAX_SEND_ATTACHMENTS = 10
private const val MAX_SEND_ATTACHMENT_BYTES = 10L * 1024 * 1024
private const val MAX_SEND_ATTACHMENTS_BYTES = 25L * 1024 * 1024

private fun queryAttachment(context: Context, uri: Uri): ComposeAttachment {
    val resolver = context.contentResolver
    var name = "attachment"
    var size = 0L
    runCatching {
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) cursor.getString(nameIdx)?.let { name = it }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
    }
    return ComposeAttachment(uri, name, size, resolver.getType(uri) ?: "application/octet-stream")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeScreen(api: JmailApi, draft: ComposeDraft, close: () -> Unit) {
    var to by remember(draft) { mutableStateOf(draft.to) }
    var cc by remember(draft) { mutableStateOf(draft.cc) }
    var bcc by remember(draft) { mutableStateOf(draft.bcc) }
    var subject by remember(draft) { mutableStateOf(draft.subject) }
    var body by remember(draft) { mutableStateOf(draft.body) }
    var status by remember(draft) { mutableStateOf<String?>(null) }
    var sending by remember(draft) { mutableStateOf(false) }
    var showCcBcc by remember(draft) { mutableStateOf(draft.cc.isNotBlank() || draft.bcc.isNotBlank()) }
    val context = LocalContext.current
    val attachments = remember(draft) { mutableStateListOf<ComposeAttachment>() }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        for (uri in uris) {
            if (attachments.size >= MAX_SEND_ATTACHMENTS) {
                status = "You can attach up to $MAX_SEND_ATTACHMENTS files."
                break
            }
            if (attachments.any { it.uri == uri }) continue
            val attachment = queryAttachment(context, uri)
            if (attachment.size > MAX_SEND_ATTACHMENT_BYTES) {
                status = "${attachment.name} is larger than ${formatBytes(MAX_SEND_ATTACHMENT_BYTES)}."
                continue
            }
            if (attachments.sumOf { it.size } + attachment.size > MAX_SEND_ATTACHMENTS_BYTES) {
                status = "Attachments exceed ${formatBytes(MAX_SEND_ATTACHMENTS_BYTES)} total."
                continue
            }
            attachments.add(attachment)
        }
    }

    fun submit() {
        val toText = to.trim()
        val ccText = cc.trim()
        val bccText = bcc.trim()
        val subjectText = subject.trim()
        val bodyText = body.trim()
        if (toText.isBlank()) {
            status = "Enter at least one recipient."
            return
        }
        for ((label, value) in listOf("To" to toText, "Cc" to ccText, "Bcc" to bccText)) {
            val invalid = invalidRecipients(value)
            if (invalid.isNotEmpty()) {
                status = "$label has invalid recipient(s): ${invalid.joinToString(", ")}"
                return
            }
        }
        if (subjectText.isBlank() && bodyText.isBlank()) {
            status = "Enter a subject or message body."
            return
        }
        sending = true
        status = "Sending..."
        val pendingAttachments = attachments.toList()
        Thread {
            runCatching {
                val outgoing = pendingAttachments.map { attachment ->
                    val bytes = context.contentResolver.openInputStream(attachment.uri)?.use { it.readBytes() }
                        ?: error("Couldn't read ${attachment.name}.")
                    OutgoingAttachment(
                        filename = attachment.name,
                        contentType = attachment.mime,
                        size = bytes.size.toLong(),
                        contentBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
                    )
                }
                api.send(
                    to = toText,
                    cc = ccText,
                    bcc = bccText,
                    subject = subjectText,
                    text = bodyText,
                    inReplyToUid = draft.inReplyToUid,
                    inReplyToFolder = draft.inReplyToFolder,
                    attachments = outgoing,
                )
            }
                .onSuccess { runOnMain { close() } }
                .onFailure {
                    runOnMain {
                        sending = false
                        status = it.message
                    }
                }
        }.start()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (draft.inReplyToUid != null) "Reply" else "New message") },
                navigationIcon = {
                    IconButton(onClick = close, enabled = !sending) {
                        Icon(Icons.Default.Close, "Discard")
                    }
                },
                actions = {
                    IconButton(onClick = { pickFiles.launch(arrayOf("*/*")) }, enabled = !sending) {
                        Icon(Icons.Default.AttachFile, "Attach files")
                    }
                    IconButton(onClick = { submit() }, enabled = !sending) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Send")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                to,
                { to = it },
                Modifier.fillMaxWidth(),
                enabled = !sending,
                singleLine = true,
                label = { Text("To") },
                trailingIcon = {
                    TextButton(onClick = { showCcBcc = !showCcBcc }, enabled = !sending) {
                        Text(if (showCcBcc) "Hide" else "Cc/Bcc")
                    }
                },
            )
            if (showCcBcc) {
                OutlinedTextField(cc, { cc = it }, Modifier.fillMaxWidth(), enabled = !sending, singleLine = true, label = { Text("Cc") })
                OutlinedTextField(bcc, { bcc = it }, Modifier.fillMaxWidth(), enabled = !sending, singleLine = true, label = { Text("Bcc") })
            }
            OutlinedTextField(subject, { subject = it }, Modifier.fillMaxWidth(), enabled = !sending, singleLine = true, label = { Text("Subject") })
            attachments.forEach { attachment ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.AttachFile, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.weight(1f)) {
                            Text(
                                attachment.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                formatBytes(attachment.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { attachments.remove(attachment) }, enabled = !sending) {
                            Icon(Icons.Default.Close, "Remove attachment")
                        }
                    }
                }
            }
            HorizontalDivider()
            OutlinedTextField(
                body,
                { body = it },
                Modifier.fillMaxWidth().heightIn(min = 240.dp),
                enabled = !sending,
                label = { Text("Message") },
            )
            status?.let { Text(it, color = if (it == "Sending...") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactsScreen(api: JmailApi, compose: (ComposeDraft) -> Unit) {
    val rows = remember { mutableStateListOf<JSONObject>() }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var selectedContact by remember { mutableStateOf<JSONObject?>(null) }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val activeQuery = query.trim()
    val contactsBusy = loading || deleting
    LaunchedEffect(activeQuery) {
        selectedIds = emptySet()
        selecting = false
        confirmingDelete = false
        loading = true
        error = null
        runCatching { withContext(Dispatchers.IO) { api.contacts(activeQuery) } }
            .onSuccess { rows.replace(it) }
            .onFailure { error = it.message }
        loading = false
    }
    if (adding) {
        ContactEditor(api, close = { adding = false }) {
            adding = false
            rows.add(it)
        }
        return
    }
    editing?.let { contact ->
        ContactEditor(api, contact = contact, close = { editing = null }) { updated ->
            editing = null
            selectedContact = updated
            val index = rows.indexOfFirst { it.optString("id") == updated.optString("id") }
            if (index >= 0) rows[index] = updated
        }
        return
    }
    selectedContact?.let { contact ->
        ContactDetail(
            contact = contact,
            back = { selectedContact = null },
            edit = { editing = contact },
            email = { address -> compose(ComposeDraft(to = address)) },
        )
        return
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Contacts", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        selecting = !selecting
                        selectedIds = emptySet()
                        confirmingDelete = false
                    }, enabled = !contactsBusy) {
                        Icon(
                            if (selecting) Icons.Default.Close else Icons.Default.Checklist,
                            if (selecting) "Cancel selection" else "Select contacts",
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    query,
                    { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !contactsBusy,
                    shape = RoundedCornerShape(28.dp),
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }, enabled = !contactsBusy) {
                                Icon(Icons.Default.Close, "Clear search")
                            }
                        }
                    },
                    placeholder = { Text("Search contacts") },
                )
            }
            if (selecting && selectedIds.isNotEmpty()) {
                item {
                    Button(onClick = { confirmingDelete = true }, enabled = !contactsBusy) {
                        Text("Delete selected (${selectedIds.size})")
                    }
                }
                if (confirmingDelete) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Delete selected contacts?", style = MaterialTheme.typography.titleMedium)
                                Text("This deletes ${selectedIds.size} selected contact(s) from the server.")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { confirmingDelete = false }, enabled = !deleting) { Text("Cancel") }
                                    Button(
                                        enabled = !deleting,
                                        onClick = {
                                            val ids = selectedIds
                                            if (ids.isEmpty()) return@Button
                                            deleting = true
                                            error = null
                                            Thread {
                                                val failedIds = ids.filter { id -> runCatching { api.deleteContact(id) }.isFailure }.toSet()
                                                val deletedIds = ids - failedIds
                                                runOnMain {
                                                    deleting = false
                                                    rows.removeAll { deletedIds.contains(it.optString("id")) }
                                                    if (failedIds.isEmpty()) {
                                                        selectedIds = emptySet()
                                                        selecting = false
                                                        confirmingDelete = false
                                                    } else {
                                                        selectedIds = failedIds
                                                        error = "Deleted ${deletedIds.size} contact(s). Failed to delete ${failedIds.size} contact(s)."
                                                    }
                                                }
                                            }.start()
                                        },
                                    ) { Text(if (deleting) "Deleting..." else "Delete selected") }
                                }
                            }
                        }
                    }
                }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            if (loading) {
                item { Text("Loading contacts...") }
            } else if (rows.isEmpty()) {
                item { Text(if (activeQuery.isBlank()) "No contacts" else "No contacts match \"$activeQuery\"") }
            }
            items(rows) { contact ->
                val id = contact.cleanString("id")
                val selected = id != null && selectedIds.contains(id)
                val rowEnabled = !contactsBusy && (!selecting || id != null)
                val title = contact.contactTitle()
                fun toggleSelection() {
                    val contactId = id ?: return
                    selectedIds = if (selected) selectedIds - contactId else selectedIds + contactId
                    if (!selecting) selecting = true
                    confirmingDelete = false
                }
                Surface(
                    onClick = {
                        if (rowEnabled) {
                            if (selecting) toggleSelection() else selectedContact = contact
                        }
                    },
                    enabled = rowEnabled,
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SenderAvatar(
                            label = title,
                            selected = selected,
                            enabled = rowEnabled,
                            onClick = { if (rowEnabled) toggleSelection() },
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            contact.cleanString("email")?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            item { Box(Modifier.height(72.dp)) }
        }
        ExtendedFloatingActionButton(
            onClick = { if (!contactsBusy) adding = true },
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("New contact") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 40.dp),
        )
    }
}

@Composable
private fun ContactDetail(contact: JSONObject, back: () -> Unit, edit: () -> Unit, email: (String) -> Unit) {
    val title = contact.contactTitle()
    val emailAddr = contact.cleanString("email")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(
                "Contact",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = edit) { Icon(Icons.Default.Edit, "Edit contact") }
        }
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(88.dp).clip(CircleShape).background(avatarColor(title)),
                contentAlignment = Alignment.Center,
            ) {
                Text(avatarInitial(title), color = Color.White, style = MaterialTheme.typography.displaySmall)
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            contact.cleanString("company")?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            emailAddr?.let { address ->
                FilledTonalButton(onClick = { email(address) }, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Default.Email, null, modifier = Modifier.size(18.dp))
                    Text("Email", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            emailAddr?.let { ContactInfoRow(Icons.Default.Email, "Email", it) }
            contact.cleanString("phone")?.let { ContactInfoRow(Icons.Default.Call, "Phone", it) }
            contact.cleanString("company")?.let { ContactInfoRow(Icons.Default.Business, "Company", it) }
            contact.cleanString("notes")?.let { ContactInfoRow(Icons.AutoMirrored.Filled.Notes, "Notes", it) }
        }
    }
}

@Composable
private fun ContactInfoRow(icon: ImageVector, label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ContactEditor(api: JmailApi, contact: JSONObject? = null, close: () -> Unit, done: (JSONObject) -> Unit) {
    val contactId = contact?.cleanString("id")
    var name by remember(contactId) { mutableStateOf(contact?.cleanString("displayName").orEmpty()) }
    var email by remember(contactId) { mutableStateOf(contact?.cleanString("email").orEmpty()) }
    var phone by remember(contactId) { mutableStateOf(contact?.cleanString("phone").orEmpty()) }
    var company by remember(contactId) { mutableStateOf(contact?.cleanString("company").orEmpty()) }
    var notes by remember(contactId) { mutableStateOf(contact?.cleanString("notes").orEmpty()) }
    var status by remember(contactId) { mutableStateOf<String?>(null) }
    var saving by remember(contactId) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (contact == null) "New contact" else "Edit contact", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), enabled = !saving, label = { Text("Name") })
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), enabled = !saving, label = { Text("Email") })
        OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), enabled = !saving, label = { Text("Phone") })
        OutlinedTextField(company, { company = it }, Modifier.fillMaxWidth(), enabled = !saving, label = { Text("Company") })
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), minLines = 3, enabled = !saving, label = { Text("Notes") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = close, enabled = !saving) { Text("Cancel") }
            Button(enabled = !saving, onClick = {
                val nameText = name.trim()
                val emailText = email.trim()
                val phoneText = phone.trim()
                val companyText = company.trim()
                val notesText = notes.trim()
                if (nameText.isBlank() && emailText.isBlank()) {
                    status = "Enter a name or email address."
                    return@Button
                }
                if (emailText.isNotBlank() && !emailText.contains("@")) {
                    status = "Enter a valid email address."
                    return@Button
                }
                if (contact != null && contactId == null) {
                    status = "Contact is missing its ID."
                    return@Button
                }
                saving = true
                status = "Saving..."
                Thread {
                    runCatching {
                        if (contact == null) api.createContact(nameText, emailText, phoneText, companyText, notesText)
                        else api.updateContact(contactId ?: error("Contact is missing its ID."), nameText, emailText, phoneText, companyText, notesText)
                    }
                        .onSuccess { runOnMain { done(it) } }
                        .onFailure {
                            runOnMain {
                                saving = false
                                status = it.message
                            }
                        }
                }.start()
            }) { Text(if (saving) "Saving..." else "Save") }
        }
        status?.let { Text(it, color = if (it == "Saving...") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun CalendarScreen(api: JmailApi) {
    val context = LocalContext.current
    val rows = remember { mutableStateListOf<JSONObject>() }
    var reloadNonce by remember { mutableStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        notice = "Importing..."
        Thread {
            runCatching {
                val content = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: error("Could not read this file.")
                api.importCalendar(content)
            }
                .onSuccess { result ->
                    val imported = result.optInt("imported")
                    ReminderScheduler.syncAsync(context)
                    runOnMain {
                        notice = "Imported $imported event${if (imported == 1) "" else "s"}."
                        reloadNonce++
                    }
                }
                .onFailure { runOnMain { notice = "Could not import this calendar file. ${it.message.orEmpty()}" } }
        }.start()
    }
    fun exportAll() {
        Thread {
            runCatching { api.exportCalendar() }
                .onSuccess { bytes -> runOnMain { shareAttachment(context, "jmail-calendar.ics", "text/calendar", bytes) } }
                .onFailure { runOnMain { notice = it.message } }
        }.start()
    }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var mode by remember { mutableStateOf(CalendarMode.Month) }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reloadNonce) {
        loading = true
        error = null
        runCatching {
            withContext(Dispatchers.IO) {
                api.events(
                    Instant.now().minus(30, ChronoUnit.DAYS).toString(),
                    Instant.now().plus(365, ChronoUnit.DAYS).toString(),
                )
            }
        }.onSuccess { rows.replace(it) }.onFailure { error = it.message }
        loading = false
    }
    if (adding) {
        EventEditor(api, initialDay = anchor, close = { adding = false }) {
            adding = false
            rows.add(it)
            // A repeating event creates many occurrences; fetch them all.
            if (it.cleanString("recurrence") != null) reloadNonce++
        }
        return
    }
    editing?.let { event ->
        EventEditor(api, event = event, close = { editing = null }) { updated ->
            editing = null
            val index = rows.indexOfFirst { it.optString("id") == updated.optString("id") }
            if (index >= 0) rows[index] = updated else rows.add(updated)
            if (event.cleanString("recurrence") != null || updated.cleanString("recurrence") != null) reloadNonce++
        }
        return
    }
    val events = rows.sortedBy { it.optString("startsAt") }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                CalendarHeader(
                    mode = mode,
                    anchor = anchor,
                    enabled = !loading,
                    onMode = {
                        mode = it
                        if (it == CalendarMode.Agenda) anchor = LocalDate.now()
                    },
                    onPrevious = { anchor = calendarShift(anchor, mode, -1) },
                    onToday = { anchor = LocalDate.now() },
                    onNext = { anchor = calendarShift(anchor, mode, 1) },
                    onImport = { importLauncher.launch(arrayOf("text/calendar", "text/x-vcalendar", "application/octet-stream", "*/*")) },
                    onExport = { exportAll() },
                )
            }
            notice?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            if (loading) {
                item { Text("Loading calendar...") }
            }
            when (mode) {
                CalendarMode.Agenda -> {
                    val today = LocalDate.now()
                    val upcoming = events.filter { (eventDate(it) ?: today) >= today }
                    if (!loading && upcoming.isEmpty()) {
                        item { Text("No upcoming events", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        val grouped = upcoming.groupBy { eventDate(it) ?: today }.toSortedMap()
                        grouped.forEach { (day, dayEvents) ->
                            item { AgendaDayHeader(day) }
                            dayEvents.forEach { event ->
                                item { CalendarEventCard(event, api, rows, onEdit = { editing = it }) { error = it } }
                            }
                        }
                    }
                }
                CalendarMode.Week -> weekDays(anchor).forEach { day ->
                    item { DayColumn(day, eventsForDay(events, day), api, rows, onEdit = { editing = it }) { error = it } }
                }
                CalendarMode.Month -> item {
                    MonthCalendarGrid(
                        anchor = anchor,
                        events = events,
                        enabled = !loading,
                        selectDay = { anchor = it; mode = CalendarMode.Agenda },
                        onEdit = { editing = it },
                    )
                }
            }
            item { Box(Modifier.height(72.dp)) }
        }
        ExtendedFloatingActionButton(
            onClick = { if (!loading) adding = true },
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("New event") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 40.dp),
        )
    }
}

private enum class CalendarMode { Agenda, Week, Month }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarHeader(
    mode: CalendarMode,
    anchor: LocalDate,
    enabled: Boolean,
    onMode: (CalendarMode) -> Unit,
    onPrevious: () -> Unit,
    onToday: () -> Unit,
    onNext: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                calendarTitle(anchor, mode),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (mode != CalendarMode.Agenda) {
                IconButton(onClick = onPrevious, enabled = enabled) {
                    Icon(Icons.Default.ChevronLeft, "Previous")
                }
                IconButton(onClick = onNext, enabled = enabled) {
                    Icon(Icons.Default.ChevronRight, "Next")
                }
            }
            IconButton(onClick = onToday, enabled = enabled) {
                Icon(Icons.Default.Today, "Jump to today")
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                    Icon(Icons.Default.MoreVert, "Calendar options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Import .ics") },
                        leadingIcon = { Icon(Icons.Default.FileUpload, null) },
                        onClick = {
                            menuOpen = false
                            onImport()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Export calendar") },
                        leadingIcon = { Icon(Icons.Default.FileDownload, null) },
                        onClick = {
                            menuOpen = false
                            onExport()
                        },
                    )
                }
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            CalendarMode.entries.forEachIndexed { index, entry ->
                SegmentedButton(
                    selected = mode == entry,
                    onClick = { onMode(entry) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(index, CalendarMode.entries.size),
                ) {
                    Text(entry.name)
                }
            }
        }
    }
}

@Composable
private fun AgendaDayHeader(day: LocalDate) {
    val isToday = day == LocalDate.now()
    Row(
        Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            day.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (isToday) {
            Text(
                "Today",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DayColumn(
    day: LocalDate,
    events: List<JSONObject>,
    api: JmailApi,
    rows: MutableList<JSONObject>,
    onEdit: (JSONObject) -> Unit,
    onError: (String?) -> Unit,
) {
    val isToday = day == LocalDate.now()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                day.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (isToday) {
                Text("Today", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (events.isEmpty()) {
            Text("No events", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        events.forEach { CalendarEventCard(it, api, rows, onEdit, onError) }
    }
}

@Composable
private fun MonthCalendarGrid(
    anchor: LocalDate,
    events: List<JSONObject>,
    enabled: Boolean,
    selectDay: (LocalDate) -> Unit,
    onEdit: (JSONObject) -> Unit,
) {
    val month = YearMonth.from(anchor)
    val today = LocalDate.now()
    val outline = MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, outline, RoundedCornerShape(16.dp)),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(
                    text = it,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        HorizontalDivider(color = outline)
        monthWeeks(anchor).forEachIndexed { weekIndex, week ->
            if (weekIndex > 0) HorizontalDivider(color = outline)
            Row(Modifier.fillMaxWidth().height(92.dp)) {
                week.forEach { day ->
                    val dayEvents = eventsForDay(events, day)
                    val inMonth = YearMonth.from(day) == month
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                if (inMonth) Color.Transparent
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            )
                            .clickable(enabled = enabled) { selectDay(day) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (day == today) {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    day.dayOfMonth.toString(),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            Text(
                                day.dayOfMonth.toString(),
                                color = if (inMonth) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        dayEvents.take(2).forEach { event ->
                            Text(
                                event.optString("title").ifBlank { "Untitled" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(enabled = enabled) { onEdit(event) }
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        if (dayEvents.size > 2) {
                            Text(
                                "+${dayEvents.size - 2} more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarEventCard(
    event: JSONObject,
    api: JmailApi,
    rows: MutableList<JSONObject>,
    onEdit: (JSONObject) -> Unit,
    onError: (String?) -> Unit,
) {
    var confirmingDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val eventId = event.cleanString("id")
    val location = event.cleanString("location")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(onClick = { if (!deleting) onEdit(event) }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary),
                )
                Column(
                    Modifier.weight(1f).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        event.optString("title").ifBlank { "Untitled event" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Default.AccessTime,
                            null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            formatEventTime(event),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (event.cleanString("recurrence") != null) {
                            Icon(
                                Icons.Default.Repeat,
                                recurrenceLabel(event.optString("recurrence")),
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!event.isNull("reminderMinutes") && event.has("reminderMinutes")) {
                            Icon(
                                Icons.Default.Notifications,
                                reminderLabel(event.optInt("reminderMinutes")),
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    location?.let {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                Icons.Default.Place,
                                null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { confirmingDelete = true },
                    enabled = !deleting && eventId != null,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    Icon(Icons.Default.Delete, "Delete event", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (confirmingDelete) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Delete this event?", style = MaterialTheme.typography.titleMedium)
                    Text("This removes the event from the server calendar.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { confirmingDelete = false }, enabled = !deleting) { Text("Cancel") }
                        Button(
                            enabled = !deleting,
                            onClick = {
                                val id = eventId ?: return@Button
                                deleting = true
                                onError(null)
                                Thread {
                                    runCatching { api.deleteEvent(id) }
                                        .onSuccess {
                                            runOnMain {
                                                deleting = false
                                                rows.removeAll { it.cleanString("id") == id }
                                            }
                                        }
                                        .onFailure {
                                            runOnMain {
                                                deleting = false
                                                onError(it.message)
                                            }
                                        }
                                }.start()
                            },
                        ) { Text(if (deleting) "Deleting..." else "Delete event") }
                    }
                }
            }
        }
    }
}

private val RECURRENCE_OPTIONS = listOf(
    null to "Does not repeat",
    "daily" to "Daily",
    "weekly" to "Weekly",
    "monthly" to "Monthly",
    "yearly" to "Yearly",
)

private fun recurrenceLabel(value: String): String =
    when (value) {
        "daily" -> "Repeats daily"
        "weekly" -> "Repeats weekly"
        "monthly" -> "Repeats monthly"
        "yearly" -> "Repeats yearly"
        else -> "Repeats"
    }

/** All-day events are stored at UTC midnight of their date, as the web app does. */
private fun allDayIso(date: LocalDate): String = "${date}T00:00:00.000Z"

/** The calendar date of an all-day timestamp (its UTC date), independent of the phone's timezone. */
private fun allDayDate(iso: String): LocalDate? = runCatching { LocalDate.parse(iso.take(10)) }.getOrNull()

@Composable
private fun EventEditor(api: JmailApi, event: JSONObject? = null, initialDay: LocalDate? = null, close: () -> Unit, done: (JSONObject) -> Unit) {
    val context = LocalContext.current
    val defaultStart = remember(initialDay) {
        if (initialDay == null) {
            Instant.now().plus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS)
        } else {
            initialDay.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
        }
    }
    val eventId = event?.cleanString("id")
    val initialAllDay = event?.optBoolean("allDay") ?: false
    val initialStartsAt = event?.cleanString("startsAt") ?: defaultStart.toString()
    val initialEndsAt = event?.cleanString("endsAt") ?: defaultStart.plus(1, ChronoUnit.HOURS).toString()
    val initialStartLocal = remember(eventId) { eventLocalDateTime(initialStartsAt, defaultStart) }
    val initialEndLocal = remember(eventId) { eventLocalDateTime(initialEndsAt, defaultStart.plus(1, ChronoUnit.HOURS)) }
    var title by remember(eventId) { mutableStateOf(event?.cleanString("title").orEmpty()) }
    var startDate by remember(eventId) {
        mutableStateOf(if (initialAllDay) allDayDate(initialStartsAt) ?: initialStartLocal.toLocalDate() else initialStartLocal.toLocalDate())
    }
    var startTime by remember(eventId) { mutableStateOf(initialStartLocal.toLocalTime().truncatedTo(ChronoUnit.MINUTES)) }
    var endDate by remember(eventId) {
        mutableStateOf(
            if (initialAllDay) {
                // Stored end is exclusive (the day after the last day).
                allDayDate(initialEndsAt)?.minusDays(1)?.let { if (it.isBefore(startDate)) startDate else it } ?: startDate
            } else {
                initialEndLocal.toLocalDate()
            },
        )
    }
    var endTime by remember(eventId) { mutableStateOf(initialEndLocal.toLocalTime().truncatedTo(ChronoUnit.MINUTES)) }
    var location by remember(eventId) { mutableStateOf(event?.cleanString("location").orEmpty()) }
    var description by remember(eventId) { mutableStateOf(event?.cleanString("description").orEmpty()) }
    val seriesRecurrence = event?.cleanString("recurrence")
    var recurrence by remember(eventId) { mutableStateOf(seriesRecurrence) }
    var reminderMinutes by remember(eventId) {
        mutableStateOf(if (event == null || event.isNull("reminderMinutes")) null else event.optInt("reminderMinutes"))
    }
    var status by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var allDay by remember(eventId) { mutableStateOf(initialAllDay) }
    var picker by remember { mutableStateOf<EventPickerTarget?>(null) }
    var repeatMenuOpen by remember { mutableStateOf(false) }
    var reminderMenuOpen by remember { mutableStateOf(false) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }
    val timeFmt = remember(TimeFormat.use24Hour) { DateTimeFormatter.ofPattern(timePattern(TimeFormat.use24Hour)) }

    // New events start with the user's preferred reminder (Settings in the web app).
    LaunchedEffect(eventId) {
        if (event != null) return@LaunchedEffect
        reminderMinutes = 15
        runCatching { withContext(Dispatchers.IO) { api.prefs() } }.onSuccess { prefs ->
            val notifications = prefs.optJSONObject("notifications") ?: return@onSuccess
            if (notifications.has("defaultReminderMinutes")) {
                reminderMinutes =
                    if (notifications.isNull("defaultReminderMinutes")) null else notifications.optInt("defaultReminderMinutes")
            }
        }
    }

    fun save() {
        val titleText = title.trim()
        if (titleText.isBlank()) {
            status = "Enter an event title."
            return
        }
        val zone = ZoneId.systemDefault()
        val startsAt: String
        val endsAt: String
        if (allDay) {
            if (endDate.isBefore(startDate)) {
                status = "End date must not be before the start date."
                return
            }
            startsAt = allDayIso(startDate)
            endsAt = allDayIso(endDate.plusDays(1))
        } else {
            val start = LocalDateTime.of(startDate, startTime).atZone(zone).toInstant()
            val end = LocalDateTime.of(endDate, endTime).atZone(zone).toInstant()
            if (!end.isAfter(start)) {
                status = "End time must be after the start time."
                return
            }
            startsAt = start.toString()
            endsAt = end.toString()
        }
        if (event != null && eventId == null) {
            status = "Event is missing its ID."
            return
        }
        val input = EventInput(
            title = titleText,
            description = description.trim(),
            location = location.trim(),
            startsAt = startsAt,
            endsAt = endsAt,
            allDay = allDay,
            recurrence = recurrence,
            reminderMinutes = reminderMinutes,
            keepRecurrence = seriesRecurrence != null,
        )
        saving = true
        status = "Saving..."
        Thread {
            runCatching {
                if (eventId == null) api.createEvent(input) else api.updateEvent(eventId, input)
            }
                .onSuccess {
                    ReminderScheduler.syncAsync(context)
                    runOnMain { done(it) }
                }
                .onFailure {
                    runOnMain {
                        saving = false
                        status = it.message
                    }
                }
        }.start()
    }

    fun stopRepeating() {
        val id = eventId ?: return
        saving = true
        status = "Stopping repetition..."
        Thread {
            runCatching { api.stopRecurrence(id) }
                .onSuccess {
                    ReminderScheduler.syncAsync(context)
                    runOnMain {
                        Toast.makeText(context, "Repetition stopped from this event onward.", Toast.LENGTH_SHORT).show()
                        done(it)
                    }
                }
                .onFailure {
                    runOnMain {
                        saving = false
                        status = "Could not update recurrence: ${it.message}"
                    }
                }
        }.start()
    }

    fun exportIcs() {
        val id = eventId ?: return
        Thread {
            runCatching { api.exportEvent(id) }
                .onSuccess { bytes -> runOnMain { shareAttachment(context, "event.ics", "text/calendar", bytes) } }
                .onFailure { runOnMain { status = it.message } }
        }.start()
    }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = close, enabled = !saving) { Icon(Icons.Default.Close, "Cancel") }
            Text(
                if (eventId == null) "New event" else "Edit event",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (eventId != null) {
                IconButton(onClick = { exportIcs() }, enabled = !saving) { Icon(Icons.Default.Share, "Export .ics") }
            }
            TextButton(onClick = { save() }, enabled = !saving) {
                Text(if (saving) "Saving..." else "Save")
            }
        }
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedTextField(
                title, { title = it },
                Modifier.fillMaxWidth(),
                enabled = !saving,
                singleLine = true,
                label = { Text("Title") },
                leadingIcon = { Icon(Icons.Default.Edit, null) },
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Default.Today,
                        null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("All-day", style = MaterialTheme.typography.titleSmall)
                }
                Switch(checked = allDay, onCheckedChange = { allDay = it }, enabled = !saving)
            }
            EventScheduleRow(
                label = "Starts",
                date = startDate.format(dateFmt),
                time = startTime.format(timeFmt),
                showTime = !allDay,
                enabled = !saving,
                onDate = { picker = EventPickerTarget.StartDate },
                onTime = { picker = EventPickerTarget.StartTime },
            )
            EventScheduleRow(
                label = "Ends",
                date = endDate.format(dateFmt),
                time = endTime.format(timeFmt),
                showTime = !allDay,
                enabled = !saving,
                onDate = { picker = EventPickerTarget.EndDate },
                onTime = { picker = EventPickerTarget.EndTime },
            )
            if (seriesRecurrence != null) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Repeat, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(recurrenceLabel(seriesRecurrence), modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { stopRepeating() }, enabled = !saving) {
                        Icon(Icons.Default.RepeatOn, null, modifier = Modifier.size(16.dp))
                        Text("Stop repeating from here", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            } else {
                Box {
                    EventChoiceField(
                        label = "Repeat",
                        value = RECURRENCE_OPTIONS.firstOrNull { it.first == recurrence }?.second ?: "Does not repeat",
                        icon = Icons.Default.Repeat,
                        enabled = !saving,
                        onClick = { repeatMenuOpen = true },
                    )
                    DropdownMenu(expanded = repeatMenuOpen, onDismissRequest = { repeatMenuOpen = false }) {
                        RECURRENCE_OPTIONS.forEach { (value, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                recurrence = value
                                repeatMenuOpen = false
                            })
                        }
                    }
                }
            }
            Box {
                EventChoiceField(
                    label = "Reminder",
                    value = reminderMinutes?.let { reminderLabel(it) } ?: "No reminder",
                    icon = Icons.Default.Notifications,
                    enabled = !saving,
                    onClick = { reminderMenuOpen = true },
                )
                DropdownMenu(expanded = reminderMenuOpen, onDismissRequest = { reminderMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("No reminder") }, onClick = {
                        reminderMinutes = null
                        reminderMenuOpen = false
                    })
                    // Keep an imported, non-standard offset selectable.
                    val options = (REMINDER_MINUTES_OPTIONS + listOfNotNull(reminderMinutes)).distinct().sorted()
                    options.forEach { minutes ->
                        DropdownMenuItem(text = { Text(reminderLabel(minutes)) }, onClick = {
                            reminderMinutes = minutes
                            reminderMenuOpen = false
                        })
                    }
                }
            }
            OutlinedTextField(
                location, { location = it },
                Modifier.fillMaxWidth(),
                enabled = !saving,
                singleLine = true,
                label = { Text("Location") },
                leadingIcon = { Icon(Icons.Default.Place, null) },
            )
            OutlinedTextField(
                description, { description = it },
                Modifier.fillMaxWidth().heightIn(min = 120.dp),
                enabled = !saving,
                minLines = 4,
                label = { Text("Description") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, null) },
            )
            status?.let {
                Text(it, color = if (saving) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }
    }

    when (picker) {
        EventPickerTarget.StartDate -> DatePickerModal(startDate, { picker = null }) {
            startDate = it
            if (endDate.isBefore(startDate)) endDate = startDate
            picker = null
        }
        EventPickerTarget.StartTime -> TimePickerModal(startTime, { picker = null }) { startTime = it; picker = null }
        EventPickerTarget.EndDate -> DatePickerModal(endDate, { picker = null }) { endDate = it; picker = null }
        EventPickerTarget.EndTime -> TimePickerModal(endTime, { picker = null }) { endTime = it; picker = null }
        null -> {}
    }
}

@Composable
private fun EventChoiceField(label: String, value: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private enum class EventPickerTarget { StartDate, StartTime, EndDate, EndTime }

@Composable
private fun EventScheduleRow(
    label: String,
    date: String,
    time: String,
    showTime: Boolean,
    enabled: Boolean,
    onDate: () -> Unit,
    onTime: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                Icons.Default.AccessTime,
                null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDate, enabled = enabled, modifier = Modifier.weight(2f)) { Text(date) }
            if (showTime) {
                OutlinedButton(onClick = onTime, enabled = enabled, modifier = Modifier.weight(1f)) { Text(time) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(initial: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis == null) onDismiss()
                else onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModal(initial: LocalTime, onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = TimeFormat.use24Hour,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        },
    )
}

@Composable
private fun JsonListScreen(api: JmailApi, emptyText: String, loader: () -> JSONArray) {
    val rows = remember { mutableStateListOf<JSONObject>() }
    LaunchedEffect(api) { runCatching { withContext(Dispatchers.IO) { loader() } }.onSuccess { rows.replace(it) } }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (rows.isEmpty()) item { Text(emptyText) }
        items(rows) { row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(row.optString("displayName", row.optString("title", "Untitled")), style = MaterialTheme.typography.titleMedium)
                    Text(row.optString("email", row.optString("startsAt", "")))
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(api: JmailApi, registerPush: () -> Unit, onThemeChanged: (Boolean) -> Unit, logout: () -> Unit) {
    var darkTheme by remember { mutableStateOf(api.darkTheme) }
    var notificationsEnabled by remember { mutableStateOf(api.notificationsEnabled) }
    var profile by remember { mutableStateOf<JSONObject?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var notificationBusy by remember { mutableStateOf(false) }
    var savingTimeFormat by remember { mutableStateOf(false) }
    var savingGrouping by remember { mutableStateOf(false) }
    var pushStatus by remember { mutableStateOf<JSONObject?>(null) }
    var pushStatusError by remember { mutableStateOf<String?>(null) }
    var statusNonce by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val osNotificationsEnabled = remember(statusNonce) {
        androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    LaunchedEffect(Unit) {
        runCatching { withContext(Dispatchers.IO) { api.me().optJSONObject("user") } }
            .onSuccess { profile = it }
            .onFailure { status = it.message }
    }
    LaunchedEffect(statusNonce) {
        pushStatusError = null
        runCatching { withContext(Dispatchers.IO) { api.pushStatus() } }
            .onSuccess { pushStatus = it }
            .onFailure {
                pushStatus = null
                pushStatusError = if (it.message?.startsWith("HTTP 404") == true) {
                    "This server is too old to report push status. Update jmail-api."
                } else {
                    it.message
                }
            }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val user = profile
                val name = user?.cleanString("name") ?: user?.cleanString("email") ?: "jmail user"
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(avatarColor(name)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(avatarInitial(name), color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (user == null) {
                        Text("Loading profile...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        user.cleanString("email")?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        SettingsCard(Icons.Default.Dns, "Server") {
            Text(api.configuredServerUrl ?: "Not configured", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "This is the jmail server that provides your identity, mail, and push. " +
                    "Changing it signs you out so you can connect to a different server and sign in through its Keycloak.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = logout) {
                Icon(Icons.Default.Dns, null, modifier = Modifier.size(18.dp))
                Text("Change server", modifier = Modifier.padding(start = 8.dp))
            }
        }
        SettingsCard(Icons.Default.Notifications, "Push notifications") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Receive new mail notifications", modifier = Modifier.weight(1f))
                Switch(
                    checked = notificationsEnabled,
                    enabled = !notificationBusy,
                    onCheckedChange = { enabled ->
                        notificationsEnabled = enabled
                        api.notificationsEnabled = enabled
                        if (enabled) {
                            registerPush()
                            status = "Notification registration requested."
                        } else {
                            notificationBusy = true
                            status = "Disabling notifications..."
                            Thread {
                                runCatching { api.unregisterDevice() }
                                    .onSuccess {
                                        runOnMain {
                                            notificationBusy = false
                                            status = "Notifications disabled for this device."
                                        }
                                    }
                                    .onFailure {
                                        runOnMain {
                                            notificationBusy = false
                                            notificationsEnabled = true
                                            api.notificationsEnabled = true
                                            status = it.message
                                        }
                                    }
                            }.start()
                        }
                    },
                )
            }
            Text(
                "Re-register this device if notifications stop arriving or after server changes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(enabled = !notificationBusy, onClick = {
                api.notificationsEnabled = true
                notificationsEnabled = true
                registerPush()
                status = "Notification registration requested."
                // Give the registration a moment to reach the server before re-checking.
                runOnMainDelayed(1500) { statusNonce++ }
            }) {
                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                Text("Re-register device", modifier = Modifier.padding(start = 8.dp))
            }
            HorizontalDivider()
            Text("Status", style = MaterialTheme.typography.titleSmall)
            PushStatusLine(osNotificationsEnabled, "Notifications allowed on this phone", "Notifications are blocked for jmail in Android settings")
            val push = pushStatus
            if (push != null) {
                PushStatusLine(
                    push.optBoolean("pushConfigured"),
                    "Server push is configured",
                    "Server push is not configured: the FCM service-account key is missing on the server",
                )
                PushStatusLine(
                    push.optBoolean("imapConfigured"),
                    "Server can watch your inbox",
                    "Server has no IMAP_HOST, so it can't watch for new mail",
                )
                PushStatusLine(
                    push.optBoolean("deviceRegistered") && push.optBoolean("notificationsEnabled"),
                    "This device is registered for push",
                    "This device is not registered. Tap Re-register device.",
                )
                PushStatusLine(
                    push.optBoolean("watcherActive"),
                    "New-mail watcher is running",
                    "New-mail watcher is not running" +
                        (push.cleanString("lastError")?.let { ": $it" } ?: " yet (it retries every 5 minutes)"),
                )
            } else {
                Text(
                    pushStatusError ?: "Checking server status...",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pushStatusError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { statusNonce++ }) { Text("Check again") }
                OutlinedButton(enabled = !notificationBusy, onClick = {
                    notificationBusy = true
                    status = "Sending a test notification..."
                    Thread {
                        runCatching { api.testNotification() }
                            .onSuccess {
                                runOnMain {
                                    notificationBusy = false
                                    status = "Test notification sent. It should arrive within a few seconds."
                                }
                            }
                            .onFailure {
                                runOnMain {
                                    notificationBusy = false
                                    status = if (it.message?.contains("push_not_configured") == true) {
                                        "The server has no FCM key configured, so it can't send push notifications."
                                    } else {
                                        "Test notification failed: ${it.message}"
                                    }
                                }
                            }
                    }.start()
                }) { Text("Send test notification") }
            }
        }
        SettingsCard(Icons.Default.Email, "Mail") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Group messages into conversations")
                    Text(
                        "Replies are listed together with the message they answer. Also applies in the web app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = MailSettings.groupConversations,
                    enabled = !savingGrouping,
                    onCheckedChange = { enabled ->
                        savingGrouping = true
                        MailSettings.groupConversations = enabled
                        Thread {
                            val result = runCatching { api.saveGroupConversations(enabled) }
                            runOnMain {
                                savingGrouping = false
                                result.onFailure {
                                    MailSettings.groupConversations = !enabled
                                    status = "Couldn't save the conversation setting: ${it.message}"
                                }
                            }
                        }.start()
                    },
                )
            }
        }
        SettingsCard(Icons.Default.DarkMode, "Appearance") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Dark theme")
                    Text(
                        "Dark blue surfaces and light blue accents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = darkTheme,
                    onCheckedChange = {
                        darkTheme = it
                        api.darkTheme = it
                        onThemeChanged(it)
                    },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("24-hour time")
                    Text(
                        "Off shows times like 3:05 PM. Also applies in the web app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = TimeFormat.use24Hour,
                    enabled = !savingTimeFormat,
                    onCheckedChange = { enabled ->
                        savingTimeFormat = true
                        TimeFormat.use24Hour = enabled
                        Thread {
                            val result = runCatching { api.saveUse24HourTime(enabled) }
                            runOnMain {
                                savingTimeFormat = false
                                result.onFailure {
                                    TimeFormat.use24Hour = !enabled
                                    status = "Couldn't save the time format: ${it.message}"
                                }
                            }
                        }.start()
                    },
                )
            }
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        OutlinedButton(onClick = logout, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(18.dp))
            Text("Sign out", modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun PushStatusLine(ok: Boolean, okText: String, problemText: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(
            if (ok) Icons.Default.Check else Icons.Default.Error,
            null,
            modifier = Modifier.size(18.dp),
            tint = if (ok) Color(0xFF2E7D32) else Color(0xFFD32F2F),
        )
        Text(if (ok) okText else problemText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SettingsCard(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

private fun MutableList<JSONObject>.replace(array: JSONArray) {
    clear()
    addAll(array.objects())
}

private fun JSONArray.objects(): List<JSONObject> =
    List(length()) { index -> optJSONObject(index) }.filterNotNull()

private fun JSONObject.messagePageItems(): JSONArray = optJSONArray("messages") ?: JSONArray()

private fun JSONObject.messageUid(): Int? = optInt("uid").takeIf { it > 0 }

/** The messages a list row stands for: its conversation's in the folder, oldest first, or just itself. */
private fun JSONObject.rowUids(): List<Int> {
    val uids = optJSONObject("thread")?.optJSONArray("uids") ?: return listOfNotNull(messageUid())
    return List(uids.length()) { uids.optInt(it) }.filter { it > 0 }
}

/** How many messages a list row stands for, including related ones in other folders. */
private fun JSONObject.threadCount(): Int = optJSONObject("thread")?.optInt("count", 1) ?: 1

/** A copy of this list row standing for [thread]. */
private fun JSONObject.withThread(thread: ThreadRow): JSONObject =
    JSONObject(toString()).apply {
        put("uid", thread.uids.last())
        optJSONObject("thread")?.put("uids", JSONArray(thread.uids))?.put("count", thread.count)
    }

/** Everyone who wrote in the conversation a list row stands for. */
private fun JSONObject.participantDisplay(): String =
    participantNames(
        optJSONObject("thread")?.optJSONArray("participants")?.objects().orEmpty()
            .map { Participant(it.cleanString("name"), it.optString("address")) },
        MailSettings.selfEmail,
    )

private fun JSONObject.senderDisplay(): String {
    val from = optJSONArray("from")?.optJSONObject(0)
    val name = from?.optString("name").orEmpty().trim()
    if (name.isNotBlank() && !name.equals("null", ignoreCase = true)) return name
    val address = from?.optString("address").orEmpty().trim()
    return address.ifBlank { "(Unknown sender)" }
}

private fun avatarInitial(label: String): String =
    label.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"

private val AvatarColors = listOf(
    Color(0xFF1E88E5), Color(0xFF8E24AA), Color(0xFF00897B),
    Color(0xFFF4511E), Color(0xFF3949AB), Color(0xFF6D4C41),
    Color(0xFF00ACC1), Color(0xFF7CB342), Color(0xFFD81B60),
)

private fun avatarColor(label: String): Color =
    AvatarColors[label.lowercase().hashCode().absoluteValue % AvatarColors.size]

@Composable
private fun SenderAvatar(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else avatarColor(label))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Default.Check, "Selected", tint = MaterialTheme.colorScheme.onPrimary)
        } else {
            Text(
                avatarInitial(label),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

private fun folderDisplayName(path: String): String {
    val leaf = path.substringAfterLast('/').substringAfterLast('.')
    return when (leaf.uppercase()) {
        "INBOX" -> "Inbox"
        else -> leaf.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}

private fun JSONObject.cleanString(key: String): String? {
    if (isNull(key)) return null
    return optString(key).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
}

private fun JSONObject.accountLabel(): String = cleanString("displayName") ?: cleanString("email") ?: "Mail account"

private fun JSONObject.contactTitle(): String = cleanString("displayName") ?: cleanString("email") ?: "Untitled contact"

private fun hostWithPort(host: String, port: Int): String = if (port > 0) "$host:$port" else host

private fun invalidRecipients(value: String): List<String> =
    value
        .split(',', ';')
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .filterNot { recipient ->
            val email = recipient.substringAfterLast('<').substringBefore('>').trim()
            email.contains("@") && email.substringAfter("@").contains(".")
        }

private fun addressLine(label: String, addresses: JSONArray?): String {
    if (addresses == null || addresses.length() == 0) return "$label: "
    val values =
        List(addresses.length()) { index ->
            val address = addresses.optJSONObject(index)
            val name = address?.cleanString("name").orEmpty()
            val email = address?.optString("address").orEmpty()
            if (name.isBlank()) email else "$name <$email>"
        }
    return "$label: ${values.joinToString(", ")}"
}

private fun formatBytes(bytes: Long): String =
    when {
        bytes >= 1024L * 1024L -> "${bytes / (1024L * 1024L)} MB"
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }

private fun shareAttachment(context: Context, filename: String, contentType: String, bytes: ByteArray) {
    val safeName = filename.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "attachment" }
    val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
    val file = File(dir, safeName).apply { writeBytes(bytes) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND)
        .setType(contentType.ifBlank { "application/octet-stream" })
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    intent.clipData = ClipData.newUri(context.contentResolver, safeName, uri)
    context.startActivity(Intent.createChooser(intent, "Open attachment").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

private fun stripHtml(value: String): String =
    value
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

private fun calendarShift(anchor: LocalDate, mode: CalendarMode, amount: Long): LocalDate =
    when (mode) {
        CalendarMode.Agenda -> anchor.plusDays(amount)
        CalendarMode.Week -> anchor.plusWeeks(amount)
        CalendarMode.Month -> anchor.plusMonths(amount)
    }

private fun calendarTitle(anchor: LocalDate, mode: CalendarMode): String =
    when (mode) {
        CalendarMode.Agenda -> "Upcoming"
        CalendarMode.Week -> {
            val days = weekDays(anchor)
            "Week · ${days.first().format(DateTimeFormatter.ofPattern("MMM d"))} - ${days.last().format(DateTimeFormatter.ofPattern("MMM d"))}"
        }
        CalendarMode.Month -> YearMonth.from(anchor).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    }

private fun weekDays(anchor: LocalDate): List<LocalDate> {
    val start = anchor.minusDays(((anchor.dayOfWeek.value + 6) % 7).toLong())
    return List(7) { start.plusDays(it.toLong()) }
}

private fun monthWeeks(anchor: LocalDate): List<List<LocalDate>> {
    val first = YearMonth.from(anchor).atDay(1)
    val start = first.minusDays(((first.dayOfWeek.value + 6) % 7).toLong())
    return List(6) { week -> List(7) { day -> start.plusDays((week * 7 + day).toLong()) } }
}

/** Events on a day, including multi-day ones that span it (same rule as the web app's eventOccursOn). */
private fun eventsForDay(events: List<JSONObject>, day: LocalDate): List<JSONObject> =
    events.filter { eventOccursOn(it, day) }

private fun eventOccursOn(event: JSONObject, day: LocalDate): Boolean {
    if (event.optBoolean("allDay")) {
        val start = allDayDate(event.optString("startsAt")) ?: return false
        val end = allDayDate(event.optString("endsAt")) ?: start.plusDays(1)
        return !day.isBefore(start) && day.isBefore(maxOf(end, start.plusDays(1)))
    }
    return runCatching {
        val zone = ZoneId.systemDefault()
        val dayStart = day.atStartOfDay(zone).toInstant()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant()
        val start = Instant.parse(event.optString("startsAt"))
        val end = Instant.parse(event.optString("endsAt"))
        start.isBefore(dayEnd) && (end.isAfter(dayStart) || (start == end && !start.isBefore(dayStart)))
    }.getOrDefault(false)
}

private fun eventDate(event: JSONObject): LocalDate? {
    if (event.optBoolean("allDay")) return allDayDate(event.optString("startsAt"))
    return runCatching {
        Instant.parse(event.optString("startsAt"))
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
    }.getOrNull()
}

private fun eventLocalDateTime(value: String, fallback: Instant): LocalDateTime =
    runCatching {
        Instant.parse(value).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }.getOrDefault(fallback.atZone(ZoneId.systemDefault()).toLocalDateTime())

private fun formatEventTime(event: JSONObject): String {
    val start = event.optString("startsAt")
    val end = event.optString("endsAt")
    return runCatching {
        val zone = ZoneId.systemDefault()
        if (event.optBoolean("allDay")) {
            val dateFmt = DateTimeFormatter.ofPattern("EEE, MMM d")
            val first = allDayDate(start)!!
            val lastDay = (allDayDate(end) ?: first.plusDays(1)).minusDays(1)
            if (lastDay <= first) {
                "All day · ${first.format(dateFmt)}"
            } else {
                "All day · ${first.format(dateFmt)} - ${lastDay.format(dateFmt)}"
            }
        } else {
            val startZdt = Instant.parse(start).atZone(zone)
            val formatter = DateTimeFormatter.ofPattern("EEE, MMM d · ${timePattern(TimeFormat.use24Hour)}")
            val startText = startZdt.format(formatter)
            val endText = Instant.parse(end).atZone(zone).format(DateTimeFormatter.ofPattern(timePattern(TimeFormat.use24Hour)))
            "$startText - $endText"
        }
    }.getOrDefault("Invalid event time")
}

private fun replyDraft(message: JSONObject, folder: String, uid: Int): ComposeDraft {
    val from = message.optJSONArray("from")?.optJSONObject(0)?.optString("address").orEmpty()
    val subject = prefixedSubject(message.optString("subject"), "Re:")
    val quoted = message.optString("text").ifBlank { stripHtml(message.optString("html")) }
    val to = message.optJSONArray("to")?.objects().orEmpty().map { it.optString("address") }
    return ComposeDraft(
        to = replyRecipients(from, to, MailSettings.selfEmail),
        subject = subject,
        body = "\n\nOn ${message.optString("date")}, ${from.ifBlank { "the sender" }} wrote:\n> " +
            quoted.lines().joinToString("\n> "),
        inReplyToUid = uid,
        inReplyToFolder = folder,
    )
}

private fun forwardDraft(message: JSONObject): ComposeDraft {
    val subject = prefixedSubject(message.optString("subject"), "Fwd:")
    val body = message.optString("text").ifBlank { stripHtml(message.optString("html")) }
    return ComposeDraft(
        subject = subject,
        body = "\n\n---------- Forwarded message ----------\n" +
            "From: ${addressLine("", message.optJSONArray("from")).removePrefix(": ").trim()}\n" +
            "Date: ${message.optString("date")}\n" +
            "Subject: ${message.optString("subject")}\n\n$body",
    )
}

private fun prefixedSubject(subject: String, prefix: String): String {
    val value = subject.trim().ifBlank { "(No subject)" }
    return if (value.startsWith(prefix, true)) value else "$prefix $value"
}

/** A message to open, from a tapped new-mail notification. */
data class OpenMessageRequest(val folder: String, val uid: Int)

private fun isJunkFolder(path: String, folders: List<JSONObject>): Boolean {
    val match = folders.firstOrNull { it.optString("path") == path }
    if (match?.optString("role") == "junk") return true
    val leaf = path.substringAfterLast('/').substringAfterLast('.').lowercase()
    return leaf == "junk" || leaf == "spam"
}

private fun isDraftsFolder(path: String, folders: List<JSONObject>): Boolean =
    folders.any { it.optString("path") == path && it.optString("role") == "drafts" }
