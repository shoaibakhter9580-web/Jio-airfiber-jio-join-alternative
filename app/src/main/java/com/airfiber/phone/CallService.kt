package com.airfiber.phone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CallService : Service() {

    companion object {
        const val ACTION_START = "com.airfiber.phone.START"
        const val ACTION_ANSWER = "com.airfiber.phone.ANSWER"
        const val ACTION_DECLINE = "com.airfiber.phone.DECLINE"
        const val ACTION_SILENCE = "com.airfiber.phone.SILENCE"
        const val ACTION_DIAL = "com.airfiber.phone.DIAL"
        const val EXTRA_NUMBER = "number"

        private const val CH_SERVICE = "airfiber_service"
        private const val CH_CALLS = "airfiber_calls"
        private const val NOTIF_SERVICE = 1
        private const val NOTIF_CALL = 2
        private const val WATCH_MS = 10_000L
        private const val BACKOFF_START_MS = 10_000L
        private const val BACKOFF_MAX_MS = 60_000L

        fun start(ctx: Context, action: String = ACTION_START, number: String? = null) {
            val i = Intent(ctx, CallService::class.java).setAction(action)
            number?.let { i.putExtra(EXTRA_NUMBER, it) }
            ContextCompat.startForegroundService(ctx, i)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var store: SipCredentialStore
    private lateinit var ringer: CallRinger
    private lateinit var engine: SipEngine

    private var nextAttemptAt = 0L
    private var backoffMs = BACKOFF_START_MS
    private var wifiWasUp = false

    override fun onCreate() {
        super.onCreate()
        store = SipCredentialStore(this)
        ringer = CallRinger(this)
        engine = try {
            LinphoneSipEngine(this)
        } catch (t: Throwable) {
            android.util.Log.e("CallService", "SIP engine failed to start", t)
            UnwiredSipEngine()
        }

        try {
            createChannels()
            ServiceCompat.startForeground(
                this,
                NOTIF_SERVICE,
                serviceNotification("AirFiber Phone is running"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } catch (t: Throwable) {
            // If the foreground notification can't start, the service would otherwise be
            // killed by the system a few seconds later anyway; log it and keep going so the
            // rest of onCreate (and the UI) still has a chance to work.
            android.util.Log.e("CallService", "startForeground failed", t)
        }

        engine.listener = object : SipEngine.Listener {
            override fun onRegState(state: RegState) {
                SipStatus.reg.value = state
                if (state == RegState.ONLINE) backoffMs = BACKOFF_START_MS
                runCatching {
                    getSystemService(NotificationManager::class.java)
                        .notify(NOTIF_SERVICE, serviceNotification(stateText(state)))
                }
            }

            override fun onIncoming(from: String) {
                SipStatus.incoming.value = from
                ringer.start()
                runCatching {
                    getSystemService(NotificationManager::class.java)
                        .notify(NOTIF_CALL, incomingNotification(from))
                }
            }

            override fun onCallEnded() {
                SipStatus.incoming.value = null
                ringer.stop()
                runCatching { getSystemService(NotificationManager::class.java).cancel(NOTIF_CALL) }
            }
        }

        // Check Wi-Fi and registration every 10 seconds while the service is alive.
        // watchdogTick() already catches its own exceptions, so nothing here can
        // throw out of the loop.
        scope.launch {
            while (isActive) {
                watchdogTick()
                delay(WATCH_MS)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        safely("onStartCommand(${intent?.action})") {
            when (intent?.action) {
                ACTION_ANSWER -> {
                    ringer.stop()
                    getSystemService(NotificationManager::class.java).cancel(NOTIF_CALL)
                    engine.answer()
                }
                ACTION_DECLINE -> {
                    ringer.stop()
                    getSystemService(NotificationManager::class.java).cancel(NOTIF_CALL)
                    engine.decline()
                }
                ACTION_SILENCE -> ringer.stop()
                ACTION_DIAL -> intent.getStringExtra(EXTRA_NUMBER)?.let { engine.placeCall(it) }
            }
        }
        return START_STICKY
    }

    /** Runs a block that calls into the SIP engine; logs and reports FAILED instead of crashing the app. */
    private inline fun safely(where: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            android.util.Log.e("CallService", "Failed in $where", t)
            SipStatus.reg.value = RegState.FAILED
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        ringer.stop()
        engine.unregister()
        (engine as? LinphoneSipEngine)?.shutdown()
        super.onDestroy()
    }

    private fun watchdogTick() {
        try {
            val creds = store.load() ?: return

            if (!wifiUp()) {
                wifiWasUp = false
                if (SipStatus.reg.value != RegState.OFFLINE) {
                    runCatching { engine.unregister() }
                    SipStatus.reg.value = RegState.OFFLINE
                }
                return
            }

            // Wi-Fi just came back: retry immediately instead of waiting out the backoff.
            if (!wifiWasUp) {
                wifiWasUp = true
                nextAttemptAt = 0L
                backoffMs = BACKOFF_START_MS
            }

            // Healthy: never re-register while online.
            if (SipStatus.reg.value == RegState.ONLINE) return

            val now = System.currentTimeMillis()
            if (now < nextAttemptAt) return

            SipStatus.reg.value = RegState.REGISTERING
            engine.register(creds)
            nextAttemptAt = now + backoffMs
            backoffMs = (backoffMs * 2).coerceAtMost(BACKOFF_MAX_MS)
        } catch (t: Throwable) {
            // A bad call into the SIP SDK must never crash the whole app.
            android.util.Log.e("CallService", "watchdogTick failed", t)
            SipStatus.reg.value = RegState.FAILED
            nextAttemptAt = System.currentTimeMillis() + backoffMs
            backoffMs = (backoffMs * 2).coerceAtMost(BACKOFF_MAX_MS)
        }
    }

    private fun wifiUp(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun stateText(state: RegState) = when (state) {
        RegState.ONLINE -> "Online"
        RegState.REGISTERING -> "Connecting…"
        RegState.FAILED -> "Not connected, retrying"
        RegState.OFFLINE -> "Offline, waiting for AirFiber Wi‑Fi"
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "Calling service", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CALLS, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // ringtone is played by CallRinger so it can be silenced
            }
        )
    }

    private fun serviceNotification(text: String): Notification =
        NotificationCompat.Builder(this, CH_SERVICE)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("AirFiber Phone")
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun incomingNotification(from: String): Notification {
        val fullScreen = PendingIntent.getActivity(
            this,
            0,
            Intent(this, IncomingCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CH_CALLS)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("Incoming call")
            .setContentText(from)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, "Decline", servicePending(ACTION_DECLINE, 2))
            .addAction(0, "Answer", servicePending(ACTION_ANSWER, 1))
            .build()
    }

    private fun servicePending(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, CallService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
