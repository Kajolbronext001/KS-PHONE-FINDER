package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCardAlert
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AlertSeverity
import com.example.localization.LocalStrings
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.RadarCyan
import com.example.util.GeoAndSystemUtils
import com.example.viewmodel.KsTrackViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlertsAndSosScreen(
    viewModel: KsTrackViewModel,
    onRequestPhonePermission: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val alerts by viewModel.combinedAlerts.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val cached by viewModel.cachedDevices.collectAsStateWithLifecycle()

    val fmt = remember { SimpleDateFormat("HH:mm • dd MMM", Locale.getDefault()) }
    var contactName by remember(prefs.emergencyName) { mutableStateOf(prefs.emergencyName) }
    var contactPhone by remember(prefs.emergencyPhone) { mutableStateOf(prefs.emergencyPhone) }

    val myCached = cached.firstOrNull { it.deviceId == viewModel.myDeviceId }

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
                text = strings.alertsTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = {
                    if (GeoAndSystemUtils.hasPhoneStatePermission(context)) {
                        viewModel.checkSimChange(manualFeedback = true)
                    } else onRequestPhonePermission()
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("check_sim_button")
            ) {
                Icon(Icons.Default.SimCardAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.testSimCheck)
            }
        }

        if (pendingCount > 0) {
            GlassCard(borderColor = AmberWarning.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "$pendingCount ${strings.pendingSyncLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberWarning
                    )
                    TextButton(onClick = { viewModel.syncPendingData() }) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = RadarCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.syncNow, color = RadarCyan)
                    }
                }
            }
        }

        // Emergency SOS & Trusted Contact Card
        GlassCard(borderColor = CrimsonAlert.copy(alpha = 0.45f)) {
            Text(
                text = strings.sosTitle,
                style = MaterialTheme.typography.titleMedium,
                color = CrimsonAlert
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it.take(40) },
                label = { Text(strings.emergencyNameHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = contactPhone,
                onValueChange = { contactPhone = it.take(24) },
                label = { Text(strings.emergencyPhoneHint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.saveEmergencyContact(contactName, contactPhone) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_emergency_contact_button")
                ) {
                    Text(strings.saveContact)
                }
                Button(
                    onClick = {
                        viewModel.logSosEvent()
                        GeoAndSystemUtils.openDialer(context, contactPhone.ifBlank { prefs.emergencyPhone })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sos_dial_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.sosButton)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val lat = myCached?.latitude ?: 0.0
                    val lng = myCached?.longitude ?: 0.0
                    val msg = if (lat != 0.0 || lng != 0.0) {
                        "SOS! My current location: https://maps.google.com/?q=$lat,$lng"
                    } else {
                        "SOS! I need help. Please call me back."
                    }
                    GeoAndSystemUtils.openSmsLocation(context, contactPhone.ifBlank { prefs.emergencyPhone }, msg)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sms_location_button")
            ) {
                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.smsLocationButton)
            }
        }

        if (alerts.isEmpty()) {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = EmeraldShield)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.noAlertsYet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            alerts.forEach { alert ->
                val color = when (alert.severity) {
                    AlertSeverity.CRITICAL.name -> CrimsonAlert
                    AlertSeverity.WARNING.name -> AmberWarning
                    else -> RadarCyan
                }
                GlassCard(borderColor = color.copy(alpha = if (alert.acknowledged) 0.2f else 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(
                            label = alert.severity,
                            color = color,
                            showDot = false
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = alert.details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${alert.deviceName} • ${fmt.format(Date(alert.recordedAtMillis))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!alert.acknowledged) {
                            TextButton(onClick = { viewModel.acknowledgeAlert(alert.id) }) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldShield)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.markRead, color = EmeraldShield)
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
