package com.airfiber.phone.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.airfiber.phone.CallDirection
import com.airfiber.phone.CallEntry
import com.airfiber.phone.Contact
import com.airfiber.phone.Favorite
import com.airfiber.phone.FavoritesStore
import com.airfiber.phone.RegState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class CallFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing");

    fun matches(e: CallEntry): Boolean = when (this) {
        ALL -> true
        MISSED -> e.direction == CallDirection.MISSED
        INCOMING -> e.direction == CallDirection.INCOMING
        OUTGOING -> e.direction == CallDirection.OUTGOING
    }
}

@Composable
fun HomeScreen(
    reg: RegState,
    calls: List<CallEntry>,
    contacts: List<Contact>,
    favoritesStore: FavoritesStore,
    onCall: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CallFilter.ALL) }
    var showAddFavorite by remember { mutableStateOf(false) }
    val favorites by favoritesStore.favorites.collectAsState()

    val visible = calls.filter { e ->
        filter.matches(e) && (
            query.isBlank() ||
                (e.name ?: "").contains(query, ignoreCase = true) ||
                e.number.contains(query)
            )
    }

    if (showAddFavorite) {
        AddFavoriteDialog(
            contacts = contacts,
            onPick = { c ->
                favoritesStore.add(Favorite(c.name, c.number))
                showAddFavorite = false
            },
            onDismiss = { showAddFavorite = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { /* side menu not built yet */ }) {
                    Icon(Icons.Default.Menu, contentDescription = "Menu")
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search calls and contacts") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { /* voice search not implemented */ }) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice search")
                }
            }
        }

        item {
            Text(
                regLabel(reg),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                items(CallFilter.entries) { f ->
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                }
            }
        }

        item {
            Text(
                "Favorites",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
            )
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(favorites) { f ->
                    FavoriteAvatar(f, onClick = { onCall(f.number) })
                }
                item { AddFavoriteButton { showAddFavorite = true } }
            }
        }

        if (visible.isEmpty()) {
            item {
                Text(
                    if (calls.isEmpty()) "No calls yet." else "No matches.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        groupByDate(visible).forEach { (label, entries) ->
            item {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
                )
            }
            items(entries) { e ->
                CallRow(e, onClick = { onCall(e.number) })
            }
        }
    }
}

@Composable
fun AddFavoriteDialog(contacts: List<Contact>, onPick: (Contact) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = contacts.filter { it.name.contains(query, ignoreCase = true) || it.number.contains(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Add favorite") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search contacts") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.width(8.dp))
                LazyColumn {
                    items(filtered.take(50)) { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onPick(c) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ContactAvatar(c.name, c.photoUri, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(c.name)
                                Text(c.number, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (contacts.isEmpty()) {
                        item { Text("No contacts available yet. Allow contacts access first.") }
                    }
                }
            }
        }
    )
}

@Composable
fun AddFavoriteButton(onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(72.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.padding(bottom = 4.dp)) {
            IconButton(onClick = onClick) {
                Icon(Icons.Default.Add, contentDescription = "Add favorite")
            }
        }
        Text("Add", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun FavoriteAvatar(f: Favorite, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(72.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ContactAvatar(f.name, null, size = 56.dp)
        Text(f.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun CallRow(e: CallEntry, onClick: () -> Unit) {
    val missed = e.direction == CallDirection.MISSED
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatar(e.name ?: e.number, null, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                e.name ?: e.number,
                style = MaterialTheme.typography.bodyLarge,
                color = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                "${directionLabel(e.direction)} · ${timeLabel(e.timestamp)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onClick) {
            Icon(Icons.Default.Call, contentDescription = "Call ${e.name ?: e.number}")
        }
    }
}

private fun directionLabel(d: CallDirection) = when (d) {
    CallDirection.INCOMING -> "Incoming"
    CallDirection.OUTGOING -> "Outgoing"
    CallDirection.MISSED -> "Missed"
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")

private fun timeLabel(ts: Long): String =
    Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(timeFormat)

fun groupByDate(list: List<CallEntry>): Map<String, List<CallEntry>> {
    val today = java.time.LocalDate.now()
    return list.groupBy { e ->
        val d = Instant.ofEpochMilli(e.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> d.format(dateFormat)
        }
    }
}
