package com.jmail.android.pgp

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jmail.android.data.ApiError
import com.jmail.android.data.JmailApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class PgpMode(val value: String, val label: String, val security: Security) {
    None("none", "Do nothing unless I ask", Security()),
    Sign("sign", "Sign", Security(sign = true)),
    Encrypt("encrypt", "Encrypt", Security(encrypt = true)),
    SignEncrypt("signEncrypt", "Sign and encrypt", Security(sign = true, encrypt = true)),
}

/** Minutes an unlocked key stays usable. */
val REMEMBER_OPTIONS = listOf(
    0 to "Ask every time",
    5 to "5 minutes",
    15 to "15 minutes",
    60 to "1 hour",
    -1 to "Until I close the app",
)

/** The user's OpenPGP preferences, shared with the web app. */
data class PgpPrefs(
    val defaultMode: PgpMode = PgpMode.None,
    /** Fingerprint of the own key to use; null means the first usable one. */
    val primaryKey: String? = null,
    val rememberMinutes: Int = 15,
    val keyservers: List<Keyserver> = DEFAULT_KEYSERVERS,
) {
    val enabledServers: List<String> get() = keyservers.filter { it.enabled }.map { it.url }

    companion object {
        fun parse(json: JSONObject?): PgpPrefs {
            if (json == null) return PgpPrefs()
            val servers = json.optJSONArray("keyservers")?.let { array ->
                List(array.length()) { array.getJSONObject(it) }.map { Keyserver(it.getString("url"), it.getBoolean("enabled")) }
            }
            return PgpPrefs(
                defaultMode = PgpMode.entries.firstOrNull { it.value == json.optString("defaultMode") } ?: PgpMode.None,
                primaryKey = if (json.isNull("primaryKey")) null else json.getString("primaryKey"),
                rememberMinutes = json.optInt("rememberMinutes", 15),
                keyservers = servers ?: DEFAULT_KEYSERVERS,
            )
        }

        fun serversJson(servers: List<Keyserver>): JSONArray =
            JSONArray().apply { servers.forEach { put(JSONObject().put("url", it.url).put("enabled", it.enabled)) } }
    }
}

class UnlockRequest(val info: KeyInfo, val reason: String) {
    internal val answer = CompletableDeferred<UnlockedKey?>()

    fun finish(key: UnlockedKey?) {
        answer.complete(key)
    }
}

/**
 * The signed-in user's keyring and preferences, and the keys that are unlocked
 * right now. Unlocked keys exist only in this process's memory: never stored,
 * never sent, and gone when the app closes or the time is up.
 */
object Pgp {
    enum class Status { Loading, Ready, Failed, Unsupported }

    var status by mutableStateOf(Status.Loading)
        private set
    var keyring by mutableStateOf<List<KeyInfo>>(emptyList())
        private set
    var prefs by mutableStateOf(PgpPrefs())
        private set

    /** The password prompt to show, if any; see PgpUnlockHost. */
    var unlockRequest by mutableStateOf<UnlockRequest?>(null)
        private set

    /** The server is one that can store keys. */
    val supported: Boolean get() = status != Status.Unsupported
    val hasOwnKey: Boolean get() = keyring.any { it.own }
    val ownKey: KeyInfo? get() = primaryKey(keyring, prefs.primaryKey)

    private class Unlocked(val key: UnlockedKey, val until: Long?)

    private val unlocked = mutableStateMapOf<String, Unlocked>()
    private val handler = Handler(Looper.getMainLooper())
    private val prompting = Mutex()

    /** Changes when someone signs out, so that what was loading for them is dropped. */
    private var session = 0

    /** Loads the keyring and preferences. A failed reload keeps what is there. */
    suspend fun load(api: JmailApi) {
        val current = session
        if (status == Status.Failed) status = Status.Loading
        try {
            val (keys, loadedPrefs) = withContext(Dispatchers.IO) {
                describeKeys(records(api.pgpKeys())) to PgpPrefs.parse(api.prefs().optJSONObject("pgp"))
            }
            if (current != session) return
            keyring = keys
            prefs = loadedPrefs
            status = Status.Ready
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            if (current != session) return
            if (error is ApiError && error.status == 404) status = Status.Unsupported
            else if (status != Status.Ready) status = Status.Failed
        }
    }

