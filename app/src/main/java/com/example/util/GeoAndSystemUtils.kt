package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.view.Display
import android.view.Surface
import androidx.core.content.ContextCompat
import com.example.data.model.DeviceHardwareSnapshot
import com.example.service.KsDeviceAdminReceiver
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeoAndSystemUtils {

    fun getDeviceId(context: Context): String {
        val raw = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: Exception) {
            null
        } ?: "${Build.MANUFACTURER}-${Build.MODEL}"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }.take(16)
        return "ks_$hex"
    }

    fun hashPin(pin: String): String {
        val salted = "KS_PHONE_TRACK_V1:$pin"
        return MessageDigest.getInstance("SHA-256")
            .digest(salted.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaLon = Math.toRadians(lon2 - lon1)
        val y = sin(deltaLon) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun cardinalDirection(degrees: Double): String {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((degrees + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
        return dirs[idx]
    }

    fun formatDistance(meters: Double, mUnit: String, kmUnit: String): String {
        return if (meters >= 1000.0) {
            String.format(Locale.US, "%.2f %s", meters / 1000.0, kmUnit)
        } else {
            String.format(Locale.US, "%.0f %s", meters, mUnit)
        }
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    fun hasBgLocationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        } else hasLocationPermission(context)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun hasPhoneStatePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun hasMotionPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
        return dpm.isAdminActive(ComponentName(context, KsDeviceAdminReceiver::class.java))
    }

    fun requestLockNowIfAdmin(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
        val component = ComponentName(context, KsDeviceAdminReceiver::class.java)
        return if (dpm.isAdminActive(component)) {
            try {
                dpm.lockNow()
                true
            } catch (_: Exception) {
                false
            }
        } else false
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun readNetworkType(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Offline"
        val network = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth"
            else -> "Online"
        }
    }

    fun collectHardwareSnapshot(context: Context): DeviceHardwareSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val online = isOnline(context)
        val networkType = readNetworkType(context)
        val wifiHint = if (networkType == "Wi-Fi") "Wi-Fi Connected" else "No Wi-Fi"

        val (simCount, simSummary) = readSimInfo(context)
        val imeiNote = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Restricted by Android ${Build.VERSION.RELEASE} (use KS Device ID)"
        } else {
            "Limited to privileged phone apps"
        }

        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val hasMotion = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasCompass = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null ||
            (sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null && hasMotion)

        val niceModel = Build.MODEL.ifBlank { "Android Phone" }
        val niceMfg = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }.ifBlank { "Android" }

        return DeviceHardwareSnapshot(
            deviceId = getDeviceId(context),
            displayName = if (niceModel.startsWith(niceMfg, ignoreCase = true)) niceModel else "$niceMfg $niceModel",
            model = niceModel,
            manufacturer = niceMfg,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            batteryPercent = pct,
            charging = charging,
            online = online,
            networkType = networkType,
            wifiHint = wifiHint,
            simCount = simCount,
            simSummary = simSummary,
            imeiNote = imeiNote,
            hasMotionSensor = hasMotion,
            hasCompassSensor = hasCompass
        )
    }

    @SuppressLint("MissingPermission")
    fun readSimInfo(context: Context): Pair<Int, String> {
        if (!hasPhoneStatePermission(context)) {
            return 0 to "Grant Phone State to inspect SIM slots"
        }
        return try {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val active = sm?.activeSubscriptionInfoList
            if (!active.isNullOrEmpty()) {
                val names = active.mapIndexed { idx, info ->
                    val carrier = info.carrierName?.toString()?.takeIf { it.isNotBlank() } ?: "SIM ${idx + 1}"
                    "Slot ${info.simSlotIndex + 1}: $carrier"
                }.joinToString(" • ")
                active.size.coerceIn(0, 4) to names
            } else {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                val state = tm?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
                if (state == TelephonyManager.SIM_STATE_READY) {
                    1 to (tm?.networkOperatorName?.takeIf { it.isNotBlank() } ?: "SIM Ready")
                } else {
                    0 to "No Active SIM"
                }
            }
        } catch (_: SecurityException) {
            0 to "SIM permission denied"
        } catch (_: Exception) {
            0 to "SIM status unavailable"
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getBestLocation(context: Context, highAccuracy: Boolean): Location? {
        if (!hasLocationPermission(context)) return null
        return try {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            val priority = if (highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
            val cts = CancellationTokenSource()
            fused.getCurrentLocation(priority, cts.token).await()
                ?: fused.lastLocation.await()
                ?: fallbackLocationManager(context)
        } catch (_: Exception) {
            fallbackLocationManager(context)
        }
    }

    @SuppressLint("MissingPermission")
    private fun fallbackLocationManager(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = lm.getProviders(true)
        var best: Location? = null
        for (p in providers) {
            val loc = try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } ?: continue
            if (best == null || loc.accuracy < best.accuracy) best = loc
        }
        return best
    }

    @Suppress("DEPRECATION")
    fun resolveAddressHint(context: Context, lat: Double, lng: Double): String? {
        if (lat == 0.0 && lng == 0.0) return null
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val results = geocoder.getFromLocation(lat, lng, 1)
            val addr = results?.firstOrNull() ?: return null
            listOfNotNull(addr.subLocality, addr.locality, addr.countryName)
                .distinct()
                .joinToString(", ")
                .take(160)
                .ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    fun observeAzimuthDegrees(context: Context): Flow<Float> = callbackFlow {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sm == null || rotationSensor == null) {
            trySend(0f)
            close()
            return@callbackFlow
        }
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val (axisX, axisY) = when (rotation) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
                SensorManager.getOrientation(remappedMatrix, orientation)
                val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                trySend(deg)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose { sm.unregisterListener(listener) }
    }

    fun openGoogleMaps(context: Context, lat: Double, lng: Double, label: String) {
        val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            val web = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://maps.google.com/?q=$lat,$lng")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(web)
        }
    }

    fun openDialer(context: Context, phone: String) {
        val clean = phone.trim()
        val uri = if (clean.isNotBlank()) Uri.parse("tel:$clean") else Uri.parse("tel:")
        context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openSmsLocation(context: Context, phone: String, message: String) {
        val uri = Uri.parse("smsto:${phone.trim()}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shareText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Location").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openHotspotSettings(context: Context) {
        val candidates = listOf(
            Intent("android.settings.TETHER_SETTINGS"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (i in candidates) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (i.resolveActivity(context.packageManager) != null) {
                context.startActivity(i)
                return
            }
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openDeviceAdminActivation(context: Context) {
        val component = ComponentName(context, KsDeviceAdminReceiver::class.java)
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Optional anti-theft protection for failed unlock alerts and standard remote lock."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
