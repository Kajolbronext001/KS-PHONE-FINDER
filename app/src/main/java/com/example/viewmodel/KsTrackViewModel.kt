package com.example.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CachedDeviceEntity
import com.example.data.local.KsTrackDatabase
import com.example.data.local.LocalAlertEntity
import com.example.data.local.LocalLocationEntity
import com.example.data.model.AlertSeverity
import com.example.data.model.AlertType
import com.example.data.model.CommandStatus
import com.example.data.model.CommandType
import com.example.data.model.DeviceHardwareSnapshot
import com.example.data.model.DeviceRecord
import com.example.data.model.LocationPoint
import com.example.data.model.LocationSource
import com.example.data.model.SafeZone
import com.example.data.model.SecurityAlert
import com.example.data.model.UiState
import com.example.data.prefs.PreferencesRepository
import com.example.data.prefs.UserPrefs
import com.example.data.remote.FirestoreRepository
import com.example.localization.AppLanguage
import com.example.service.AlarmController
import com.example.service.RecoveryAlarmActivity
import com.example.service.TrackingForegroundService
import com.example.util.GeoAndSystemUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class KsTrackViewModel(
    private val appContext: Context,
    private val userId: String,
    private val firestoreRepo: FirestoreRepository,
    private val localDb: KsTrackDatabase,
    private val prefsRepo: PreferencesRepository
) : ViewModel() {

    val myDeviceId: String = GeoAndSystemUtils.getDeviceId(appContext)

    private val _hardware = MutableStateFlow(GeoAndSystemUtils.collectHardwareSnapshot(appContext))
    val hardware: StateFlow<DeviceHardwareSnapshot> = _hardware.asStateFlow()

    private val _isOnline = MutableStateFlow(GeoAndSystemUtils.isOnline(appContext))
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _azimuth = MutableStateFlow(0f)
    val azimuth: StateFlow<Float> = _azimuth.asStateFlow()

    private val _selectedDeviceId = MutableStateFlow(myDeviceId)
    val selectedDeviceId: StateFlow<String> = _selectedDeviceId.asStateFlow()

    private val _isRefreshingGps = MutableStateFlow(false)
    val isRefreshingGps: StateFlow<Boolean> = _isRefreshingGps.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private var lowBatteryLoggedThisSession = false
    private val processedCommandIds = mutableSetOf<String>()

    val prefs: StateFlow<UserPrefs> = prefsRepo.prefsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        UserPrefs()
    )

    val devicesState: StateFlow<UiState<List<DeviceRecord>>> = firestoreRepo.observeDevices()
        .map<List<DeviceRecord>, UiState<List<DeviceRecord>>> { list ->
            viewModelScope.launch(Dispatchers.IO) {
                localDb.deviceCacheDao().upsertAll(
                    list.map {
                        CachedDeviceEntity(
                            deviceId = it.id,
                            name = it.name,
                            model = it.model,
                            manufacturer = it.manufacturer,
                            androidVersion = it.androidVersion,
                            sdkInt = it.sdkInt,
                            online = it.online,
                            latitude = it.latitude,
                            longitude = it.longitude,
                            accuracyMeters = it.accuracyMeters,
                            speedMps = it.speedMps,
                            batteryPercent = it.batteryPercent,
                            charging = it.charging,
                            networkType = it.networkType,
                            simCount = it.simCount,
                            simSummary = it.simSummary ?: "",
                            ringActive = it.ringActive,
                            recoveryMessage = it.recoveryMessage ?: "",
                            lastSeenMillis = it.lastSeenAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                )
            }
            UiState.Success(list)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(UiState.Error(root.message ?: "Unable to sync devices"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cachedDevices: StateFlow<List<CachedDeviceEntity>> = localDb.deviceCacheDao().observeDevices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val remoteAlerts: StateFlow<List<SecurityAlert>> = firestoreRepo.observeAlerts()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localAlerts: StateFlow<List<LocalAlertEntity>> = localDb.alertDao().observeAlerts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncCount: StateFlow<Int> = localDb.alertDao().observeUnsyncedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val safeZones: StateFlow<List<SafeZone>> = firestoreRepo.observeSafeZones()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val localHistory: StateFlow<List<LocalLocationEntity>> = prefs
        .map { it.retentionHours }
        .flatMapLatest { hours ->
            val since = System.currentTimeMillis() - hours * 3_600_000L
            localDb.locationDao().observeLocationsSince(since)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val combinedAlerts: StateFlow<List<SecurityAlert>> = combine(remoteAlerts, localAlerts) { remote, local ->
        val remoteIds = remote.map { it.id }.toSet()
        val unsyncedMapped = local.filter { it.id !in remoteIds }.map {
            SecurityAlert(
                id = it.id,
                userId = userId,
                deviceId = it.deviceId,
                deviceName = it.deviceName,
                type = it.type,
                severity = it.severity,
                title = it.title,
                details = it.details,
                acknowledged = it.acknowledged,
                recordedAtMillis = it.recordedAtMillis
            )
        }
        (remote + unsyncedMapped).sortedByDescending { it.recordedAtMillis }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val wasOffline = !_isOnline.value
            _isOnline.value = true
            if (wasOffline) {
                viewModelScope.launch {
                    logAlertInternal(
                        AlertType.NETWORK_RESTORED,
                        AlertSeverity.INFO,
                        "Network Restored",
                        "Internet connectivity resumed. Syncing pending logs."
                    )
                    syncPendingData()
                    refreshThisDeviceAndPush(captureLocation = false)
                }
            }
        }

        override fun onLost(network: Network) {
            val stillOnline = GeoAndSystemUtils.isOnline(appContext)
            if (!stillOnline && _isOnline.value) {
                _isOnline.value = false
                viewModelScope.launch {
                    logAlertInternal(
                        AlertType.NETWORK_LOST,
                        AlertSeverity.WARNING,
                        "Network Disconnected",
                        "Device switched to offline caching mode."
                    )
                }
            }
        }
    }

    init {
        registerNetworkCallback()
        observeCompass()
        observeIncomingCommands()
        viewModelScope.launch {
            pruneOldHistory()
            checkSimChange(manualFeedback = false)
            refreshThisDeviceAndPush(captureLocation = GeoAndSystemUtils.hasLocationPermission(appContext))
            syncPendingData()
        }
    }

    private fun registerNetworkCallback() {
        try {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(req, networkCallback)
        } catch (_: Exception) {
        }
    }

    private fun observeCompass() {
        viewModelScope.launch {
            GeoAndSystemUtils.observeAzimuthDegrees(appContext)
                .catch { }
                .collect { deg -> _azimuth.value = deg }
        }
    }

    private fun observeIncomingCommands() {
        viewModelScope.launch {
            firestoreRepo.observePendingCommands(myDeviceId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                }
                .collect { cmds ->
                    cmds.forEach { cmd ->
                        if (cmd.id.isNotBlank() && processedCommandIds.add(cmd.id)) {
                            handleRemoteCommand(cmd.id, cmd.type, cmd.payload, cmd.durationSeconds)
                        }
                    }
                }
        }
    }

    private suspend fun handleRemoteCommand(
        commandId: String,
        typeRaw: String,
        payload: String?,
        durationSeconds: Int
    ) {
        val type = enumValues<CommandType>().firstOrNull { it.name == typeRaw } ?: return
        val currentPrefs = prefs.value
        val success = when (type) {
            CommandType.RING_START -> {
                val msg = payload?.takeIf { it.isNotBlank() } ?: currentPrefs.defaultRecoveryMessage
                RecoveryAlarmActivity.launch(
                    context = appContext,
                    message = msg,
                    phone = currentPrefs.emergencyPhone,
                    durationSec = durationSeconds.coerceIn(10, 300),
                    startSound = true
                )
                firestoreRepo.updateDeviceRingState(myDeviceId, true)
                logAlertInternal(
                    AlertType.REMOTE_RING,
                    AlertSeverity.WARNING,
                    "Remote Ring Triggered",
                    "Alarm activated for ${durationSeconds}s."
                )
                true
            }
            CommandType.RING_STOP -> {
                AlarmController.stopAlarm(appContext)
                firestoreRepo.updateDeviceRingState(myDeviceId, false)
                true
            }
            CommandType.SET_RECOVERY_MESSAGE -> {
                if (!payload.isNullOrBlank()) {
                    prefsRepo.saveRecoveryMessage(payload)
                    refreshThisDeviceAndPush(captureLocation = false)
                }
                true
            }
            CommandType.REQUEST_LOCATION_PING -> {
                refreshThisDeviceAndPush(captureLocation = true)
                true
            }
            CommandType.LOCK_DEVICE_PROMPT -> {
                GeoAndSystemUtils.requestLockNowIfAdmin(appContext)
            }
        }
        firestoreRepo.markCommandStatus(
            commandId,
            if (success) CommandStatus.EXECUTED else CommandStatus.FAILED
        )
    }

    fun selectDevice(deviceId: String) {
        _selectedDeviceId.value = deviceId
    }

    fun refreshHardwareSnapshot() {
        _hardware.value = GeoAndSystemUtils.collectHardwareSnapshot(appContext)
        _isOnline.value = GeoAndSystemUtils.isOnline(appContext)
    }

    fun refreshThisDeviceAndPush(captureLocation: Boolean = true) {
        viewModelScope.launch {
            _isRefreshingGps.value = true
            try {
                val snap = GeoAndSystemUtils.collectHardwareSnapshot(appContext)
                _hardware.value = snap
                _isOnline.value = snap.online
                val currentPrefs = prefs.value

                val loc = if (captureLocation && GeoAndSystemUtils.hasLocationPermission(appContext)) {
                    GeoAndSystemUtils.getBestLocation(appContext, currentPrefs.highAccuracyGps)
                } else null

                val lat = loc?.latitude ?: cachedDevices.value.firstOrNull { it.deviceId == myDeviceId }?.latitude ?: 0.0
                val lng = loc?.longitude ?: cachedDevices.value.firstOrNull { it.deviceId == myDeviceId }?.longitude ?: 0.0
                val acc = loc?.accuracy?.toDouble() ?: 0.0
                val speed = loc?.speed?.toDouble() ?: 0.0
                val address = if (lat != 0.0 && lng != 0.0) {
                    withContext(Dispatchers.IO) {
                        GeoAndSystemUtils.resolveAddressHint(appContext, lat, lng)
                    }
                } else null

                if (loc != null) {
                    val now = System.currentTimeMillis()
                    val pointId = "loc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    val src = if (snap.online) LocationSource.GPS.name else LocationSource.OFFLINE_CACHE.name
                    localDb.locationDao().insert(
                        LocalLocationEntity(
                            id = pointId,
                            deviceId = myDeviceId,
                            latitude = lat,
                            longitude = lng,
                            accuracyMeters = acc,
                            speedMps = speed,
                            source = src,
                            recordedAtMillis = now,
                            synced = false
                        )
                    )
                    pruneOldHistory()
                    checkSafeZones(lat, lng)
                    if (snap.online && currentPrefs.autoSyncEnabled) {
                        val res = firestoreRepo.pushLocationPoint(
                            pointId,
                            LocationPoint(
                                userId = userId,
                                deviceId = myDeviceId,
                                latitude = lat,
                                longitude = lng,
                                accuracyMeters = acc,
                                speedMps = speed,
                                source = src,
                                recordedAtMillis = now
                            )
                        )
                        if (res.isSuccess) localDb.locationDao().markSynced(pointId)
                    }
                }

                if (snap.batteryPercent in 1..15 && !snap.charging && !lowBatteryLoggedThisSession) {
                    lowBatteryLoggedThisSession = true
                    logAlertInternal(
                        AlertType.LOW_BATTERY,
                        AlertSeverity.WARNING,
                        "Low Battery Warning",
                        "${snap.displayName} battery dropped to ${snap.batteryPercent}%."
                    )
                }

                val record = DeviceRecord(
                    userId = userId,
                    name = snap.displayName,
                    model = snap.model,
                    manufacturer = snap.manufacturer,
                    androidVersion = snap.androidVersion,
                    sdkInt = snap.sdkInt,
                    online = snap.online,
                    latitude = lat,
                    longitude = lng,
                    accuracyMeters = acc,
                    speedMps = speed,
                    addressHint = address,
                    batteryPercent = snap.batteryPercent,
                    charging = snap.charging,
                    networkType = snap.networkType,
                    wifiSsidHint = snap.wifiHint,
                    simCount = snap.simCount,
                    simSummary = snap.simSummary,
                    imeiNote = snap.imeiNote,
                    ringActive = AlarmController.isRinging.value,
                    recoveryMessage = currentPrefs.defaultRecoveryMessage
                )

                localDb.deviceCacheDao().upsertAll(
                    listOf(
                        CachedDeviceEntity(
                            deviceId = myDeviceId,
                            name = record.name,
                            model = record.model,
                            manufacturer = record.manufacturer,
                            androidVersion = record.androidVersion,
                            sdkInt = record.sdkInt,
                            online = record.online,
                            latitude = record.latitude,
                            longitude = record.longitude,
                            accuracyMeters = record.accuracyMeters,
                            speedMps = record.speedMps,
                            batteryPercent = record.batteryPercent,
                            charging = record.charging,
                            networkType = record.networkType,
                            simCount = record.simCount,
                            simSummary = record.simSummary ?: "",
                            ringActive = record.ringActive,
                            recoveryMessage = record.recoveryMessage ?: "",
                            lastSeenMillis = System.currentTimeMillis()
                        )
                    )
                )

                if (snap.online) {
                    firestoreRepo.upsertDevice(myDeviceId, record)
                }
            } finally {
                _isRefreshingGps.value = false
            }
        }
    }

    private suspend fun checkSafeZones(lat: Double, lng: Double) {
        if (lat == 0.0 && lng == 0.0) return
        val zones = safeZones.value.filter { it.active }
        zones.forEach { zone ->
            val dist = GeoAndSystemUtils.haversineMeters(lat, lng, zone.latitude, zone.longitude)
            if (dist > zone.radiusMeters * 1.5) {
                logAlertInternal(
                    AlertType.GEOFENCE_EXIT,
                    AlertSeverity.WARNING,
                    "Outside Safe Zone",
                    "${_hardware.value.displayName} is ${dist.toInt()}m from ${zone.label}."
                )
            }
        }
    }

    fun checkSimChange(manualFeedback: Boolean) {
        viewModelScope.launch {
            val snap = GeoAndSystemUtils.collectHardwareSnapshot(appContext)
            _hardware.value = snap
            if (!GeoAndSystemUtils.hasPhoneStatePermission(appContext)) {
                if (manualFeedback) _snackbar.emit("Grant Phone State permission first")
                return@launch
            }
            val currentPrefs = prefsRepo.prefsFlow.first()
            if (currentPrefs.baselineSimCount < 0) {
                prefsRepo.saveSimBaseline(snap.simCount, snap.simSummary)
                if (manualFeedback) _snackbar.emit("SIM baseline saved: ${snap.simCount} SIM")
            } else if (currentPrefs.baselineSimCount != snap.simCount ||
                currentPrefs.baselineSimSummary != snap.simSummary
            ) {
                logAlertInternal(
                    AlertType.SIM_CHANGE,
                    AlertSeverity.CRITICAL,
                    "SIM Change Detected",
                    "Changed from ${currentPrefs.baselineSimCount} (${currentPrefs.baselineSimSummary}) to ${snap.simCount} (${snap.simSummary})."
                )
                prefsRepo.saveSimBaseline(snap.simCount, snap.simSummary)
                if (manualFeedback) _snackbar.emit("SIM change alert logged!")
            } else if (manualFeedback) {
                _snackbar.emit("SIM unchanged (${snap.simCount} active)")
            }
        }
    }

    fun syncPendingData() {
        viewModelScope.launch {
            if (!GeoAndSystemUtils.isOnline(appContext)) return@launch
            val unsyncedLocs = localDb.locationDao().getUnsynced()
            for (loc in unsyncedLocs) {
                val res = firestoreRepo.pushLocationPoint(
                    loc.id,
                    LocationPoint(
                        userId = userId,
                        deviceId = loc.deviceId,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        accuracyMeters = loc.accuracyMeters,
                        speedMps = loc.speedMps,
                        source = loc.source,
                        recordedAtMillis = loc.recordedAtMillis
                    )
                )
                if (res.isSuccess) localDb.locationDao().markSynced(loc.id)
            }
            val unsyncedAlerts = localDb.alertDao().getUnsynced()
            for (a in unsyncedAlerts) {
                val res = firestoreRepo.pushAlert(
                    a.id,
                    SecurityAlert(
                        userId = userId,
                        deviceId = a.deviceId,
                        deviceName = a.deviceName,
                        type = a.type,
                        severity = a.severity,
                        title = a.title,
                        details = a.details,
                        acknowledged = a.acknowledged,
                        recordedAtMillis = a.recordedAtMillis
                    )
                )
                if (res.isSuccess) localDb.alertDao().markSynced(a.id)
            }
            pruneOldHistory()
        }
    }

    private suspend fun pruneOldHistory() {
        val hours = prefs.value.retentionHours.coerceAtLeast(1)
        val cutoff = System.currentTimeMillis() - hours * 3_600_000L
        localDb.locationDao().pruneOlderThan(cutoff)
    }

    private suspend fun logAlertInternal(
        type: AlertType,
        severity: AlertSeverity,
        title: String,
        details: String
    ) {
        val id = "alt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val snap = _hardware.value
        localDb.alertDao().insert(
            LocalAlertEntity(
                id = id,
                deviceId = myDeviceId,
                deviceName = snap.displayName,
                type = type.name,
                severity = severity.name,
                title = title,
                details = details,
                acknowledged = false,
                recordedAtMillis = now,
                synced = false
            )
        )
        if (GeoAndSystemUtils.isOnline(appContext)) {
            val res = firestoreRepo.pushAlert(
                id,
                SecurityAlert(
                    userId = userId,
                    deviceId = myDeviceId,
                    deviceName = snap.displayName,
                    type = type.name,
                    severity = severity.name,
                    title = title,
                    details = details,
                    acknowledged = false,
                    recordedAtMillis = now
                )
            )
            if (res.isSuccess) localDb.alertDao().markSynced(id)
        }
    }

    fun triggerRing(targetDeviceId: String, start: Boolean, durationSeconds: Int = 45, message: String? = null) {
        viewModelScope.launch {
            val msg = message?.takeIf { it.isNotBlank() } ?: prefs.value.defaultRecoveryMessage
            if (targetDeviceId == myDeviceId) {
                if (start) {
                    RecoveryAlarmActivity.launch(
                        context = appContext,
                        message = msg,
                        phone = prefs.value.emergencyPhone,
                        durationSec = durationSeconds,
                        startSound = true
                    )
                    logAlertInternal(AlertType.REMOTE_RING, AlertSeverity.WARNING, "Test Alarm Activated", "Local alarm rung for ${durationSeconds}s.")
                } else {
                    AlarmController.stopAlarm(appContext)
                }
                firestoreRepo.updateDeviceRingState(myDeviceId, start)
            } else {
                val res = firestoreRepo.sendCommand(
                    targetDeviceId = targetDeviceId,
                    senderDeviceId = myDeviceId,
                    type = if (start) CommandType.RING_START.name else CommandType.RING_STOP.name,
                    payload = if (start) msg else null,
                    durationSeconds = if (start) durationSeconds else 0
                )
                if (res.isSuccess) {
                    firestoreRepo.updateDeviceRingState(targetDeviceId, start)
                    _snackbar.emit(if (start) "Ring command sent" else "Stop ring sent")
                } else {
                    _snackbar.emit(res.exceptionOrNull()?.message ?: "Failed to send command")
                }
            }
        }
    }

    fun sendRecoveryMessage(targetDeviceId: String, message: String) {
        viewModelScope.launch {
            if (targetDeviceId == myDeviceId) {
                prefsRepo.saveRecoveryMessage(message)
                refreshThisDeviceAndPush(captureLocation = false)
                RecoveryAlarmActivity.launch(
                    context = appContext,
                    message = message,
                    phone = prefs.value.emergencyPhone,
                    startSound = false
                )
            } else {
                val res = firestoreRepo.sendCommand(
                    targetDeviceId = targetDeviceId,
                    senderDeviceId = myDeviceId,
                    type = CommandType.SET_RECOVERY_MESSAGE.name,
                    payload = message,
                    durationSeconds = 0
                )
                _snackbar.emit(
                    if (res.isSuccess) "Recovery message queued"
                    else res.exceptionOrNull()?.message ?: "Failed to send message"
                )
            }
        }
    }

    fun sendLocationPing(targetDeviceId: String) {
        viewModelScope.launch {
            if (targetDeviceId == myDeviceId) {
                refreshThisDeviceAndPush(captureLocation = true)
            } else {
                val res = firestoreRepo.sendCommand(
                    targetDeviceId = targetDeviceId,
                    senderDeviceId = myDeviceId,
                    type = CommandType.REQUEST_LOCATION_PING.name,
                    durationSeconds = 0
                )
                _snackbar.emit(
                    if (res.isSuccess) "Location ping requested"
                    else res.exceptionOrNull()?.message ?: "Failed to ping"
                )
            }
        }
    }

    fun sendLockCommand(targetDeviceId: String) {
        viewModelScope.launch {
            if (targetDeviceId == myDeviceId) {
                val locked = GeoAndSystemUtils.requestLockNowIfAdmin(appContext)
                if (!locked) _snackbar.emit("Enable Device Admin in Settings to lock screen")
            } else {
                val res = firestoreRepo.sendCommand(
                    targetDeviceId = targetDeviceId,
                    senderDeviceId = myDeviceId,
                    type = CommandType.LOCK_DEVICE_PROMPT.name,
                    durationSeconds = 0
                )
                _snackbar.emit(
                    if (res.isSuccess) "Lock prompt sent"
                    else res.exceptionOrNull()?.message ?: "Failed to send lock prompt"
                )
            }
        }
    }

    fun removeDevice(deviceId: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteDevice(deviceId)
            localDb.deviceCacheDao().deleteById(deviceId)
            if (res.isSuccess) {
                if (_selectedDeviceId.value == deviceId) _selectedDeviceId.value = myDeviceId
                _snackbar.emit("Device removed")
            } else {
                _snackbar.emit(res.exceptionOrNull()?.message ?: "Failed to remove device")
            }
        }
    }

    fun addSafeZone(label: String, lat: Double, lng: Double, radiusMeters: Int) {
        viewModelScope.launch {
            val id = "zn_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val res = firestoreRepo.saveSafeZone(
                id,
                SafeZone(
                    userId = userId,
                    label = label.ifBlank { "Safe Zone" },
                    latitude = lat,
                    longitude = lng,
                    radiusMeters = radiusMeters.coerceIn(50, 10000),
                    active = true
                )
            )
            _snackbar.emit(
                if (res.isSuccess) "Safe zone saved"
                else res.exceptionOrNull()?.message ?: "Failed to save zone"
            )
        }
    }

    fun deleteSafeZone(zoneId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSafeZone(zoneId)
        }
    }

    fun acknowledgeAlert(alertId: String) {
        viewModelScope.launch {
            localDb.alertDao().markAcknowledged(alertId)
            firestoreRepo.acknowledgeAlert(alertId)
        }
    }

    fun logSosEvent() {
        viewModelScope.launch {
            val dev = cachedDevices.value.firstOrNull { it.deviceId == myDeviceId }
            logAlertInternal(
                AlertType.SOS_TRIGGERED,
                AlertSeverity.CRITICAL,
                "Emergency SOS Triggered",
                "SOS dialer opened from ${dev?.name ?: _hardware.value.displayName}."
            )
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(lang) }
    }

    fun setRetentionHours(hours: Int) {
        viewModelScope.launch {
            prefsRepo.setRetentionHours(hours)
            pruneOldHistory()
        }
    }

    fun setTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setTrackingEnabled(enabled)
            if (enabled) TrackingForegroundService.start(appContext)
            else TrackingForegroundService.stop(appContext)
        }
    }

    fun setHighAccuracy(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setHighAccuracy(enabled) }
    }

    fun setAutoSync(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoSync(enabled) }
    }

    fun setIntervalSeconds(seconds: Int) {
        viewModelScope.launch { prefsRepo.setIntervalSeconds(seconds) }
    }

    fun saveEmergencyContact(name: String, phone: String) {
        viewModelScope.launch {
            prefsRepo.saveEmergencyContact(name, phone)
            _snackbar.emit("Emergency contact saved")
        }
    }

    fun setAppPin(enabled: Boolean, rawPin: String? = null) {
        viewModelScope.launch {
            val hash = rawPin?.takeIf { it.length == 4 }?.let { GeoAndSystemUtils.hashPin(it) }
            prefsRepo.setAppLock(enabled, hash)
            _snackbar.emit(if (enabled) "App PIN lock enabled" else "App PIN lock disabled")
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            localDb.locationDao().clearAll()
            localDb.alertDao().clearAll()
            _snackbar.emit("Local cache cleared")
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }
}
