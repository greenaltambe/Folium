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
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.greenaltambe.folium.data.preferences.ReadingPreferences

private val breakLengths = listOf(20, 30, 45, 60, 90, 120, 180, 300, 600)

/** Whether the screen sleeps, how bright it is, and reminders to rest. */
@Composable
internal fun ScreenSettings(reading: ReadingPreferences, onChange: (ReadingPreferences) -> Unit) {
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
            ActionRow("Use the phone's brightness", icon = null) {
                onChange(reading.copy(brightness = ReadingPreferences.PHONE_BRIGHTNESS))
            }
        }
    }

    SettingsGroup("Breaks", Icons.Default.SelfImprovement) {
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
            Column {
                fun every(value: Int) =
                    onChange(reading.copy(breakMinutes = value.coerceIn(5, 180)))
                Stepper(
                    Icons.Default.Timer, "Read for", "${reading.breakMinutes} min",
                    reading.breakMinutes.toDouble(),
                    onDecrease = { every(reading.breakMinutes - 5) },
                    onIncrease = { every(reading.breakMinutes + 5) },
                    onReset = { every(ReadingPreferences().breakMinutes) },
                )
                fun lasts(value: Int) = onChange(reading.copy(breakSeconds = value))
                Stepper(
                    Icons.Default.HourglassBottom, "Break for", breakLength(reading.breakSeconds),
                    reading.breakSeconds.toDouble(),
                    onDecrease = {
                        lasts(breakLengths.lastOrNull { it < reading.breakSeconds } ?: breakLengths.first())
                    },
                    onIncrease = {
                        lasts(breakLengths.firstOrNull { it > reading.breakSeconds } ?: breakLengths.last())
                    },
                    onReset = { lasts(ReadingPreferences().breakSeconds) },
                )
                ActionRow("See the break screen", icon = null) { preview = true }
            }
        }
    }
}

@Composable
internal fun RulerPage(
    reading: ReadingPreferences,
    onChange: (ReadingPreferences) -> Unit,
    pageColor: Color,
    textColor: Color,
    onLook: () -> Unit,
) {
    RowGroup {
        SwitchRow("Show ruler", reading.ruler) { onChange(reading.copy(ruler = it)) }
    }
    if (!reading.ruler) return
    RulerSettings(reading, onChange, pageColor, textColor, onLook)
    ResetButton("Reset reading ruler") {
        val defaults = ReadingPreferences()
        onChange(
            reading.copy(
                rulerHeight = defaults.rulerHeight,
                rulerStyle = defaults.rulerStyle,
                rulerColor = defaults.rulerColor,
                rulerCustomColor = defaults.rulerCustomColor,
                rulerStrength = defaults.rulerStrength,
                rulerDim = defaults.rulerDim,
                rulerTap = defaults.rulerTap,
            )
        )
    }
}
