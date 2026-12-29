package com.airfiber.phone.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.airfiber.phone.CallEntry
import com.airfiber.phone.Contact
import com.airfiber.phone.FavoritesStore
import com.airfiber.phone.RegState

// AirFiber's own palette. Not Google's colors or assets.
private val AirFiberScheme = lightColorScheme(
    primary = Color(0xFF00707A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBDEFF3),
    onPrimaryContainer = Color(0xFF002022),
    secondary = Color(0xFF4A6366),
    background = Color(0xFFF7FBFB),
    surface = Color(0xFFF7FBFB),
    surfaceVariant = Color(0xFFE3EEEF),
    error = Color(0xFFB3261E)
)

@Composable
fun AirFiberTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AirFiberScheme, content = content)
}

enum class Tab(val label: String, val glyph: String) {
    HOME("Home", "⌂"),
    CONTACTS("Contacts", "☺"),
    KEYPAD("Keypad", "⠿")
}

@Composable
fun AirFiberApp(
    reg: RegState,
    calls: List<CallEntry>,
    contacts: List<Contact>,
    hasContactsPermission: Boolean,
    favoritesStore: FavoritesStore,
    onCall: (String) -> Unit
) {
    var tab by remember { mutableStateOf(Tab.HOME) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.glyph) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                Tab.HOME -> HomeScreen(
                    reg = reg, calls = calls, contacts = contacts,
                    favoritesStore = favoritesStore, onCall = onCall
                )
                Tab.CONTACTS -> ContactsScreen(
                    contacts = contacts, hasPermission = hasContactsPermission,
                    favoritesStore = favoritesStore, onCall = onCall
                )
                Tab.KEYPAD -> KeypadScreen(reg = reg, onCall = onCall)
            }
        }
    }
}

fun regLabel(reg: RegState): String = when (reg) {
    RegState.ONLINE -> "Online"
    RegState.REGISTERING -> "Connecting…"
    RegState.FAILED -> "Not connected. Checking again."
    RegState.OFFLINE -> "Offline. Connect to your AirFiber Wi‑Fi."
}
