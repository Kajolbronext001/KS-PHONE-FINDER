package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.prefs.PreferencesRepository
import com.example.localization.stringsFor
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.KsPhoneTrackTheme
import com.example.ui.theme.ObsidianBg
import com.example.util.GeoAndSystemUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class RecoveryAlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val message = intent.getStringExtra(EXTRA_MESSAGE)
            ?: "This phone belongs to the account owner. Please call the emergency contact to return it."
        val ownerPhone = intent.getStringExtra(EXTRA_PHONE) ?: ""
        val duration = intent.getIntExtra(EXTRA_DURATION_SEC, 45)
        val startSound = intent.getBooleanExtra(EXTRA_START_SOUND, true)

        val prefs = runBlocking { PreferencesRepository(this@RecoveryAlarmActivity).prefsFlow.first() }
        val strings = stringsFor(prefs.language)

        if (startSound) {
            AlarmController.startAlarm(this, duration)
        }

        setContent {
            KsPhoneTrackTheme {
                RecoveryOverlayContent(
                    title = strings.recoveryBannerTitle,
                    message = message.ifBlank { strings.recoveryDefaultMsg },
                    stopLabel = strings.recoveryStopAlarm,
                    callLabel = strings.recoveryCallOwner,
                    ownerPhone = ownerPhone.ifBlank { prefs.emergencyPhone },
                    onStop = {
                        AlarmController.stopAlarm(this)
                        finish()
                    },
                    onCall = {
                        GeoAndSystemUtils.openDialer(
                            this,
                            ownerPhone.ifBlank { prefs.emergencyPhone }
                        )
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            AlarmController.stopAlarm(this)
        }
    }

    companion object {
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_DURATION_SEC = "extra_duration_sec"
        const val EXTRA_START_SOUND = "extra_start_sound"

        fun launch(
            context: Context,
            message: String,
            phone: String,
            durationSec: Int = 45,
            startSound: Boolean = true
        ) {
            val intent = Intent(context, RecoveryAlarmActivity::class.java).apply {
                putExtra(EXTRA_MESSAGE, message)
                putExtra(EXTRA_PHONE, phone)
                putExtra(EXTRA_DURATION_SEC, durationSec)
                putExtra(EXTRA_START_SOUND, startSound)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
private fun RecoveryOverlayContent(
    title: String,
    message: String,
    stopLabel: String,
    callLabel: String,
    ownerPhone: String,
    onStop: () -> Unit,
    onCall: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "alarm_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CrimsonAlert.copy(alpha = 0.28f), ObsidianBg, ObsidianBg)
                )
            )
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .scale(pulse)
                        .background(CrimsonAlert.copy(alpha = 0.22f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .background(CrimsonAlert.copy(alpha = 0.9f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = CrimsonAlert,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassCardBase.copy(alpha = 0.9f), MaterialTheme.shapes.large)
                    .border(1.dp, GlassBorderSubtle, MaterialTheme.shapes.large)
                    .padding(20.dp)
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (ownerPhone.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = ownerPhone,
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldShield
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onStop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonAlert,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("recovery_stop_alarm_button")
            ) {
                Icon(Icons.Default.NotificationsOff, contentDescription = null)
                Spacer(modifier = Modifier.size(10.dp))
                Text(stopLabel, style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onCall,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("recovery_call_owner_button")
            ) {
                Icon(Icons.Default.Call, contentDescription = null, tint = EmeraldShield)
                Spacer(modifier = Modifier.size(10.dp))
                Text(callLabel, style = MaterialTheme.typography.titleMedium, color = EmeraldShield)
            }
        }
    }
}
