package com.jmail.android.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder

data class OutgoingAttachment(
    val filename: String,
    val contentType: String,
    val size: Long,
    val contentBase64: String,
)

/** The fields of a calendar event the app creates or edits, as the server's event input schema. */
data class EventInput(
    val title: String,
    val description: String,
    val location: String,
    val startsAt: String,
    val endsAt: String,
    val allDay: Boolean,
    val recurrence: String?,
    val reminderMinutes: Int?,
    /** Leave the series' recurrence untouched (editing an occurrence of a repeating event). */
    val keepRecurrence: Boolean = false,
) {
    fun toJson(): JSONObject =
        JSONObject()
            .put("title", title)
            .put("description", description.ifBlank { JSONObject.NULL })
            .put("location", location.ifBlank { JSONObject.NULL })
            .put("startsAt", startsAt)
            .put("endsAt", endsAt)
            .put("allDay", allDay)
            .put("recurrence", recurrence ?: JSONObject.NULL)
            .put("reminderMinutes", reminderMinutes ?: JSONObject.NULL)
}

/** An error the server answered with. */
class ApiError(val status: Int, message: String) : IllegalStateException(message)

/** Matches shown per search category before "Load more". */
const val SEARCH_PAGE_SIZE = 20

class JmailApi(private val session: SessionStore) {
    var onSessionExpired: ((String) -> Unit)? = null

    var darkTheme: Boolean
        get() = session.darkTheme
        set(value) {
            session.darkTheme = value
        }

    /** The clock preference as last fetched or saved. */
    val use24HourTime: Boolean
        get() = session.use24HourTime

    /** The conversation grouping preference as last fetched or saved. */
    val groupConversations: Boolean
        get() = session.groupConversations

    /** The first day of the week as last fetched; 0 is Sunday. */
    val weekStart: Int
        get() = session.weekStart

    var calendarView: String?
        get() = session.calendarView
        set(value) {
            session.calendarView = value
        }

    var notificationsEnabled: Boolean
        get() = session.notificationsEnabled
        set(value) {
            session.notificationsEnabled = value
        }

    val configuredServerUrl: String?
        get() = session.serverUrl

    private val serverUrl: String
        get() = session.serverUrl ?: error("Server URL is not configured.")

    private val accessToken: String
        get() {
            if (session.isAccessTokenExpired) {
                expireSession()
            }
            return session.accessToken ?: error("You are not signed in.")
        }

    fun loginUrl(): URI = URI.create(
        "$serverUrl/api/v1/mobile/login?redirect_uri=" +
            URLEncoder.encode("jmail://auth", "UTF-8"),
    )

    fun compatibility(serverUrl: String): JSONObject =
        request("$serverUrl/api/v1/compatibility", authenticated = false)

    fun exchange(code: String): JSONObject = request(
        "$serverUrl/api/v1/mobile/exchange",
        "POST",
        JSONObject().put("code", code),
        authenticated = false,
    )

    fun renewMobileToken(): JSONObject =
        request("/api/v1/mobile/token", "POST").also {
            val token = it.optString("accessToken")
            if (token.isBlank()) expireSession()
            session.saveAccessToken(token, it.optString("expiresAt").takeIf { value -> value.isNotBlank() })
        }

    fun me(): JSONObject = request("/api/v1/me")
    fun accounts(): JSONArray = arrayField(request("/api/v1/accounts"), "accounts")
    fun folders(): JSONArray = requestArray("/api/mail/folders")
    fun inbox(): JSONArray =
        messages("INBOX")
    fun messages(folder: String): JSONArray =
        arrayField(messagePage(folder, 1, 50), "messages")
    /**
     * [fresh] asks the server to skip its cached listing (an explicit refresh), so new mail shows at once.
     * [threads] lists one row per conversation; servers without grouping ignore it.
     */
    fun messagePage(
        folder: String,
        page: Int,
        pageSize: Int = 50,
        fresh: Boolean = false,
        threads: Boolean = false,
    ): JSONObject =
        request(
            "/api/mail/messages?folder=${encode(folder)}&page=$page&pageSize=$pageSize" +
                (if (fresh) "&refresh=1" else "") +
                if (threads) "&threads=1" else "",
        )

    /** Every message of the conversation [uid] belongs to, oldest first, each with its own `folder`. */
    fun conversation(folder: String, uid: Int): JSONArray =
        arrayField(request("/api/mail/conversation?folder=${encode(folder)}&uid=$uid"), "messages")

