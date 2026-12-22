package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class LocationSource { GPS, NETWORK, OFFLINE_CACHE }

enum class AlertType {
    SIM_CHANGE,
    FAILED_UNLOCK,
    LOW_BATTERY,
    NETWORK_LOST,
    NETWORK_RESTORED,
    DEVICE_RESTART,
    GEOFENCE_ENTER,
    GEOFENCE_EXIT,
    REMOTE_RING,
    SOS_TRIGGERED
}

enum class AlertSeverity { INFO, WARNING, CRITICAL }

enum class CommandType {
    RING_START,
    RING_STOP,
    SET_RECOVERY_MESSAGE,
    REQUEST_LOCATION_PING,
    LOCK_DEVICE_PROMPT
}

enum class CommandStatus { PENDING, EXECUTED, FAILED }

enum class CompatibilityState { SUPPORTED, PERMISSION_NEEDED, LIMITED_BY_OS, RESTRICTED }

@Keep
@IgnoreExtraProperties
data class DeviceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val model: String = "",
    val manufacturer: String = "",
    val androidVersion: String = "",
    val sdkInt: Int = 24,
    val online: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val speedMps: Double = 0.0,
    val addressHint: String? = null,
    val batteryPercent: Int = 0,
    val charging: Boolean = false,
    val networkType: String = "Offline",
    val wifiSsidHint: String? = null,
    val simCount: Int = 0,
    val simSummary: String? = null,
    val imeiNote: String? = null,
    val ringActive: Boolean = false,
    val recoveryMessage: String? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationPoint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val speedMps: Double = 0.0,
    val source: String = LocationSource.GPS.name,
    val recordedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val type: String = AlertType.LOW_BATTERY.name,
    val severity: String = AlertSeverity.INFO.name,
    val title: String = "",
    val details: String = "",
    val acknowledged: Boolean = false,
    val recordedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteCommand(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetDeviceId: String = "",
    val senderDeviceId: String = "",
    val type: String = CommandType.RING_START.name,
    val payload: String? = null,
    val durationSeconds: Int = 45,
    val status: String = CommandStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafeZone(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Int = 250,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CompatibilityItem(
    val id: String,
    val title: String,
    val description: String,
    val state: CompatibilityState,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

data class DeviceHardwareSnapshot(
    val deviceId: String,
    val displayName: String,
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val batteryPercent: Int,
    val charging: Boolean,
    val online: Boolean,
    val networkType: String,
    val wifiHint: String,
    val simCount: Int,
    val simSummary: String,
    val imeiNote: String,
    val hasMotionSensor: Boolean,
    val hasCompassSensor: Boolean
)