    /** Signed out: forgets everything of this user. */
    fun reset() {
        session++
        status = Status.Loading
        keyring = emptyList()
        prefs = PgpPrefs()
        unlockRequest?.finish(null)
        forgetAll()
    }

    // ---- Keyring -------------------------------------------------------------

    private fun records(keys: JSONArray): List<PgpKeyRecord> =
        List(keys.length()) { keys.getJSONObject(it) }.map { key ->
            PgpKeyRecord(
                fingerprint = key.getString("fingerprint"),
                publicKey = key.getString("publicKey"),
                privateKey = if (key.isNull("privateKey")) null else key.getString("privateKey"),
                verified = key.optBoolean("verified"),
                source = key.optString("source"),
            )
        }

    /** Adds a key or updates parts of one. What is null stays as it is. */
    suspend fun save(
        api: JmailApi,
        fingerprint: String,
        publicKey: String,
        privateKey: String? = null,
        verified: Boolean? = null,
        source: String? = null,
    ) {
        val current = session
        val body = JSONObject().put("publicKey", publicKey)
        privateKey?.let { body.put("privateKey", it) }
        verified?.let { body.put("verified", it) }
        source?.let { body.put("source", it) }
        val info = withContext(Dispatchers.IO) {
            describeKey(records(JSONArray().put(api.savePgpKey(fingerprint, body))).single())
        }
        if (current != session) return
        keyring =
            if (keyring.any { it.fingerprint == fingerprint }) keyring.map { if (it.fingerprint == fingerprint) info else it }
            else keyring + info
    }

    suspend fun delete(api: JmailApi, fingerprint: String) {
        val current = session
        withContext(Dispatchers.IO) { api.deletePgpKey(fingerprint) }
        if (current != session) return
        forget(fingerprint)
        keyring = keyring.filterNot { it.fingerprint == fingerprint }
    }

    /** Shows [next] at once, and goes back if it can't be saved. */
    suspend fun savePrefs(api: JmailApi, patch: JSONObject, next: PgpPrefs) {
        val current = session
        val previous = prefs
        prefs = next
        try {
            withContext(Dispatchers.IO) { api.savePgpPrefs(patch) }
        } catch (error: Exception) {
            if (current == session) prefs = previous
            throw error
        }
    }

    suspend fun searchKeyservers(search: String): List<ServerAnswer> = coroutineScope {
        prefs.enabledServers.map { async(Dispatchers.IO) { askKeyserver(it, search.trim()) } }.awaitAll()
    }

    // ---- Unlocked keys ---------------------------------------------------------

    fun unlocked(fingerprint: String): UnlockedKey? {
        val entry = unlocked[fingerprint] ?: return null
        // The timer below can be late when the phone sleeps.
        return entry.key.takeIf { entry.until == null || SystemClock.elapsedRealtime() < entry.until }
    }

    fun forget(fingerprint: String) {
        handler.removeCallbacksAndMessages(fingerprint.intern())
        unlocked.remove(fingerprint)
    }

    private fun forgetAll() = unlocked.keys.toList().forEach(::forget)

    private fun remember(fingerprint: String, key: UnlockedKey) {
        forget(fingerprint)
        val minutes = prefs.rememberMinutes
        if (minutes == 0) return
        val until = if (minutes > 0) SystemClock.elapsedRealtime() + minutes * 60_000L else null
        unlocked[fingerprint] = Unlocked(key, until)
        // Tokens are compared by identity, hence intern().
        if (minutes > 0) handler.postAtTime({ unlocked.remove(fingerprint) }, fingerprint.intern(), SystemClock.uptimeMillis() + minutes * 60_000L)
    }

    /** The private key, asking for its password unless it is still unlocked. Null if the user cancels. */
    suspend fun unlock(info: KeyInfo, reason: String): UnlockedKey? = withContext(Dispatchers.Main) {
        prompting.withLock {
            unlocked(info.fingerprint)?.let { return@withLock it }
            val current = session
            val request = UnlockRequest(info, reason)
            unlockRequest = request
            val key = try {
                request.answer.await()
            } finally {
                unlockRequest = null
            }
            if (current != session) return@withLock null
            key?.also { remember(info.fingerprint, it) }
        }
    }
}