    /**
     * The newest Subject, To and From matches (each message once) plus matching
     * contacts. Quick. `next` holds each field's cursor for [searchPage].
     */
    fun searchHeaders(folder: String, query: String): JSONObject =
        request(
            "/api/mail/search/grouped?folder=${encode(folder)}&q=${encode(query)}" +
                "&fields=subject,to,from&limit=$SEARCH_PAGE_SIZE",
        )

    /**
     * More matches for one field, continuing from [cursor]. For the message
     * body the server scans for a few seconds per call and may return fewer
     * matches than [limit], or none, with a cursor to carry on from.
     */
    fun searchPage(folder: String, query: String, field: String, limit: Int, cursor: String?): JSONObject =
        request(
            "/api/mail/search/grouped?folder=${encode(folder)}&q=${encode(query)}" +
                "&fields=$field&contacts=0&limit=$limit" +
                if (cursor == null) "" else "&cursor=${encode(cursor)}",
            readTimeoutMs = if (field == "body") 120_000 else 30_000,
        )

    fun searchMessages(folder: String, query: String): JSONArray =
        arrayField(request("/api/mail/search?folder=${encode(folder)}&q=${encode(query)}"), "messages")
    fun message(folder: String, uid: Int): JSONObject =
        request("/api/mail/message/${encode(folder)}/$uid")
    fun downloadAttachment(folder: String, uid: Int, partId: String): ByteArray {
        val attachmentPartId = requireNotBlank(partId, "Attachment is missing its part ID.")
        return requestBytes("/api/mail/message/${encode(folder)}/$uid/attachment/${encode(attachmentPartId)}")
    }
    /** The message exactly as it was received. */
    fun messageSource(folder: String, uid: Int): ByteArray =
        requestBytes("/api/mail/message/${encode(folder)}/$uid/source.eml")

    fun pgpKeys(): JSONArray = arrayField(request("/api/pgp/keys"), "keys")
    /** Adds a key or updates parts of one; whatever [body] leaves out is kept. */
    fun savePgpKey(fingerprint: String, body: JSONObject): JSONObject =
        request("/api/pgp/keys/${encode(fingerprint)}", "PUT", body)
    fun deletePgpKey(fingerprint: String): JSONObject = request("/api/pgp/keys/${encode(fingerprint)}", "DELETE")
    /** Changes some of the preferences and returns all of them. */
    fun savePgpPrefs(patch: JSONObject): JSONObject = request("/api/prefs", "PATCH", JSONObject().put("pgp", patch))

    fun action(folder: String, uid: Int, action: String, targetFolder: String? = null): JSONObject =
        action(folder, listOf(uid), action, targetFolder)
    fun action(folder: String, uids: List<Int>, action: String, targetFolder: String? = null): JSONObject {
        val validUids = uids.filter { it > 0 }
        if (validUids.isEmpty()) error("Select at least one message.")
        return request(
            "/api/mail/actions",
            "POST",
            JSONObject()
                .put("folder", folder)
                .put("uids", JSONArray().apply { validUids.forEach { put(it) } })
                .put("action", action)
                .apply {
                    if (!targetFolder.isNullOrBlank()) put("targetFolder", targetFolder)
                },
        )
    }

    fun send(
        to: String,
        cc: String,
        bcc: String,
        subject: String,
        text: String,
        inReplyToUid: Int? = null,
        inReplyToFolder: String? = null,
        attachments: List<OutgoingAttachment> = emptyList(),
        /** The body signed or encrypted; [text] and [attachments] must then be empty. */
        pgp: JSONObject? = null,
    ): JSONObject =
        request(
            "/api/mail/send",
            "POST",
            JSONObject()
                .put("to", recipients(to))
                .put("cc", recipients(cc))
                .put("bcc", recipients(bcc))
                .put("subject", subject)
                .put("text", text)
                .put("html", JSONObject.NULL)
                .apply { if (pgp != null) put("pgp", pgp) }
                .put("inReplyToUid", inReplyToUid ?: JSONObject.NULL)
                .put("inReplyToFolder", inReplyToFolder ?: JSONObject.NULL)
                .put(
                    "attachments",
                    JSONArray().apply {
                        attachments.forEach {
                            put(
                                JSONObject()
                                    .put("filename", it.filename)
                                    .put("contentType", it.contentType)
                                    .put("size", it.size)
                                    .put("contentBase64", it.contentBase64),
                            )
                        }
                    },
                ),
        )

