package com.airfiber.phone.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.airfiber.phone.Contact
import com.airfiber.phone.Favorite
import com.airfiber.phone.FavoritesStore

@Composable
fun ContactsScreen(
    contacts: List<Contact>,
    hasPermission: Boolean,
    favoritesStore: FavoritesStore,
    onCall: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val favorites by favoritesStore.favorites.collectAsState()
    val filtered = contacts.filter {
        it.name.contains(query, ignoreCase = true) || it.number.contains(query)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search contacts") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )

        if (!hasPermission) {
            Text(
                "Allow contacts access to see your contacts here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            return@Column
        }

        if (contacts.isEmpty()) {
            Text(
                "No contacts found on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        LazyColumn {
            items(filtered, key = { it.id }) { c ->
                val isFav = favorites.any { it.number == c.number }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ContactAvatar(c.name, c.photoUri, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f).clickable { onCall(c.number) }) {
                        Text(c.name, style = MaterialTheme.typography.bodyLarge)
                        Text(c.number, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        if (isFav) favoritesStore.remove(c.number) else favoritesStore.add(Favorite(c.name, c.number))
                    }) {
                        Icon(
                            if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isFav) "Remove favorite" else "Add favorite"
                        )
                    }
                    IconButton(onClick = { onCall(c.number) }) {
                        Icon(Icons.Default.Call, contentDescription = "Call ${c.name}")
                    }
                }
            }
        }
    }
}
