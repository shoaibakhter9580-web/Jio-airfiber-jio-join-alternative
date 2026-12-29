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

data class Favorite(val name: String, val number: String)

/**
 * In-memory call history for the AirFiber line. It is lost when the app is killed.
 * Replace with a Room database once the SIP engine is working.
 */
object CallHistory {
    private val _calls = MutableStateFlow<List<CallEntry>>(emptyList())
    val calls: StateFlow<List<CallEntry>> = _calls.asStateFlow()

    private val _favorites = MutableStateFlow<List<Favorite>>(emptyList())
    val favorites: StateFlow<List<Favorite>> = _favorites.asStateFlow()

    fun add(entry: CallEntry) {
        _calls.value = listOf(entry) + _calls.value
    }

    fun addFavorite(favorite: Favorite) {
        if (_favorites.value.none { it.number == favorite.number }) {
            _favorites.value = _favorites.value + favorite
        }
    }
}
