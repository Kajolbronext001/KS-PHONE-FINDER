package com.example.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import com.example.data.local.KsTrackDatabase
import com.example.data.local.LocalAlertEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.util.GeoAndSystemUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

class KsDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onPasswordFailed(context: Context, intent: Intent, user: UserHandle) {
        super.onPasswordFailed(context, intent, user)
        logFailedUnlock(context)
    }

    @Deprecated("Legacy API callback")
    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        logFailedUnlock(context)
    }

    private fun logFailedUnlock(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val snap = GeoAndSystemUtils.collectHardwareSnapshot(context)
            KsTrackDatabase.getInstance(context).alertDao().insert(
                LocalAlertEntity(
                    id = "unl_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    deviceId = snap.deviceId,
                    deviceName = snap.displayName,
                    type = AlertType.FAILED_UNLOCK.name,
                    severity = AlertSeverity.CRITICAL.name,
                    title = "Failed Unlock Attempt",
                    details = "Incorrect screen lock credential entered on ${snap.displayName}.",
                    acknowledged = false,
                    recordedAtMillis = System.currentTimeMillis(),
                    synced = false
                )
            )
        }
    }
}
