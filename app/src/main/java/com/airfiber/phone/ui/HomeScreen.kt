package com.airfiber.phone.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.airfiber.phone.CallDirection
import com.airfiber.phone.CallEntry
import com.airfiber.phone.CallHistory
import com.airfiber.phone.Favorite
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
fun HomeScreen(reg: RegState, onCall: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CallFilter.ALL) }
    val calls by CallHistory.calls.collectAsState()
    val favorites by CallHistory.favorites.collectAsState()

    val visible = calls.filter { e ->
        filter.matches(e) && (
            query.isBlank() ||
                (e.name ?: "").contains(query, ignoreCase = true) ||
                e.number.contains(query)
            )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search calls and contacts") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )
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
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) }
                    )
                }
            }
        }

        if (favorites.isNotEmpty()) {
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
                        FavoriteAvatar(f) { onCall(f.number) }
                    }
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                Text(
                    if (calls.isEmpty()) {
                        "No calls yet. Calls on your AirFiber line will appear here."
                    } else {
                        "No matches."
                    },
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
                CallRow(e) { onCall(e.number) }
            }
        }
    }
}

@Composable
fun FavoriteAvatar(f: Favorite, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(72.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(f.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
        }
        Text(f.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun CallRow(e: CallEntry, onClick: () -> Unit) {
    val missed = e.direction == CallDirection.MISSED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text((e.name ?: e.number).take(1).uppercase())
        }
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

/** Groups calls under "Today", "Yesterday", or a full date, newest first. */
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
