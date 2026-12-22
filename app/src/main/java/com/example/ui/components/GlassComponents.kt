package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalLocationEntity
import com.example.data.model.DeviceRecord
import com.example.localization.AppLanguage
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RadarCyan
import com.example.util.GeoAndSystemUtils
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GlassBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        GlassCardBase.copy(alpha = 0.88f),
                        GlassCardBase.copy(alpha = 0.68f)
                    )
                )
            )
            .border(1.dp, borderColor, MaterialTheme.shapes.large)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(color, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}

@Composable
fun LanguageTogglePill(
    current: AppLanguage,
    onToggle: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = GlassCardBase.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable {
                onToggle(if (current == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
            }
            .testTag("language_toggle_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                val active = lang == current
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) RadarCyan else Color.Transparent)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = lang.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (active) ObsidianBg else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LiveRadarMapCanvas(
    devices: List<DeviceRecord>,
    myDeviceId: String,
    selectedDeviceId: String,
    azimuthDegrees: Float,
    onSelectDevice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )
    val pulseRadius by infinite.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )

    val host = devices.firstOrNull { it.id == myDeviceId }
    val hostLat = host?.latitude ?: 0.0
    val hostLng = host?.longitude ?: 0.0

    Canvas(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0B1F33), ObsidianBg)
                )
            )
            .border(1.dp, GlassBorder, MaterialTheme.shapes.large)
            .pointerInput(devices, myDeviceId) {
                detectTapGestures { tap ->
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = min(cx, cy) * 0.82f
                    var nearest: Pair<String, Float>? = null
                    devices.forEachIndexed { index, dev ->
                        val p = computeRadarOffset(
                            dev = dev,
                            index = index,
                            total = devices.size,
                            hostLat = hostLat,
                            hostLng = hostLng,
                            isHost = dev.id == myDeviceId,
                            cx = cx,
                            cy = cy,
                            maxR = maxR
                        )
                        val dist = (tap - p).getDistance()
                        if (dist <= 64f && (nearest == null || dist < nearest!!.second)) {
                            nearest = dev.id to dist
                        }
                    }
                    nearest?.let { onSelectDevice(it.first) }
                }
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = min(cx, cy) * 0.84f

        // Subtle grid crosshairs
        drawLine(
            color = GlassBorderSubtle,
            start = Offset(cx - maxR, cy),
            end = Offset(cx + maxR, cy),
            strokeWidth = 1f
        )
        drawLine(
            color = GlassBorderSubtle,
            start = Offset(cx, cy - maxR),
            end = Offset(cx, cy + maxR),
            strokeWidth = 1f
        )

        // Concentric radar rings
        listOf(0.28f, 0.56f, 0.82f, 1.0f).forEachIndexed { idx, frac ->
            drawCircle(
                color = RadarCyan.copy(alpha = if (idx == 3) 0.34f else 0.16f),
                radius = maxR * frac,
                center = Offset(cx, cy),
                style = Stroke(width = if (idx == 3) 2f else 1.2f)
            )
        }

        // Expanding center GPS pulse
        drawCircle(
            color = RadarCyan.copy(alpha = (1f - pulseRadius) * 0.25f),
            radius = maxR * pulseRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f)
        )

        // Sweeping sonar cone
        rotate(degrees = sweepAngle, pivot = Offset(cx, cy)) {
            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color.Transparent,
                    0.78f to Color.Transparent,
                    0.98f to RadarCyan.copy(alpha = 0.28f),
                    1f to Color.Transparent
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = true,
                topLeft = Offset(cx - maxR, cy - maxR),
                size = androidx.compose.ui.geometry.Size(maxR * 2f, maxR * 2f)
            )
            drawLine(
                color = RadarCyan.copy(alpha = 0.72f),
                start = Offset(cx, cy),
                end = Offset(cx + maxR, cy),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )
        }

        // Compass N marker rotated gently by device heading
        rotate(degrees = -azimuthDegrees, pivot = Offset(cx, cy)) {
            drawCircle(
                color = EmeraldShield,
                radius = 5f,
                center = Offset(cx, cy - maxR)
            )
        }

        // Plot each linked device + connecting bearing line for selected remote device
        devices.forEachIndexed { index, dev ->
            val pos = computeRadarOffset(
                dev = dev,
                index = index,
                total = devices.size,
                hostLat = hostLat,
                hostLng = hostLng,
                isHost = dev.id == myDeviceId,
                cx = cx,
                cy = cy,
                maxR = maxR
            )
            val isSelected = dev.id == selectedDeviceId
            val isHost = dev.id == myDeviceId
            val beaconColor = when {
                dev.ringActive -> CrimsonAlert
                !dev.online -> AmberWarning
                isHost -> RadarCyan
                else -> EmeraldShield
            }

            if (isSelected && !isHost) {
                drawLine(
                    color = beaconColor.copy(alpha = 0.75f),
                    start = Offset(cx, cy),
                    end = pos,
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                )
            }

            if (isSelected) {
                drawCircle(
                    color = beaconColor.copy(alpha = 0.25f),
                    radius = 28f + pulseRadius * 14f,
                    center = pos
                )
                drawCircle(
                    color = beaconColor,
                    radius = 22f,
                    center = pos,
                    style = Stroke(width = 2.5f)
                )
            }

            drawCircle(
                color = beaconColor,
                radius = if (isSelected) 11f else 8f,
                center = pos
            )
            drawCircle(
                color = ObsidianBg,
                radius = if (isSelected) 4f else 3f,
                center = pos
            )
        }
    }
}

