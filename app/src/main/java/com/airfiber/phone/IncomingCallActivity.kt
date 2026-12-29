package com.airfiber.phone

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class IncomingCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        setContent {
            MaterialTheme {
                val from by SipStatus.incoming.collectAsState()

                // Close this screen once the call has ended.
                LaunchedEffect(from) {
                    if (from == null) finish()
                }

                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Incoming call", style = MaterialTheme.typography.titleMedium)
                        Text(from ?: "", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Press a volume key to silence the ring",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Button(onClick = {
                            send(CallService.ACTION_DECLINE)
                            finish()
                        }) { Text("Decline") }

                        Button(onClick = {
                            send(CallService.ACTION_ANSWER)
                            finish()
                        }) { Text("Answer") }
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            send(CallService.ACTION_SILENCE)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun send(action: String) {
        ContextCompat.startForegroundService(
            this,
            Intent(this, CallService::class.java).setAction(action)
        )
    }
}
