package com.airfiber.phone

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Fields match the SIP account screen on the AirFiber router. */
data class SipCredentials(
    val accountName: String = "JioFiber",
    val server: String,
    val proxy: String,
    val username: String,
    val login: String,
    val password: String,
    val domain: String,
    val displayName: String = "",
    val transport: String = "TLS",     // UDP, TCP, or TLS
    val srtp: Boolean = false,
    val registerRefreshSec: Int = 3600,
    val keepAliveSec: Int = 15
)

/**
 * Stores SIP details on the device, encrypted when possible.
 *
 * EncryptedSharedPreferences depends on the Android Keystore, which on some
 * devices or after certain OS updates throws instead of initializing. That
 * used to crash the app the moment it started. If encryption fails, this
 * falls back to the app's own private storage (still only readable by this
 * app on a non-rooted device, just not encrypted at rest) rather than
 * bringing the whole app down.
 */
class SipCredentialStore(context: Context) {

    private val prefs: SharedPreferences = try {
        EncryptedSharedPreferences.create(
            context,
            "sip_secure",
            MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (t: Throwable) {
        android.util.Log.e("SipCredentialStore", "Encrypted storage unavailable, using plain storage", t)
        context.getSharedPreferences("sip_fallback", Context.MODE_PRIVATE)
    }

    fun save(c: SipCredentials) {
        prefs.edit()
            .putString("accountName", c.accountName)
            .putString("server", c.server)
            .putString("proxy", c.proxy)
            .putString("username", c.username)
            .putString("login", c.login)
            .putString("password", c.password)
            .putString("domain", c.domain)
            .putString("displayName", c.displayName)
            .putString("transport", c.transport)
            .putBoolean("srtp", c.srtp)
            .putInt("refresh", c.registerRefreshSec)
            .putInt("keepAlive", c.keepAliveSec)
            .apply()
    }

    fun load(): SipCredentials? {
        val server = prefs.getString("server", null) ?: return null
        fun str(key: String, default: String = "") = prefs.getString(key, default) ?: default
        return SipCredentials(
            accountName = str("accountName", "JioFiber"),
            server = server,
            proxy = str("proxy"),
            username = str("username"),
            login = str("login"),
            password = str("password"),
            domain = str("domain"),
            displayName = str("displayName"),
            transport = str("transport", "TLS"),
            srtp = prefs.getBoolean("srtp", false),
            registerRefreshSec = prefs.getInt("refresh", 3600),
            keepAliveSec = prefs.getInt("keepAlive", 15)
        )
    }

    fun clear() = prefs.edit().clear().apply()
}
