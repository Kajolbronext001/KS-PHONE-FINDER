package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CompatibilityItem
import com.example.data.model.CompatibilityState
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.ui.components.GlassCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.RadarCyan
import com.example.util.GeoAndSystemUtils
import com.example.viewmodel.KsTrackViewModel

@Composable
fun SettingsAndCompatScreen(
    viewModel: KsTrackViewModel,
    onRequestLocationPermission: () -> Unit,
    onRequestBgLocationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestMotionPermission: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current
    val currentLang = LocalLanguage.current
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()

    var showPinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }

    val locOk = GeoAndSystemUtils.hasLocationPermission(context)
    val bgOk = GeoAndSystemUtils.hasBgLocationPermission(context)
    val notifOk = GeoAndSystemUtils.hasNotificationPermission(context)
    val phoneOk = GeoAndSystemUtils.hasPhoneStatePermission(context)
    val btOk = GeoAndSystemUtils.hasBluetoothPermission(context)
    val motionOk = GeoAndSystemUtils.hasMotionPermission(context)
    val batteryOptOk = GeoAndSystemUtils.isBatteryOptimizationIgnored(context)
    val adminOk = GeoAndSystemUtils.isDeviceAdminActive(context)

    val permissionsList = listOf(
        CompatibilityItem(
            id = "perm_loc",
            title = strings.permLocationTitle,
            description = strings.permLocationDesc,
            state = if (locOk) CompatibilityState.SUPPORTED else CompatibilityState.PERMISSION_NEEDED,
            actionLabel = if (!locOk) strings.grantAction else null,
            onAction = onRequestLocationPermission
        ),
        CompatibilityItem(
            id = "perm_bg",
            title = strings.permBgLocationTitle,
            description = strings.permBgLocationDesc,
            state = if (bgOk) CompatibilityState.SUPPORTED else CompatibilityState.PERMISSION_NEEDED,
            actionLabel = if (!bgOk) strings.grantAction else null,
            onAction = if (locOk) onRequestBgLocationPermission else onRequestLocationPermission
        ),
        CompatibilityItem(
            id = "perm_notif",
            title = strings.permNotifTitle,
            description = strings.permNotifDesc,
            state = if (notifOk) CompatibilityState.SUPPORTED else CompatibilityState.PERMISSION_NEEDED,
            actionLabel = if (!notifOk) strings.grantAction else null,
            onAction = onRequestNotificationPermission
        ),
        CompatibilityItem(
            id = "perm_phone",
            title = strings.permPhoneTitle,
            description = strings.permPhoneDesc,
            state = if (phoneOk) CompatibilityState.SUPPORTED else CompatibilityState.PERMISSION_NEEDED,
            actionLabel = if (!phoneOk) strings.grantAction else null,
            onAction = onRequestPhonePermission
        ),
        CompatibilityItem(
            id = "perm_bt",
            title = strings.permBtTitle,
            description = strings.permBtDesc,
            state = if (btOk) CompatibilityState.SUPPORTED else CompatibilityState.PERMISSION_NEEDED,
            actionLabel = if (!btOk) strings.grantAction else null,
            onAction = onRequestBluetoothPermission
        ),
        CompatibilityItem(
            id = "perm_motion",
            title = strings.permMotionTitle,
            description = strings.permMotionDesc,
            state = if (motionOk) CompatibilityState.SUPPORTED else CompatibilityState.PERMISSION_NEEDED,
            actionLabel = if (!motionOk) strings.grantAction else null,
            onAction = onRequestMotionPermission
        ),
        CompatibilityItem(
            id = "perm_batt",
            title = strings.permBatteryOptTitle,
            description = strings.permBatteryOptDesc,
            state = if (batteryOptOk) CompatibilityState.SUPPORTED else CompatibilityState.LIMITED_BY_OS,
            actionLabel = strings.openSettingsAction,
            onAction = { GeoAndSystemUtils.openBatteryOptimizationSettings(context) }
        ),
        CompatibilityItem(
            id = "perm_admin",
            title = strings.permAdminTitle,
            description = strings.permAdminDesc,
            state = if (adminOk) CompatibilityState.SUPPORTED else CompatibilityState.PERMISSION_NEEDED,
            actionLabel = if (!adminOk) strings.openSettingsAction else null,
            onAction = { GeoAndSystemUtils.openDeviceAdminActivation(context) }
        )
    )

    val osCompatList = listOf(
        CompatibilityItem("c_ring", strings.compatRemoteRingTitle, strings.compatRemoteRingDesc, CompatibilityState.SUPPORTED),
        CompatibilityItem("c_cache", strings.compatOfflineCacheTitle, strings.compatOfflineCacheDesc, CompatibilityState.SUPPORTED),
        CompatibilityItem("c_imei", strings.compatImeiTitle, strings.compatImeiDesc, CompatibilityState.LIMITED_BY_OS),
        CompatibilityItem("c_hot", strings.compatHotspotTitle, strings.compatHotspotDesc, CompatibilityState.LIMITED_BY_OS),
        CompatibilityItem("c_reset", strings.compatFactoryResetTitle, strings.compatFactoryResetDesc, CompatibilityState.LIMITED_BY_OS),
        CompatibilityItem("c_fake", strings.compatFakePowerTitle, strings.compatFakePowerDesc, CompatibilityState.RESTRICTED),
        CompatibilityItem("c_call", strings.compatCovertCallTitle, strings.compatCovertCallDesc, CompatibilityState.RESTRICTED),
        CompatibilityItem("c_mic", strings.compatRemoteMicTitle, strings.compatRemoteMicDesc, CompatibilityState.RESTRICTED)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            LanguageTogglePill(
                current = currentLang,
                onToggle = { viewModel.setLanguage(it) }
            )
        }

        // Tracking & Sync Settings
        GlassCard {
            Text(strings.trackingSettingsTitle, style = MaterialTheme.typography.titleMedium, color = RadarCyan)
            Spacer(modifier = Modifier.height(8.dp))
            ToggleRow(
                label = strings.autoTrackingToggle,
                checked = prefs.trackingEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && !locOk) onRequestLocationPermission()
                    else viewModel.setTrackingEnabled(enabled)
                }
            )
            ToggleRow(
                label = strings.highAccuracyToggle,
                checked = prefs.highAccuracyGps,
                onCheckedChange = { viewModel.setHighAccuracy(it) }
            )
            ToggleRow(
                label = strings.autoSyncToggle,
                checked = prefs.autoSyncEnabled,
                onCheckedChange = { viewModel.setAutoSync(it) }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.updateIntervalLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60 to "1m", 300 to "5m", 900 to "15m").forEach { (sec, label) ->
                    FilterChip(
                        selected = prefs.intervalSeconds == sec,
                        onClick = { viewModel.setIntervalSeconds(sec) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Hotspot Helper Card
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Router, contentDescription = null, tint = AmberWarning)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.hotspotHelperTitle, style = MaterialTheme.typography.titleMedium, color = AmberWarning)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.hotspotHelperBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { GeoAndSystemUtils.openHotspotSettings(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_hotspot_settings_button")
            ) {
                Text(strings.openHotspotSettings)
            }
        }

        // Security & Account
        GlassCard {
            Text(strings.securityPrivacyTitle, style = MaterialTheme.typography.titleMedium, color = RadarCyan)
            Spacer(modifier = Modifier.height(8.dp))
            ToggleRow(
                label = strings.appPinLockToggle,
                checked = prefs.appLockEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) showPinDialog = true
                    else viewModel.setAppPin(false)
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { viewModel.clearLocalCache() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.clearLocalHistory)
                }
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.signOutAction)
                }
            }
        }

        // Compatibility & Permissions Center
        Text(
            text = strings.compatCenterTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = strings.permissionsSection,
            style = MaterialTheme.typography.labelMedium,
            color = RadarCyan
        )
        permissionsList.forEach { item ->
            CompatRowCard(item)
        }

        Text(
            text = strings.osStatusSection,
            style = MaterialTheme.typography.labelMedium,
            color = RadarCyan
        )
        osCompatList.forEach { item ->
            CompatRowCard(item)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = {
                showPinDialog = false
                newPin = ""
            },
            title = { Text(strings.setPinAction) },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text(strings.enterPinTitle) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPin.length == 4,
                    onClick = {
                        viewModel.setAppPin(true, newPin)
                        newPin = ""
                        showPinDialog = false
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = {
                    newPin = ""
                    showPinDialog = false
                }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CompatRowCard(item: CompatibilityItem) {
    val strings = LocalStrings.current
    val (label, color) = when (item.state) {
        CompatibilityState.SUPPORTED -> strings.statusSupported to EmeraldShield
        CompatibilityState.PERMISSION_NEEDED -> strings.statusPermissionNeeded to AmberWarning
        CompatibilityState.LIMITED_BY_OS -> strings.statusLimited to RadarCyan
        CompatibilityState.RESTRICTED -> strings.statusRestricted to CrimsonAlert
    }
    GlassCard(borderColor = color.copy(alpha = 0.35f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            StatusPill(label = label, color = color, showDot = false)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (item.actionLabel != null && item.onAction != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = item.onAction,
                modifier = Modifier.height(48.dp)
            ) {
                Text(item.actionLabel)
            }
        }
    }
}
