package com.airfiber.phone

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Favorite(val name: String, val number: String)

/** Favorites picked from the phone's contacts. Stored as plain prefs; only numbers and names, nothing secret. */
class FavoritesStore(context: Context) {
    private val prefs = context.getSharedPreferences("favorites", Context.MODE_PRIVATE)

    private val _favorites = MutableStateFlow(load())
    val favorites: StateFlow<List<Favorite>> = _favorites.asStateFlow()

    fun add(favorite: Favorite) {
        val current = _favorites.value
        if (current.any { it.number == favorite.number }) return
        val updated = current + favorite
        _favorites.value = updated
        persist(updated)
    }

    fun remove(number: String) {
        val updated = _favorites.value.filterNot { it.number == number }
        _favorites.value = updated
        persist(updated)
    }

    fun isFavorite(number: String) = _favorites.value.any { it.number == number }

    private fun load(): List<Favorite> {
        val raw = prefs.getStringSet("entries", emptySet()) ?: emptySet()
        return raw.mapNotNull { entry ->
            val parts = entry.split("\u0001")
            if (parts.size == 2) Favorite(name = parts[0], number = parts[1]) else null
        }
    }

    private fun persist(list: List<Favorite>) {
        val raw = list.map { "${it.name}\u0001${it.number}" }.toSet()
        prefs.edit().putStringSet("entries", raw).apply()
    }
}
