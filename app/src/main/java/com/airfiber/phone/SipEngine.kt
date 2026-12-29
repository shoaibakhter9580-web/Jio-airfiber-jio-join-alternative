package com.airfiber.phone

import kotlinx.coroutines.flow.MutableStateFlow

enum class RegState { OFFLINE, REGISTERING, ONLINE, FAILED }

/**
 * Abstraction over the SIP stack. The app only talks to this interface, so the
 * underlying library can be swapped after it is tested against the Jio server.
 */
interface SipEngine {
    var listener: Listener?

    fun register(creds: SipCredentials)
    fun unregister()
    fun placeCall(number: String)
    fun answer()
    fun decline()
    fun hangup()

    interface Listener {
        fun onRegState(state: RegState)
        fun onIncoming(from: String)
        fun onCallEnded()
    }
}

/** Shared UI state, read by MainActivity and IncomingCallActivity. */
object SipStatus {
    val reg = MutableStateFlow(RegState.OFFLINE)
    val incoming = MutableStateFlow<String?>(null)
}

/**
 * Placeholder engine. It never registers, so the app shows "Not connected"
 * until a real SIP library is wired in. This keeps the rest of the app testable.
 */
class UnwiredSipEngine : SipEngine {
    override var listener: SipEngine.Listener? = null

    override fun register(creds: SipCredentials) {
        listener?.onRegState(RegState.FAILED)
    }

    override fun unregister() {}
    override fun placeCall(number: String) {}
    override fun answer() {}
    override fun decline() {}
    override fun hangup() {}
}
