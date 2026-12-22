package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.KsTrackDatabase
import com.example.data.local.LocalLocationEntity
import com.example.data.model.LocationSource
import com.example.data.prefs.PreferencesRepository
import com.example.util.GeoAndSystemUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class TrackingForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var trackingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel(this)
        val notification = buildNotification(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (trackingJob == null) {
            trackingJob = serviceScope.launch {
                val db = KsTrackDatabase.getInstance(applicationContext)
                val prefsRepo = PreferencesRepository(applicationContext)
                val deviceId = GeoAndSystemUtils.getDeviceId(applicationContext)
                while (isActive) {
                    val prefs = prefsRepo.prefsFlow.first()
                    if (!GeoAndSystemUtils.hasLocationPermission(applicationContext)) break
                    val loc = GeoAndSystemUtils.getBestLocation(applicationContext, prefs.highAccuracyGps)
                    if (loc != null) {
                        val now = System.currentTimeMillis()
                        db.locationDao().insert(
                            LocalLocationEntity(
                                id = "loc_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                                deviceId = deviceId,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                accuracyMeters = loc.accuracy.toDouble(),
                                speedMps = loc.speed.toDouble(),
                                source = if (GeoAndSystemUtils.isOnline(applicationContext)) {
                                    LocationSource.GPS.name
                                } else {
                                    LocationSource.OFFLINE_CACHE.name
                                },
                                recordedAtMillis = now,
                                synced = false
                            )
                        )
                        val cutoff = now - prefs.retentionHours * 3_600_000L
                        db.locationDao().pruneOlderThan(cutoff)
                    }
                    delay(prefs.intervalSeconds.coerceIn(30, 900) * 1000L)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "ks_tracking_channel"
        const val NOTIFICATION_ID = 1042
        const val ACTION_STOP = "com.example.action.STOP_TRACKING"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.tracking_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.tracking_channel_desc)
                }
                nm.createNotificationChannel(channel)
            }
        }

        private fun buildNotification(context: Context): Notification {
            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("KS-Phone Track")
                .setContentText("Location protection & offline cache active")
                .setContentIntent(openIntent)
                .setOngoing(true)
                .build()
        }

        fun start(context: Context) {
            if (!GeoAndSystemUtils.hasLocationPermission(context)) return
            val intent = Intent(context, TrackingForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TrackingForegroundService::class.java))
        }
    }
}