private fun computeRadarOffset(
    dev: DeviceRecord,
    index: Int,
    total: Int,
    hostLat: Double,
    hostLng: Double,
    isHost: Boolean,
    cx: Float,
    cy: Float,
    maxR: Float
): Offset {
    if (isHost) return Offset(cx, cy)
    val hasBothCoords = (hostLat != 0.0 || hostLng != 0.0) && (dev.latitude != 0.0 || dev.longitude != 0.0)
    return if (hasBothCoords) {
        val distMeters = GeoAndSystemUtils.haversineMeters(hostLat, hostLng, dev.latitude, dev.longitude)
        val bearingRad = Math.toRadians(GeoAndSystemUtils.bearingDegrees(hostLat, hostLng, dev.latitude, dev.longitude) - 90.0)
        // Logarithmic-like mapping so both 50m and 50km stay clearly visible on radar
        val norm = when {
            distMeters < 20.0 -> 0.16f
            distMeters < 500.0 -> (0.2f + (distMeters / 500.0) * 0.22).toFloat()
            distMeters < 5000.0 -> (0.42f + (distMeters / 5000.0) * 0.26).toFloat()
            else -> (0.68f + ((distMeters / 50000.0).coerceAtMost(1.0)) * 0.22).toFloat()
        }.coerceIn(0.18f, 0.88f)
        Offset(
            x = cx + (cos(bearingRad) * maxR * norm).toFloat(),
            y = cy + (sin(bearingRad) * maxR * norm).toFloat()
        )
    } else {
        val angle = Math.toRadians(((360.0 / maxOf(total, 1)) * index) - 45.0)
        val norm = 0.52f
        Offset(
            x = cx + (cos(angle) * maxR * norm).toFloat(),
            y = cy + (sin(angle) * maxR * norm).toFloat()
        )
    }
}

@Composable
fun RouteMiniMapCanvas(
    points: List<LocalLocationEntity>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Color(0xFF0A1626))
            .border(1.dp, GlassBorderSubtle, MaterialTheme.shapes.medium)
    ) {
        val pad = 28f
        if (points.isEmpty()) {
            drawCircle(
                color = RadarCyan.copy(alpha = 0.25f),
                radius = 40f,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = 2f)
            )
            return@Canvas
        }
        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLng = points.minOf { it.longitude }
        val maxLng = points.maxOf { it.longitude }
        val latSpan = (maxLat - minLat).takeIf { it > 0.00001 } ?: 0.001
        val lngSpan = (maxLng - minLng).takeIf { it > 0.00001 } ?: 0.001

        val ordered = points.sortedBy { it.recordedAtMillis }
        val path = Path()
        ordered.forEachIndexed { idx, p ->
            val x = pad + ((p.longitude - minLng) / lngSpan * (size.width - pad * 2f)).toFloat()
            val y = size.height - pad - ((p.latitude - minLat) / latSpan * (size.height - pad * 2f)).toFloat()
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        if (ordered.size >= 2) {
            drawPath(
                path = path,
                color = RadarCyan,
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
        ordered.forEachIndexed { idx, p ->
            val x = pad + ((p.longitude - minLng) / lngSpan * (size.width - pad * 2f)).toFloat()
            val y = size.height - pad - ((p.latitude - minLat) / latSpan * (size.height - pad * 2f)).toFloat()
            val isLatest = idx == ordered.lastIndex
            drawCircle(
                color = if (isLatest) EmeraldShield else RadarCyan.copy(alpha = 0.65f),
                radius = if (isLatest) 9f else 5f,
                center = Offset(x, y)
            )
        }
    }
}

fun formatRelativeTime(timestampMillis: Long, justNow: String, minAgo: String, hrAgo: String): String {
    if (timestampMillis <= 0L) return justNow
    val diffSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> justNow
        diffSec < 3600 -> "${diffSec / 60}$minAgo"
        else -> "${diffSec / 3600}$hrAgo"
    }
}