    fun contacts(query: String = ""): JSONArray =
        arrayField(request("/api/contacts?q=${encode(query)}"), "contacts")
    fun createContact(name: String, email: String, phone: String, company: String, notes: String): JSONObject =
        request(
            "/api/contacts",
            "POST",
            JSONObject()
                .put("displayName", name)
                .put("email", email)
                .put("phone", phone.ifBlank { JSONObject.NULL })
                .put("company", company.ifBlank { JSONObject.NULL })
                .put("notes", notes.ifBlank { JSONObject.NULL })
                .put("favorite", false),
        )
    fun updateContact(id: String, name: String, email: String, phone: String, company: String, notes: String): JSONObject {
        val contactId = requireNotBlank(id, "Contact is missing its ID.")
        return request(
            "/api/contacts/${encode(contactId)}",
            "PATCH",
            JSONObject()
                .put("displayName", name)
                .put("email", email)
                .put("phone", phone.ifBlank { JSONObject.NULL })
                .put("company", company.ifBlank { JSONObject.NULL })
                .put("notes", notes.ifBlank { JSONObject.NULL }),
        )
    }
    fun deleteContact(id: String): JSONObject =
        request("/api/contacts/${encode(requireNotBlank(id, "Contact is missing its ID."))}", "DELETE")

    fun events(from: String, to: String): JSONArray =
        arrayField(request("/api/calendar/events?from=${encode(from)}&to=${encode(to)}"), "events")
    fun createEvent(input: EventInput): JSONObject =
        request("/api/calendar/events", "POST", input.toJson())
    fun updateEvent(id: String, input: EventInput): JSONObject {
        val eventId = requireNotBlank(id, "Event is missing its ID.")
        // A repeating occurrence keeps its series; recurrence is only set on create.
        val body = input.toJson().apply { if (input.keepRecurrence) remove("recurrence") }
        return request("/api/calendar/events/${encode(eventId)}", "PATCH", body)
    }
    fun stopRecurrence(id: String): JSONObject =
        request("/api/calendar/events/${encode(requireNotBlank(id, "Event is missing its ID."))}/stop-recurrence", "POST")
    fun exportEvent(id: String): ByteArray =
        requestBytes("/api/calendar/events/${encode(requireNotBlank(id, "Event is missing its ID."))}/export.ics")
    fun exportCalendar(): ByteArray = requestBytes("/api/calendar/export.ics")
    fun importCalendar(content: String): JSONObject =
        request("/api/calendar/import", "POST", JSONObject().put("content", content))
    fun dueReminders(withinSeconds: Int = 86_400): JSONArray =
        arrayField(request("/api/calendar/reminders/due?within=$withinSeconds"), "reminders")
    fun dismissReminder(eventId: String): JSONObject =
        request(
            "/api/calendar/events/${encode(requireNotBlank(eventId, "Reminder is missing its event."))}/reminder",
            "POST",
            JSONObject().put("action", "dismiss"),
        )
    fun snoozeReminder(eventId: String, until: java.time.Instant): JSONObject =
        request(
            "/api/calendar/events/${encode(requireNotBlank(eventId, "Reminder is missing its event."))}/reminder",
            "POST",
            JSONObject().put("action", "snooze").put("until", until.toString()),
        )
    fun prefs(): JSONObject = request("/api/prefs")

    /** Fetches the account's preferences and caches the ones with a property here. */
    fun loadPrefs() {
        val prefs = prefs()
        // Anything but "24h" means 12-hour.
        session.use24HourTime = prefs.optJSONObject("appearance")?.optString("timeFormat") == "24h"
        session.weekStart = prefs.optJSONObject("appearance")?.optInt("weekStart", 0) ?: 0
        session.groupConversations = prefs.optJSONObject("mailbox")?.optBoolean("conversations", true) ?: true
    }

    fun saveGroupConversations(value: Boolean) {
        request(
            "/api/prefs",
            "PATCH",
            JSONObject().put("mailbox", JSONObject().put("conversations", value)),
        )
        session.groupConversations = value
    }

    fun saveUse24HourTime(value: Boolean) {
        request(
            "/api/prefs",
            "PATCH",
            JSONObject().put("appearance", JSONObject().put("timeFormat", if (value) "24h" else "12h")),
        )
        session.use24HourTime = value
    }

    fun deleteEvent(id: String): JSONObject =
        request("/api/calendar/events/${encode(requireNotBlank(id, "Event is missing its ID."))}", "DELETE")

    fun addAccount(body: JSONObject): JSONObject = request("/api/v1/accounts", "POST", body)
    fun updateAccount(id: String, body: JSONObject): JSONObject =
        request("/api/v1/accounts/${encode(requireNotBlank(id, "Account is missing its ID."))}", "PATCH", body)
    fun deleteAccount(id: String): JSONObject =
        request("/api/v1/accounts/${encode(requireNotBlank(id, "Account is missing its ID."))}", "DELETE")

