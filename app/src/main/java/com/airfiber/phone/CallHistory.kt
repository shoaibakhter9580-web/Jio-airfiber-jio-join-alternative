package com.airfiber.phone

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallDirection { INCOMING, OUTGOING, MISSED }

data class CallEntry(
    val number: String,
    val name: String?,
    val direction: CallDirection,
    val timestamp: Long,
    val durationSec: Int = 0
)

/**
 * In-memory history of calls placed or received through the AirFiber SIP line.
 * The system call log never sees these, since they don't use the cellular radio.
 * Replace with a Room database so this survives the app being killed.
 */
object CallHistory {
    private val _calls = MutableStateFlow<List<CallEntry>>(emptyList())
    val calls: StateFlow<List<CallEntry>> = _calls.asStateFlow()

    fun add(entry: CallEntry) {
        _calls.value = listOf(entry) + _calls.value
    }
}
