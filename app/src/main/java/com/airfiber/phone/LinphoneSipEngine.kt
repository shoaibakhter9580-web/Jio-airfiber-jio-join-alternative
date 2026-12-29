package com.airfiber.phone

import android.content.Context
import org.linphone.core.Account
import org.linphone.core.Call
import org.linphone.core.Core
import org.linphone.core.CoreListenerStub
import org.linphone.core.Factory
import org.linphone.core.Reason
import org.linphone.core.RegistrationState

/**
 * SIP engine backed by the Linphone SDK (org.linphone:linphone-sdk-android:5.5.49).
 * Registration, calls, and audio are handled by the SDK.
 */
class LinphoneSipEngine(private val context: Context) : SipEngine {

    override var listener: SipEngine.Listener? = null

    private var core: Core? = null
    private var account: Account? = null
    private var currentCall: Call? = null
    private var domain: String = ""

    private val coreListener = object : CoreListenerStub() {

        override fun onAccountRegistrationStateChanged(
            core: Core,
            account: Account,
            state: RegistrationState,
            message: String
        ) {
            val mapped = when (state) {
                RegistrationState.Ok -> RegState.ONLINE
                RegistrationState.Progress -> RegState.REGISTERING
                RegistrationState.Failed -> RegState.FAILED
                else -> RegState.OFFLINE
            }
            listener?.onRegState(mapped)
        }

        override fun onCallStateChanged(core: Core, call: Call, state: Call.State, message: String) {
            when (state) {
                Call.State.IncomingReceived -> {
                    currentCall = call
                    listener?.onIncoming(call.remoteAddress.username ?: "Unknown")
                }
                Call.State.End, Call.State.Error, Call.State.Released -> {
                    if (currentCall == call) currentCall = null
                    listener?.onCallEnded()
                }
                else -> Unit
            }
        }
    }

    override fun register(creds: SipCredentials) {
        val c = try {
            core ?: createCore().also { core = it }
        } catch (t: Throwable) {
            listener?.onRegState(RegState.FAILED)
            return
        }
        domain = creds.domain.substringBefore(':')

        c.clearAccounts()
        c.clearAllAuthInfo()

        val factory = Factory.instance()
        val identity = if (creds.username.contains('@')) {
            "sip:${creds.username}"
        } else {
            "sip:${creds.username}@$domain"
        }
        val authUser = creds.login.ifBlank { creds.username }.substringBefore('@')
        val transport = creds.transport.lowercase()

        val params = c.createAccountParams()
        params.identityAddress = factory.createAddress(identity)
        params.serverAddress = factory.createAddress("sip:${creds.proxy};transport=$transport")
        params.isRegisterEnabled = true

        c.addAuthInfo(
            factory.createAuthInfo(authUser, null, creds.password, null, null, domain)
        )
        val acc = c.createAccount(params)
        c.addAccount(acc)
        c.defaultAccount = acc
        account = acc
    }

    override fun unregister() {
        core?.clearAccounts()
        core?.clearAllAuthInfo()
        account = null
    }

    override fun placeCall(number: String) {
        val c = core ?: return
        if (account == null) return
        c.invite("sip:$number@$domain")
    }

    override fun answer() {
        currentCall?.accept()
    }

    override fun decline() {
        currentCall?.decline(Reason.Declined)
        currentCall = null
    }

    override fun hangup() {
        currentCall?.terminate()
    }

    /** Stops the SDK core. Call from the service's onDestroy. */
    fun shutdown() {
        core?.removeListener(coreListener)
        core?.stop()
        core = null
        account = null
    }

    private fun createCore(): Core {
        val c = Factory.instance().createCore(null, null, context)
        c.addListener(coreListener)
        c.start()
        return c
    }
}
