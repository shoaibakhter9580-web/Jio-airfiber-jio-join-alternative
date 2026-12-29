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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AirFiberTheme { AppRoot() } }
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val store = remember { SipCredentialStore(ctx) }
    var saved by remember { mutableStateOf(store.load()) }
    val reg by SipStatus.reg.collectAsState()

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        val needed = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.launch(needed.toTypedArray())
        if (saved != null) CallService.start(ctx)
    }

    val creds = saved
    if (creds == null) {
        SetupScreen { c ->
            store.save(c)
            saved = c
            CallService.start(ctx)
        }
    } else {
        AirFiberApp(reg = reg, onCall = { number ->
            CallHistory.add(
                CallEntry(
                    number = number,
                    name = null,
                    direction = CallDirection.OUTGOING,
                    timestamp = System.currentTimeMillis()
                )
            )
            CallService.start(ctx, CallService.ACTION_DIAL, number)
        })
    }
}
