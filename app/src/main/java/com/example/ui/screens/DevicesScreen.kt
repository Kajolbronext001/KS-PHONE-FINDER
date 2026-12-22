package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DeviceRecord
import com.example.data.model.UiState
import com.example.localization.LocalStrings
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.RadarCyan
import com.example.util.GeoAndSystemUtils
import com.example.viewmodel.KsTrackViewModel

@Composable
fun DevicesScreen(
    viewModel: KsTrackViewModel,
    onOpenDeviceDetail: (String) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val hardware by viewModel.hardware.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val cloudDevices = (devicesState as? UiState.Success)?.data ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.navDevices,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                label = { Text(strings.linkedDevicesTab) },
                modifier = Modifier.testTag("tab_linked_devices")
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = { Text(strings.thisDeviceTab) },
                modifier = Modifier.testTag("tab_this_device")
            )
        }

        if (selectedTab == 0) {
            if (cloudDevices.size <= 1) {
                GlassCard {
                    Image(
                        painter = painterResource(id = R.drawable.img_device_link),
                        contentDescription = strings.singleDeviceHintTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.singleDeviceHintTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = RadarCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.singleDeviceHintBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            cloudDevices.forEach { dev ->
                val isSelf = dev.id == viewModel.myDeviceId
                GlassCard(
                    modifier = Modifier.clickable { onOpenDeviceDetail(dev.id) },
                    borderColor = if (dev.ringActive) CrimsonAlert else GlassBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Smartphone,
                                contentDescription = null,
                                tint = if (dev.online) RadarCyan else AmberWarning,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = dev.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${dev.manufacturer} • Android ${dev.androidVersion}${if (isSelf) " • ${strings.thisDeviceBadge}" else ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = if (dev.online) strings.onlineLabel else strings.offlineLabel,
                            color = if (dev.online) EmeraldShield else AmberWarning
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${strings.batteryLabel}: ${dev.batteryPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${strings.networkLabel}: ${dev.networkType}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${strings.simLabel}: ${dev.simCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = RadarCyan
                        )
                    }
                }
            }
        } else {
            GlassCard {
                Text(
                    text = strings.deviceInfoHeader,
                    style = MaterialTheme.typography.titleMedium,
                    color = RadarCyan
                )
                Spacer(modifier = Modifier.height(12.dp))
                InfoRow(strings.modelLabel, hardware.model)
                InfoRow(strings.manufacturerLabel, hardware.manufacturer)
                InfoRow(strings.androidVersionLabel, "${hardware.androidVersion} (API ${hardware.sdkInt})")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.deviceIdLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            hardware.deviceId,
                            style = MaterialTheme.typography.labelLarge,
                            color = RadarCyan
                        )
                    }
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(hardware.deviceId)) },
                        modifier = Modifier.testTag("copy_device_id_button")
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = strings.copyIdSuccess,
                            tint = RadarCyan
                        )
                    }
                }
                InfoRow(strings.imeiStatusLabel, hardware.imeiNote)
                InfoRow(strings.simStatusLabel, "${hardware.simCount} • ${hardware.simSummary}")
                InfoRow(strings.batteryLabel, "${hardware.batteryPercent}%${if (hardware.charging) " (${strings.chargingLabel})" else ""}")
                InfoRow(strings.networkLabel, hardware.networkType)
                InfoRow(strings.wifiHintLabel, hardware.wifiHint)
                InfoRow(
                    strings.sensorsLabel,
                    "Motion: ${if (hardware.hasMotionSensor) "OK" else "N/A"} • Compass: ${if (hardware.hasCompassSensor) "OK" else "N/A"}"
                )
                InfoRow(
                    strings.deviceAdminLabel,
                    if (GeoAndSystemUtils.isDeviceAdminActive(context)) strings.activeLabel else strings.statusPermissionNeeded
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun DeviceDetailScreen(
    deviceId: String,
    viewModel: KsTrackViewModel,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val devicesState by viewModel.devicesState.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()

    val dev = (devicesState as? UiState.Success)?.data?.firstOrNull { it.id == deviceId }
    var durationSec by remember { mutableFloatStateOf(45f) }
    var message by remember(dev?.recoveryMessage) {
        mutableStateOf(dev?.recoveryMessage?.takeIf { it.isNotBlank() } ?: prefs.defaultRecoveryMessage)
    }
    var confirmRemove by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("device_detail_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
            }
            Text(
                text = dev?.name ?: strings.remoteControlsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (dev != null) {
            GlassCard {
                InfoRow(strings.modelLabel, "${dev.manufacturer} ${dev.model}")
                InfoRow(strings.androidVersionLabel, dev.androidVersion)
                InfoRow(strings.batteryLabel, "${dev.batteryPercent}%")
                InfoRow(strings.networkLabel, dev.networkType)
                InfoRow(strings.simStatusLabel, "${dev.simCount} • ${dev.simSummary ?: "-"}")
                InfoRow(strings.imeiStatusLabel, dev.imeiNote ?: "Restricted on Android 10+")
                if (dev.latitude != 0.0 || dev.longitude != 0.0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            GeoAndSystemUtils.openGoogleMaps(context, dev.latitude, dev.longitude, dev.name)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.quickNavigate)
                    }
                }
            }

            GlassCard(borderColor = CrimsonAlert.copy(alpha = 0.5f)) {
                Text(
                    text = strings.remoteControlsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = RadarCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${strings.alarmDurationLabel}: ${durationSec.toInt()} ${strings.secondsUnit}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = durationSec,
                    onValueChange = { durationSec = it },
                    valueRange = 15f..180f
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.triggerRing(dev.id, !dev.ringActive, durationSec.toInt(), message)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("detail_ring_toggle_button")
                ) {
                    Icon(
                        if (dev.ringActive) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (dev.ringActive) strings.quickStopRing else strings.quickRing)
                }

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(280) },
                    label = { Text(strings.recoveryMessageLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.sendRecoveryMessage(dev.id, message) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("detail_send_recovery_button")
                ) {
                    Text(strings.saveMessage)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendLockCommand(dev.id) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.lockPromptAction)
                    }
                    if (dev.id != viewModel.myDeviceId) {
                        OutlinedButton(
                            onClick = { confirmRemove = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.removeDeviceAction, color = CrimsonAlert)
                        }
                    }
                }
            }
        }
    }

    if (confirmRemove && dev != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(strings.removeDeviceAction) },
            text = { Text(strings.removeDeviceConfirm) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    viewModel.removeDevice(dev.id)
                    onBack()
                }) {
                    Text(strings.confirm, color = CrimsonAlert)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}
