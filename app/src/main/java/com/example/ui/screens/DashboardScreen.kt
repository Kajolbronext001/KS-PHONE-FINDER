package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DeviceRecord
import com.example.data.model.UiState
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.GlassCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LiveRadarMapCanvas
import com.example.ui.components.StatusPill
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.RadarCyan
import com.example.util.GeoAndSystemUtils
import com.example.viewmodel.KsTrackViewModel
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: KsTrackViewModel,
    onRequestLocationPermission: () -> Unit,
    onOpenDeviceDetail: (String) -> Unit
) {
    val strings = LocalStrings.current
    val currentLang = LocalLanguage.current
    val context = LocalContext.current

    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val cached by viewModel.cachedDevices.collectAsStateWithLifecycle()
    val hardware by viewModel.hardware.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val azimuth by viewModel.azimuth.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedDeviceId.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshingGps.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()

    val cloudDevices = (devicesState as? UiState.Success)?.data ?: emptyList()
    val devices = cloudDevices.ifEmpty {
        cached.map {
            DeviceRecord(
                id = it.deviceId,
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
                simSummary = it.simSummary,
                ringActive = it.ringActive,
                recoveryMessage = it.recoveryMessage
            )
        }
    }.ifEmpty {
        listOf(
            DeviceRecord(
                id = viewModel.myDeviceId,
                name = hardware.displayName,
                model = hardware.model,
                manufacturer = hardware.manufacturer,
                androidVersion = hardware.androidVersion,
                sdkInt = hardware.sdkInt,
                online = hardware.online,
                batteryPercent = hardware.batteryPercent,
                charging = hardware.charging,
                networkType = hardware.networkType,
                simCount = hardware.simCount,
                simSummary = hardware.simSummary
            )
        )
    }

    val host = devices.firstOrNull { it.id == viewModel.myDeviceId } ?: devices.first()
    val selected = devices.firstOrNull { it.id == selectedId } ?: host
    val hasBothCoords = (host.latitude != 0.0 || host.longitude != 0.0) &&
        (selected.latitude != 0.0 || selected.longitude != 0.0) && selected.id != host.id
    val distanceMeters = if (hasBothCoords) {
        GeoAndSystemUtils.haversineMeters(host.latitude, host.longitude, selected.latitude, selected.longitude)
    } else 0.0
    val bearingDeg = if (hasBothCoords) {
        GeoAndSystemUtils.bearingDegrees(host.latitude, host.longitude, selected.latitude, selected.longitude)
    } else azimuth.toDouble()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = if (isOnline) strings.onlineLabel else strings.offlineLabel,
                        color = if (isOnline) EmeraldShield else AmberWarning
                    )
                    Text(
                        text = "${devices.size} ${strings.connectedCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LanguageTogglePill(
                current = currentLang,
                onToggle = { viewModel.setLanguage(it) }
            )
        }

        if (pendingCount > 0 && isOnline) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AmberWarning.copy(alpha = 0.14f))
                    .border(1.dp, AmberWarning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .clickable { viewModel.syncPendingData() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$pendingCount ${strings.pendingSyncLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberWarning
                )
                Text(
                    text = strings.syncNow,
                    style = MaterialTheme.typography.labelLarge,
                    color = RadarCyan
                )
            }
        }

        // Interactive Live Radar Map Canvas
        Box(modifier = Modifier.fillMaxWidth()) {
            LiveRadarMapCanvas(
                devices = devices,
                myDeviceId = viewModel.myDeviceId,
                selectedDeviceId = selected.id,
                azimuthDegrees = azimuth,
                onSelectDevice = { viewModel.selectDevice(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .testTag("live_radar_canvas")
            )

            // Live Distance & Direction Overlay Chip (Top Left)
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Explore,
                        contentDescription = null,
                        tint = RadarCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasBothCoords) {
                            "${GeoAndSystemUtils.formatDistance(distanceMeters, strings.metersUnit, strings.kmUnit)} • ${GeoAndSystemUtils.cardinalDirection(bearingDeg)}"
                        } else {
                            "${GeoAndSystemUtils.cardinalDirection(azimuth.toDouble())} ${azimuth.toInt()}°"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = RadarCyan
                    )
                }
                val coordText = if (selected.latitude != 0.0 || selected.longitude != 0.0) {
                    String.format(Locale.US, "%.4f, %.4f", selected.latitude, selected.longitude)
                } else strings.noLocationYet
                Text(
                    text = coordText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Refresh GPS Pill (Bottom Right)
            Surface(
                shape = RoundedCornerShape(50),
                color = RadarCyan,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .height(48.dp)
                    .clickable {
                        if (GeoAndSystemUtils.hasLocationPermission(context)) {
                            viewModel.refreshThisDeviceAndPush(captureLocation = true)
                        } else {
                            onRequestLocationPermission()
                        }
                    }
                    .testTag("radar_refresh_gps_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (refreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            Icons.Default.MyLocation,
                            contentDescription = strings.updateMyLocation,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.quickPing,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // Device Switcher Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            devices.forEach { dev ->
                val isSel = dev.id == selected.id
                val isSelf = dev.id == viewModel.myDeviceId
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSel) RadarCyan.copy(alpha = 0.18f) else GlassCardBase.copy(alpha = 0.72f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isSel) RadarCyan else GlassBorder
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { viewModel.selectDevice(dev.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Smartphone,
                            contentDescription = null,
                            tint = if (dev.online) EmeraldShield else AmberWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSelf) "${dev.name} • ${strings.thisDeviceBadge}" else dev.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSel) RadarCyan else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Selected Device Telemetry Card
        GlassCard(
            borderColor = if (selected.ringActive) CrimsonAlert else GlassBorder
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.lastSeenLabel}: ${
                            formatRelativeTime(
                                selected.lastSeenAt?.toDate()?.time ?: System.currentTimeMillis(),
                                strings.justNow,
                                strings.minAgo,
                                strings.hrAgo
                            )
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    label = if (selected.online) strings.onlineLabel else strings.offlineLabel,
                    color = if (selected.online) EmeraldShield else AmberWarning
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniMetric(
                    icon = if (selected.charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                    label = strings.batteryLabel,
                    value = "${selected.batteryPercent}%",
                    color = when {
                        selected.batteryPercent <= 15 -> CrimsonAlert
                        selected.charging -> EmeraldShield
                        else -> RadarCyan
                    },
                    modifier = Modifier.weight(1f)
                )
                MiniMetric(
                    icon = Icons.Default.Wifi,
                    label = strings.networkLabel,
                    value = selected.networkType.ifBlank { strings.offlineLabel },
                    color = if (selected.online) EmeraldShield else AmberWarning,
                    modifier = Modifier.weight(1f)
                )
                MiniMetric(
                    icon = Icons.Default.SimCard,
                    label = strings.simLabel,
                    value = "${selected.simCount}",
                    color = RadarCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = if (selected.ringActive) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive,
                    label = if (selected.ringActive) strings.quickStopRing else strings.quickRing,
                    accent = CrimsonAlert,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_ring_button"),
                    onClick = { viewModel.triggerRing(selected.id, !selected.ringActive) }
                )
                QuickActionTile(
                    icon = Icons.Default.OpenInNew,
                    label = strings.quickNavigate,
                    accent = RadarCyan,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_maps_button"),
                    onClick = {
                        if (selected.latitude != 0.0 || selected.longitude != 0.0) {
                            GeoAndSystemUtils.openGoogleMaps(
                                context,
                                selected.latitude,
                                selected.longitude,
                                selected.name
                            )
                        } else {
                            onRequestLocationPermission()
                        }
                    }
                )
                QuickActionTile(
                    icon = Icons.Default.Call,
                    label = strings.quickCall,
                    accent = EmeraldShield,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_call_button"),
                    onClick = {
                        GeoAndSystemUtils.openDialer(context, prefs.emergencyPhone)
                    }
                )
                QuickActionTile(
                    icon = Icons.Default.Security,
                    label = strings.quickRecovery,
                    accent = AmberWarning,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_recovery_button"),
                    onClick = { onOpenDeviceDetail(selected.id) }
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun MiniMetric(
    icon: ImageVector,
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
