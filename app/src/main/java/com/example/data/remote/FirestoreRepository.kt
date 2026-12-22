package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.CommandStatus
import com.example.data.model.DeviceRecord
import com.example.data.model.LocationPoint
import com.example.data.model.RemoteCommand
import com.example.data.model.SafeZone
import com.example.data.model.SecurityAlert
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeCollection(
        subCollection: String,
        crossinline queryBuilder: (Query) -> Query = { it }
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subCollection"
        val base = userRoot(uid).collection(subCollection)
        emitAll(
            queryBuilder(base)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val ex = fsError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDevices(): Flow<List<DeviceRecord>> = observeCollection("devices")

    fun observeLocations(sinceMillis: Long): Flow<List<LocationPoint>> =
        observeCollection("locations") { q ->
            q.whereGreaterThanOrEqualTo("recordedAtMillis", sinceMillis)
                .orderBy("recordedAtMillis", Query.Direction.DESCENDING)
                .limit(200)
        }

    fun observeAlerts(): Flow<List<SecurityAlert>> =
        observeCollection("alerts") { q ->
            q.orderBy("recordedAtMillis", Query.Direction.DESCENDING).limit(120)
        }

    fun observePendingCommands(targetDeviceId: String): Flow<List<RemoteCommand>> =
        observeCollection("commands") { q ->
            q.whereEqualTo("targetDeviceId", targetDeviceId)
                .whereEqualTo("status", CommandStatus.PENDING.name)
        }

    fun observeSafeZones(): Flow<List<SafeZone>> = observeCollection("safeZones")

    suspend fun upsertDevice(deviceId: String, record: DeviceRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/devices/$deviceId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("devices").document(deviceId)
            docPath = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                val updatePayload = mutableMapOf<String, Any?>(
                    "name" to record.name.take(80).ifBlank { "Android Device" },
                    "online" to record.online,
                    "latitude" to record.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to record.longitude.coerceIn(-180.0, 180.0),
                    "accuracyMeters" to record.accuracyMeters.coerceIn(0.0, 100000.0),
                    "speedMps" to record.speedMps.coerceIn(0.0, 500.0),
                    "addressHint" to record.addressHint?.take(160),
                    "batteryPercent" to record.batteryPercent.coerceIn(0, 100),
                    "charging" to record.charging,
                    "networkType" to record.networkType.take(40),
                    "wifiSsidHint" to record.wifiSsidHint?.take(80),
                    "simCount" to record.simCount.coerceIn(0, 4),
                    "simSummary" to record.simSummary?.take(160),
                    "imeiNote" to record.imeiNote?.take(160),
                    "ringActive" to record.ringActive,
                    "recoveryMessage" to record.recoveryMessage?.take(280),
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updatePayload).await()
            } else {
                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to record.name.take(80).ifBlank { "Android Device" },
                    "model" to record.model.take(80).ifBlank { "Unknown" },
                    "manufacturer" to record.manufacturer.take(60).ifBlank { "Android" },
                    "androidVersion" to record.androidVersion.take(30).ifBlank { "Unknown" },
                    "sdkInt" to record.sdkInt.coerceIn(1, 100),
                    "online" to record.online,
                    "latitude" to record.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to record.longitude.coerceIn(-180.0, 180.0),
                    "accuracyMeters" to record.accuracyMeters.coerceIn(0.0, 100000.0),
                    "speedMps" to record.speedMps.coerceIn(0.0, 500.0),
                    "addressHint" to record.addressHint?.take(160),
                    "batteryPercent" to record.batteryPercent.coerceIn(0, 100),
                    "charging" to record.charging,
                    "networkType" to record.networkType.take(40),
                    "wifiSsidHint" to record.wifiSsidHint?.take(80),
                    "simCount" to record.simCount.coerceIn(0, 4),
                    "simSummary" to record.simSummary?.take(160),
                    "imeiNote" to record.imeiNote?.take(160),
                    "ringActive" to record.ringActive,
                    "recoveryMessage" to record.recoveryMessage?.take(280),
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDeviceRingState(deviceId: String, ringActive: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/devices/$deviceId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("devices").document(deviceId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "ringActive" to ringActive,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDevice(deviceId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/devices/$deviceId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("devices").document(deviceId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushLocationPoint(pointId: String, point: LocationPoint): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/locations/$pointId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("locations").document(pointId)
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "deviceId" to point.deviceId,
                "latitude" to point.latitude.coerceIn(-90.0, 90.0),
                "longitude" to point.longitude.coerceIn(-180.0, 180.0),
                "accuracyMeters" to point.accuracyMeters.coerceIn(0.0, 100000.0),
                "speedMps" to point.speedMps.coerceIn(0.0, 500.0),
                "source" to point.source,
                "recordedAtMillis" to point.recordedAtMillis.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushAlert(alertId: String, alert: SecurityAlert): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("alerts").document(alertId)
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "deviceId" to alert.deviceId,
                "deviceName" to alert.deviceName.take(80),
                "type" to alert.type,
                "severity" to alert.severity,
                "title" to alert.title.take(100).ifBlank { "Security Event" },
                "details" to alert.details.take(300),
                "acknowledged" to alert.acknowledged,
                "recordedAtMillis" to alert.recordedAtMillis.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeAlert(alertId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("alerts").document(alertId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "acknowledged" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendCommand(
        targetDeviceId: String,
        senderDeviceId: String,
        type: String,
        payload: String? = null,
        durationSeconds: Int = 45
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/commands"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("commands").document()
            docPath = ref.path
            val data = mutableMapOf<String, Any?>(
                "userId" to uid,
                "targetDeviceId" to targetDeviceId,
                "senderDeviceId" to senderDeviceId,
                "type" to type,
                "payload" to payload?.take(280),
                "durationSeconds" to durationSeconds.coerceIn(0, 600),
                "status" to CommandStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markCommandStatus(commandId: String, status: CommandStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/commands/$commandId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("commands").document(commandId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSafeZone(zoneId: String, zone: SafeZone): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/safeZones/$zoneId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("safeZones").document(zoneId)
            docPath = ref.path
            val data = mapOf(
                "userId" to uid,
                "label" to zone.label.take(60).ifBlank { "Safe Zone" },
                "latitude" to zone.latitude.coerceIn(-90.0, 90.0),
                "longitude" to zone.longitude.coerceIn(-180.0, 180.0),
                "radiusMeters" to zone.radiusMeters.coerceIn(25, 50000),
                "active" to zone.active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSafeZone(zoneId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/safeZones/$zoneId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("safeZones").document(zoneId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
