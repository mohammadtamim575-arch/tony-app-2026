package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

object TuniAlwaysOnBus {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _stopRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val stopRequested: SharedFlow<Unit> = _stopRequested.asSharedFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun requestStopFromNotification() {
        _stopRequested.tryEmit(Unit)
    }
}

class TuniAlwaysOnService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            TuniAlwaysOnBus.requestStopFromNotification()
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildOngoingNotification()

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }

        val started = runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            true
        }.getOrDefault(false)

        if (!started) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        acquireWakeLockIfNeeded()
        TuniAlwaysOnBus.setRunning(true)
        return START_STICKY
    }

    private fun acquireWakeLockIfNeeded() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Tuni::AlwaysOnWatch")?.apply {
                setReferenceCounted(false)
                acquire(12 * 60 * 60 * 1000L) // Safe bounded 12h cap; reacquired on restart
            }
        }
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "টুনি ২৪ ঘণ্টা নজরদারি ও ভয়েস",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "২৪ ঘণ্টা ভয়েস শোনা ও মেসেঞ্জার-ইমোর নক জানানোর জন্য সক্রিয় থাকে"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TuniAlwaysOnService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("টুনি ২৪ ঘণ্টা সক্রিয় আছে")
            .setContentText("কথা বললেই বা মেসেঞ্জার/ইমুতে নক এলেই টুনি সাড়া দেবে")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "থামান", stopPending)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun stopSelfCleanly() {
        releaseWakeLock()
        TuniAlwaysOnBus.setRunning(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            wakeLock = null
        }
    }

    override fun onDestroy() {
        releaseWakeLock()
        TuniAlwaysOnBus.setRunning(false)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "tuni_always_on_channel"
        private const val NOTIFICATION_ID = 2407
        private const val ACTION_STOP = "com.example.service.STOP_ALWAYS_ON"

        fun start(context: Context) {
            val intent = Intent(context, TuniAlwaysOnService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TuniAlwaysOnService::class.java))
            TuniAlwaysOnBus.setRunning(false)
        }
    }
}
