package com.jmail.android.data

import android.content.Context
import android.util.Base64
import com.jmail.android.BuildConfig
import java.net.URI
import java.security.KeyStore
import java.time.Instant
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("jmail_session", Context.MODE_PRIVATE)
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    var serverUrl: String?
        get() = normalizeServerUrl(prefs.getString("server_url", BuildConfig.DEFAULT_SERVER_URL))
        set(value) =
            prefs.edit().apply {
                val normalized = normalizeServerUrl(value)
                if (normalized == null) remove("server_url") else putString("server_url", normalized)
            }.apply()

    var accessToken: String?
        get() = prefs.getString("access_token", null)?.let { encrypted ->
            runCatching { decrypt(encrypted) }.getOrElse {
                clearAccessToken()
                null
            }
        }
        set(value) = prefs.edit().apply {
            if (value == null) remove("access_token") else putString("access_token", encrypt(value))
        }.apply()

    var accessTokenExpiresAt: String?
        get() = prefs.getString("access_token_expires_at", null)
        set(value) = prefs.edit().apply {
            if (value == null) remove("access_token_expires_at") else putString("access_token_expires_at", value)
        }.apply()

    val isSignedIn: Boolean
        get() = accessToken != null && !isAccessTokenExpired

    val isAccessTokenExpired: Boolean
        get() {
            val expiresAt = accessTokenExpiresAt ?: return false
            return runCatching { Instant.parse(expiresAt).isBefore(Instant.now()) }.getOrDefault(true)
        }

    fun isAccessTokenExpiringSoon(windowSeconds: Long = 7 * 24 * 60 * 60): Boolean {
        val expiresAt = accessTokenExpiresAt ?: return false
        val threshold = Instant.now().plusSeconds(windowSeconds)
        return runCatching { Instant.parse(expiresAt).isBefore(threshold) }.getOrDefault(true)
    }

    fun saveAccessToken(token: String, expiresAt: String?) {
        accessToken = token
        accessTokenExpiresAt = expiresAt
    }

    fun clearAccessToken() {
        accessToken = null
        accessTokenExpiresAt = null
    }

    var darkTheme: Boolean
        get() = prefs.getBoolean("dark_theme", false)
        set(value) = prefs.edit().putBoolean("dark_theme", value).apply()

    /** Last known clock preference; the server's copy (shared with the web app) wins. */
    var use24HourTime: Boolean
        get() = prefs.getBoolean("use_24_hour_time", false)
        set(value) = prefs.edit().putBoolean("use_24_hour_time", value).apply()

    /** Last known conversation grouping preference; the server's copy wins here too. */
    var groupConversations: Boolean
        get() = prefs.getBoolean("group_conversations", true)
        set(value) = prefs.edit().putBoolean("group_conversations", value).apply()

    /** Last known first day of the week (0 is Sunday); the server's copy wins here too. */
    var weekStart: Int
        get() = prefs.getInt("week_start", 0)
        set(value) = prefs.edit().putInt("week_start", value).apply()

    /** The calendar view last used on this phone. */
    var calendarView: String?
        get() = prefs.getString("calendar_view", null)
        set(value) = prefs.edit().putString("calendar_view", value).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean("notifications_enabled", true)
        set(value) = prefs.edit().putBoolean("notifications_enabled", value).apply()

    val installationId: String
        get() =
            prefs.getString("installation_id", null)
                ?: UUID.randomUUID().toString().also {
                    prefs.edit().putString("installation_id", it).apply()
                }

    fun clear() {
        clearAccessToken()
    }

    private fun key(): SecretKey {
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(android.security.keystore.KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT,
            ).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
        }.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)))
    }

    companion object {
        private const val KEY_ALIAS = "jmail_mobile_session"

        fun normalizeServerUrl(value: String?): String? {
            val trimmed = value?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return null
            val withScheme =
                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
                else "https://$trimmed"
            val uri = runCatching { URI.create(withScheme) }.getOrNull() ?: return null
            val port = if (uri.port == -1) "" else ":${uri.port}"
            val scheme = uri.scheme?.takeIf { it == "http" || it == "https" } ?: return null
            val host = uri.host ?: return null
            return "$scheme://$host$port"
        }
    }
}
