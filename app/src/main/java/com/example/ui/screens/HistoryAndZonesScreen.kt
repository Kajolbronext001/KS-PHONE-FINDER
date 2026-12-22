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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.LocalStrings
import com.example.ui.components.GlassCard
import com.example.ui.components.RouteMiniMapCanvas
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
fun HistoryAndZonesScreen(
    viewModel: KsTrackViewModel,
    onRequestLocationPermission: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val history by viewModel.localHistory.collectAsStateWithLifecycle()
    val zones by viewModel.safeZones.collectAsStateWithLifecycle()
    val cached by viewModel.cachedDevices.collectAsStateWithLifecycle()

    val fmt = remember { SimpleDateFormat("HH:mm:ss • dd MMM", Locale.getDefault()) }
    var zoneLabel by remember { mutableStateOf("") }
    var zoneRadius by remember { mutableFloatStateOf(250f) }

    val latestFix = history.firstOrNull()
    val hostCache = cached.firstOrNull { it.deviceId == viewModel.myDeviceId }
    val activeLat = latestFix?.latitude ?: hostCache?.latitude ?: 0.0
    val activeLng = latestFix?.longitude ?: hostCache?.longitude ?: 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.historyTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Retention chips (5h default auto-delete, 24h, 7d)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                5 to strings.retention5h,
                24 to strings.retention24h,
                168 to strings.retention7d
            ).forEach { (hrs, label) ->
                FilterChip(
                    selected = prefs.retentionHours == hrs,
                    onClick = { viewModel.setRetentionHours(hrs) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("retention_chip_$hrs")
                )
            }
        }
        Text(
            text = strings.autoDeleteNote,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        GlassCard {
            RouteMiniMapCanvas(points = history)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (GeoAndSystemUtils.hasLocationPermission(context)) {
                            viewModel.refreshThisDeviceAndPush(captureLocation = true)
                        } else onRequestLocationPermission()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_fix_button")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.recordFixNow)
                }
                OutlinedButton(
                    onClick = {
                        if (activeLat != 0.0 || activeLng != 0.0) {
                            GeoAndSystemUtils.shareText(
                                context,
                                "KS-Phone Track Location:\nhttps://maps.google.com/?q=$activeLat,$activeLng"
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_location_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.shareLocation)
                }
            }
        }

        if (history.isEmpty()) {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, tint = RadarCyan)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.noHistoryYet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            history.take(25).forEach { fix ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = String.format(Locale.US, "%.5f, %.5f", fix.latitude, fix.longitude),
                                style = MaterialTheme.typography.labelLarge,
                                color = RadarCyan
                            )
                            Text(
                                text = "${fmt.format(Date(fix.recordedAtMillis))} • ±${fix.accuracyMeters.toInt()}m • ${String.format(Locale.US, "%.1f", fix.speedMps * 3.6)} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (fix.synced) strings.syncedLabel else strings.offlineLabel,
                            color = if (fix.synced) EmeraldShield else AmberWarning
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = strings.safeZonesTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        GlassCard {
            OutlinedTextField(
                value = zoneLabel,
                onValueChange = { zoneLabel = it.take(50) },
                label = { Text(strings.zoneNameHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${strings.zoneRadiusLabel}: ${zoneRadius.toInt()} ${strings.metersUnit}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = zoneRadius,
                onValueChange = { zoneRadius = it },
                valueRange = 50f..2000f
            )
            Button(
                onClick = {
                    if (activeLat != 0.0 || activeLng != 0.0) {
                        viewModel.addSafeZone(zoneLabel, activeLat, activeLng, zoneRadius.toInt())
                        zoneLabel = ""
                    } else {
                        onRequestLocationPermission()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_safe_zone_button")
            ) {
                Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.addSafeZone)
            }
        }

        if (zones.isEmpty()) {
            GlassCard {
                Text(
                    text = strings.noSafeZones,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            zones.forEach { zone ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldShield)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    zone.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "${zone.radiusMeters}${strings.metersUnit} • ${String.format(Locale.US, "%.4f, %.4f", zone.latitude, zone.longitude)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.deleteSafeZone(zone.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = strings.cancel, tint = CrimsonAlert)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
