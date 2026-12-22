package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.KsTrackDatabase
import com.example.data.local.LocalAlertEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.util.GeoAndSystemUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snap = GeoAndSystemUtils.collectHardwareSnapshot(context)
                KsTrackDatabase.getInstance(context).alertDao().insert(
                    LocalAlertEntity(
                        id = "boot_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        deviceId = snap.deviceId,
                        deviceName = snap.displayName,
                        type = AlertType.DEVICE_RESTART.name,
                        severity = AlertSeverity.INFO.name,
                        title = "Device Restarted",
                        details = "${snap.displayName} booted at ${snap.batteryPercent}% battery (${snap.networkType}).",
                        acknowledged = false,
                        recordedAtMillis = System.currentTimeMillis(),
                        synced = false
                    )
                )
            } finally {
                pending.finish()
            }
        }
    }
}