    fun registerDevice(installationId: String, token: String) {
        val deviceInstallationId = requireNotBlank(installationId, "Device is missing its installation ID.")
        val fcmToken = requireNotBlank(token, "Device is missing its FCM token.")
        request(
            "/api/v1/mobile/devices",
            "PUT",
            JSONObject().put("installationId", deviceInstallationId).put("fcmToken", fcmToken)
                .put("deviceName", android.os.Build.MODEL).put("notificationsEnabled", session.notificationsEnabled),
        )
    }

    fun pushStatus(): JSONObject =
        request("/api/v1/mobile/push-status?installationId=${encode(session.installationId)}")

    fun testNotification(): JSONObject = request("/api/v1/mobile/test-notification", "POST")

    fun unregisterDevice() {
        request("/api/v1/mobile/devices/${encode(session.installationId)}", "DELETE")
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun requireNotBlank(value: String, message: String): String = value.trim().ifBlank { error(message) }

    private fun arrayField(body: JSONObject, key: String): JSONArray = body.optJSONArray(key) ?: JSONArray()

    private fun recipients(value: String): JSONArray {
        val result = JSONArray()
        value
            .split(',', ';')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { result.put(it) }
        return result
    }

    private fun request(
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        authenticated: Boolean = true,
        readTimeoutMs: Int = 30_000,
    ): JSONObject {
        val text = requestText(path, method, body, authenticated, readTimeoutMs).trim()
        if (text.isBlank()) return JSONObject()
        return runCatching { JSONObject(text) }.getOrElse { error("Server returned invalid JSON.") }
    }

    private fun requestArray(path: String): JSONArray {
        val text = requestText(path).trim()
        if (text.isBlank()) return JSONArray()
        return runCatching { JSONArray(text) }.getOrElse { error("Server returned invalid JSON.") }
    }

    private fun requestBytes(path: String): ByteArray {
        renewMobileTokenIfNeeded()
        val connection = openConnection(path)
        connection.setRequestProperty("Accept", "*/*")
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        val bytes = responseBytes(connection)
        if (connection.responseCode !in 200..299) {
            if (connection.responseCode == 401) expireSession()
            throw apiError(connection.responseCode, bytes.toString(Charsets.UTF_8))
        }
        return bytes
    }

    private fun requestText(
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        authenticated: Boolean = true,
        readTimeoutMs: Int = 30_000,
    ): String {
        if (authenticated && path != "/api/v1/mobile/token") renewMobileTokenIfNeeded()
        val connection = openConnection(path, readTimeoutMs)
        connection.requestMethod = method
        connection.setRequestProperty("Accept", "application/json")
        if (authenticated) connection.setRequestProperty("Authorization", "Bearer $accessToken")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
        } else if (method == "POST" || method == "PUT" || method == "PATCH" || method == "DELETE") {
            // Body-capable methods (incl. DELETE) must carry a recognized content
            // type or the server rejects them with 415, even when the route takes
            // no body. Send an empty JSON object to satisfy the body parser.
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write("{}".toByteArray()) }
        }
        val text = responseBytes(connection).toString(Charsets.UTF_8)
        if (connection.responseCode !in 200..299) {
            if (connection.responseCode == 401) expireSession()
            if (connection.responseCode == 404 && connection.url.toString().endsWith("/api/v1/compatibility")) {
                error("This server does not expose the jmail mobile API yet. Deploy the updated jmail-api and proxy /api/v1/* to it.")
            }
            throw apiError(connection.responseCode, text)
        }
        return text
    }

    private fun responseBytes(connection: HttpURLConnection): ByteArray {
        val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
        return stream?.use { it.readBytes() } ?: ByteArray(0)
    }

    private fun renewMobileTokenIfNeeded() {
        if (!session.isAccessTokenExpiringSoon()) return
        renewMobileToken()
    }

    private fun openConnection(path: String, readTimeoutMs: Int = 30_000): HttpURLConnection {
        val url = if (path.startsWith("http://") || path.startsWith("https://")) path else "$serverUrl$path"
        return (URI.create(url).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = readTimeoutMs
        }
    }

    private fun expireSession(): Nothing {
        val message = "Your mobile session expired. Sign in again."
        session.clearAccessToken()
        onSessionExpired?.invoke(message)
        error(message)
    }

    private fun apiError(statusCode: Int, text: String): ApiError {
        val trimmed = text.trim()
        val serverMessage = runCatching {
            JSONObject(trimmed).let { body ->
                body.optString("message")
                    .ifBlank { body.optString("error") }
                    .ifBlank { body.optString("code") }
            }
        }.getOrNull()
        return ApiError(
            statusCode,
            "HTTP $statusCode: ${serverMessage?.takeIf { it.isNotBlank() } ?: trimmed.ifBlank { "Request failed" }}",
        )
    }
}
