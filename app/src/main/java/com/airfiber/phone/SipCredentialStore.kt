package com.airfiber.phone

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class SipCredentials(
    val username: String,
    val password: String,
    val domain: String,
    val port: Int = 5060
)

/** Stores SIP details encrypted on the device. Nothing is written in plain text. */
class SipCredentialStore(context: Context) {

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "sip_secure",
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun save(c: SipCredentials) {
        prefs.edit()
            .putString("user", c.username)
            .putString("pass", c.password)
            .putString("domain", c.domain)
            .putInt("port", c.port)
            .apply()
    }

    fun load(): SipCredentials? {
        val user = prefs.getString("user", null) ?: return null
        return SipCredentials(
            username = user,
            password = prefs.getString("pass", "") ?: "",
            domain = prefs.getString("domain", "") ?: "",
            port = prefs.getInt("port", 5060)
        )
    }

    fun clear() = prefs.edit().clear().apply()
}
