package com.airfiber.phone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.airfiber.phone.SipCredentials

@Composable
fun SetupScreen(onSave: (SipCredentials) -> Unit) {
    var accountName by remember { mutableStateOf("JioFiber") }
    var server by remember { mutableStateOf("ue.wln.ims.jio.com") }
    var proxy by remember { mutableStateOf("jiofiber.local.html:5068") }
    var username by remember { mutableStateOf("") }
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("jiofiber.local.html:5068") }
    var displayName by remember { mutableStateOf("") }
    var transport by remember { mutableStateOf("TLS") }
    var srtp by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf("3600") }
    var keepAlive by remember { mutableStateOf("15") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Set up AirFiber Phone", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Copy the temporary SIP details from your router page. The app doesn't read them " +
                "from the router, so type them in here.",
            style = MaterialTheme.typography.bodyMedium
        )

        Text("Account", style = MaterialTheme.typography.titleSmall)
        Field("Account name", accountName) { accountName = it }
        Field("SIP server", server) { server = it }
        Field("SIP proxy", proxy) { proxy = it }
        Field("Username", username) { username = it }
        Field("Login (optional, same as username)", login) { login = it }
        Field("Password", password, secret = true) { password = it }
        Field("Domain", domain) { domain = it }
        Field("Display name", displayName) { displayName = it }

        Text("Connection", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("UDP", "TCP", "TLS").forEach { t ->
                FilterChip(
                    selected = transport == t,
                    onClick = { transport = t },
                    label = { Text(t) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Media encryption (SRTP)")
            Switch(checked = srtp, onCheckedChange = { srtp = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Register refresh (s)", refresh, numeric = true, modifier = Modifier.weight(1f)) {
                refresh = it.filter(Char::isDigit)
            }
            Field("Keep-alive (s)", keepAlive, numeric = true, modifier = Modifier.weight(1f)) {
                keepAlive = it.filter(Char::isDigit)
            }
        }

        Button(
            onClick = {
                onSave(
                    SipCredentials(
                        accountName = accountName.trim().ifEmpty { "JioFiber" },
                        server = server.trim(),
                        proxy = proxy.trim(),
                        username = username.trim(),
                        login = login.trim().ifEmpty { username.trim() },
                        password = password,
                        domain = domain.trim(),
                        displayName = displayName.trim(),
                        transport = transport,
                        srtp = srtp,
                        registerRefreshSec = refresh.toIntOrNull() ?: 3600,
                        keepAliveSec = keepAlive.toIntOrNull() ?: 15
                    )
                )
            },
            enabled = username.isNotBlank() && password.isNotBlank() && server.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save and connect") }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    secret: Boolean = false,
    numeric: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                secret -> KeyboardType.Password
                numeric -> KeyboardType.Number
                else -> KeyboardType.Text
            }
        )
    )
}
