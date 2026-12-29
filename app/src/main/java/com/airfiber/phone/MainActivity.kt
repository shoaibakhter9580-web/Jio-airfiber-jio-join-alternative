package com.airfiber.phone

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.airfiber.phone.ui.AirFiberApp
import com.airfiber.phone.ui.AirFiberTheme
import com.airfiber.phone.ui.SetupScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AirFiberTheme { AppRoot() } }
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    // SipCredentialStore falls back to plain storage internally if encryption
    // fails, rather than throwing, so it's safe to construct directly here.
    val store = remember { SipCredentialStore(ctx) }
    val favoritesStore = remember { FavoritesStore(ctx) }
    var saved by remember { mutableStateOf(store.load()) }
    val reg by SipStatus.reg.collectAsState()

    var hasContactsPermission by remember { mutableStateOf(ContactsRepository.hasContactsPermission(ctx)) }
    var hasCallLogPermission by remember { mutableStateOf(ContactsRepository.hasCallLogPermission(ctx)) }
    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var systemCalls by remember { mutableStateOf<List<CallEntry>>(emptyList()) }
    val airFiberCalls by CallHistory.calls.collectAsState()

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasContactsPermission = ContactsRepository.hasContactsPermission(ctx)
        hasCallLogPermission = ContactsRepository.hasCallLogPermission(ctx)
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.launch(needed.toTypedArray())
        if (saved != null) CallService.start(ctx)
    }

    // Load contacts and the system call log once permission is granted.
    LaunchedEffect(hasContactsPermission, hasCallLogPermission) {
        if (hasContactsPermission) {
            contacts = withContext(Dispatchers.IO) { ContactsRepository.loadContacts(ctx) }
        }
        if (hasCallLogPermission) {
            systemCalls = withContext(Dispatchers.IO) { ContactsRepository.loadCallLog(ctx) }
        }
    }

    // Reload whenever the device reports contacts or the call log changed.
    LaunchedEffect(hasContactsPermission, hasCallLogPermission) {
        if (!hasContactsPermission && !hasCallLogPermission) return@LaunchedEffect
        ContactsRepository.observeChanges(ctx).collect {
            if (hasContactsPermission) {
                contacts = withContext(Dispatchers.IO) { ContactsRepository.loadContacts(ctx) }
            }
            if (hasCallLogPermission) {
                systemCalls = withContext(Dispatchers.IO) { ContactsRepository.loadCallLog(ctx) }
            }
        }
    }

    val creds = saved
    if (creds == null) {
        SetupScreen { c ->
            store.save(c)
            saved = c
            CallService.start(ctx)
        }
    } else {
        // AirFiber calls (this app's SIP line) merged with the phone's own call log, newest first.
        val mergedCalls = remember(airFiberCalls, systemCalls, contacts) {
            (airFiberCalls + systemCalls)
                .map { e -> if (e.name == null) e.copy(name = ContactsRepository.nameFor(e.number, contacts)) else e }
                .sortedByDescending { it.timestamp }
        }

        AirFiberApp(
            reg = reg,
            calls = mergedCalls,
            contacts = contacts,
            hasContactsPermission = hasContactsPermission,
            favoritesStore = favoritesStore,
            onCall = { number ->
                CallHistory.add(
                    CallEntry(
                        number = number,
                        name = ContactsRepository.nameFor(number, contacts),
                        direction = CallDirection.OUTGOING,
                        timestamp = System.currentTimeMillis()
                    )
                )
                CallService.start(ctx, CallService.ACTION_DIAL, number)
            }
        )
    }
}
