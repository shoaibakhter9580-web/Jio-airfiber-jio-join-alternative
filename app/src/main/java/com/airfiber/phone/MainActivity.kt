package com.airfiber.phone

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AppRoot() } }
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

    if (saved == null) {
        SetupScreen(onSave = { creds ->
            store.save(creds)
            saved = creds
            CallService.start(ctx)
        })
    } else {
        HomeScreen(
            reg = reg,
            onDial = { number -> CallService.start(ctx, CallService.ACTION_DIAL, number) }
        )
    }
}

@Composable
fun SetupScreen(onSave: (SipCredentials) -> Unit) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("5060") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Connect AirFiber Phone", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Enter the SIP details for your Jio line. They are stored encrypted on this phone. " +
                "Get them from Jio support or your account."
        )
        OutlinedTextField(
            value = user, onValueChange = { user = it },
            label = { Text("SIP username") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pass, onValueChange = { pass = it },
            label = { Text("SIP password") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = domain, onValueChange = { domain = it },
            label = { Text("SIP domain or server") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = port, onValueChange = { port = it.filter(Char::isDigit) },
            label = { Text("Port") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                onSave(
                    SipCredentials(
                        username = user.trim(),
                        password = pass,
                        domain = domain.trim(),
                        port = port.toIntOrNull() ?: 5060
                    )
                )
            },
            enabled = user.isNotBlank() && pass.isNotBlank() && domain.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save and connect") }
    }
}

@Composable
fun HomeScreen(reg: RegState, onDial: (String) -> Unit) {
    var number by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            when (reg) {
                RegState.ONLINE -> "Online"
                RegState.REGISTERING -> "Connecting…"
                RegState.FAILED -> "Not connected. Check Wi‑Fi and SIP details."
                RegState.OFFLINE -> "Offline. Connect to your AirFiber Wi‑Fi."
            },
            style = MaterialTheme.typography.titleMedium
        )
        OutlinedTextField(
            value = number,
            onValueChange = { number = it.filter { c -> c.isDigit() || c == '+' || c == '*' || c == '#' } },
            label = { Text("Number") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onDial(number) },
            enabled = reg == RegState.ONLINE && number.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Call") }
    }
}
