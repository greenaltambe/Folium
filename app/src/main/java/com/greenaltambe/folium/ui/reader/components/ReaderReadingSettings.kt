package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.greenaltambe.folium.data.preferences.ReadingPreferences

private val breakLengths = listOf(20, 30, 45, 60, 90, 120, 180, 300, 600)

/** The "Reading" tab: ways of having the book read or moved, and comforts while reading. */
@Composable
internal fun ReadingSettings(
    reading: ReadingPreferences,
    onChange: (ReadingPreferences) -> Unit,
    paged: Boolean,
    onReadAloud: () -> Unit,
    onAutoScroll: () -> Unit,
    pageColor: Color,
    textColor: Color,
) {
    SettingsGroup("Start", Icons.Default.PlayArrow) {
        ActionRow(
            title = "Read aloud",
            icon = Icons.Default.RecordVoiceOver,
            detail = "Tap to pause, swipe up or down to move",
            onClick = onReadAloud,
        )
        ActionRow(
            title = "Auto scroll",
            icon = Icons.Default.KeyboardDoubleArrowDown,
            detail = if (paged) "Only in Scroll mode" else "Touch the page to hold it",
            enabled = !paged,
            onClick = onAutoScroll,
        )
    }

    SettingsGroup("Screen", Icons.Default.Visibility) {
        SwitchRow("Keep the screen awake", reading.keepAwake) {
            onChange(reading.copy(keepAwake = it))
        }
        SwitchRow("Swipe left edge for brightness", reading.brightnessSwipe) {
            // switching it off also hands the brightness back to the phone
            onChange(
                reading.copy(
                    brightnessSwipe = it,
                    brightness = if (it) reading.brightness else ReadingPreferences.PHONE_BRIGHTNESS,
                )
            )
        }
        AnimatedVisibility(reading.brightness >= 0) {
            ActionRow("Use the phone's brightness", Icons.Default.BrightnessAuto) {
                onChange(reading.copy(brightness = ReadingPreferences.PHONE_BRIGHTNESS))
            }
        }
    }

    SettingsGroup("Focus", Icons.Default.SelfImprovement) {
        SwitchRow("Reading ruler", reading.ruler) { onChange(reading.copy(ruler = it)) }
        AnimatedVisibility(reading.ruler) {
            RulerSettings(reading, onChange, pageColor, textColor)
        }
        SwitchRow("Remind me to take breaks", reading.breakReminder) {
            onChange(reading.copy(breakReminder = it))
        }
        AnimatedVisibility(reading.breakReminder) {
            var preview by remember { mutableStateOf(false) }
            if (preview) {
                BreakScreen(
                    reading.breakMinutes, reading.breakSeconds,
                    onSnooze = null, onDone = { preview = false },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fun every(value: Int) =
                    onChange(reading.copy(breakMinutes = value.coerceIn(5, 180)))
                Stepper(
                    Icons.Default.Timer, "Every", "${reading.breakMinutes} min",
                    reading.breakMinutes.toDouble(),
                    onDecrease = { every(reading.breakMinutes - 5) },
                    onIncrease = { every(reading.breakMinutes + 5) },
                    onReset = { every(ReadingPreferences().breakMinutes) },
                )
                fun lasts(value: Int) = onChange(reading.copy(breakSeconds = value))
                Stepper(
                    Icons.Default.HourglassBottom, "Lasting", breakLength(reading.breakSeconds),
                    reading.breakSeconds.toDouble(),
                    onDecrease = {
                        lasts(breakLengths.lastOrNull { it < reading.breakSeconds } ?: breakLengths.first())
                    },
                    onIncrease = {
                        lasts(breakLengths.firstOrNull { it > reading.breakSeconds } ?: breakLengths.last())
                    },
                    onReset = { lasts(ReadingPreferences().breakSeconds) },
                )
                ActionRow("See the break screen", Icons.Default.Visibility) { preview = true }
            }
        }
    }
}
