package org.trecho.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import org.trecho.app.R
import org.trecho.app.domain.TrechoState
import org.trecho.app.domain.stepsToWalkMinutes
import java.text.NumberFormat
import java.util.Locale

data class WalkPreset(val steps: Int, val labelRes: Int)

// From "at least get out of bed" (severe days) to a playful 10,000 — not sold as a target:
// the mortality benefit levels off well below it (docs/investigacion-neuropsicologica.md).
val DEFAULT_WALK_PRESETS = listOf(
    WalkPreset(500, R.string.preset_get_up),
    WalkPreset(1000, R.string.preset_short),
    WalkPreset(2000, R.string.preset_gentle),
    WalkPreset(3500, R.string.preset_nice),
    WalkPreset(5000, R.string.preset_long),
    WalkPreset(10000, R.string.preset_marathon)
)

@Composable
fun formatNumber(value: Int): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return remember(value, locale) {
        NumberFormat.getIntegerInstance(locale).format(value)
    }
}

@Composable
fun CalmConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(text = title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(text = body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(onClick = onConfirm, shape = RoundedCornerShape(24.dp)) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissText)
            }
        }
    )
}

@Composable
fun AccessibilityDisclosureDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.disclosure_title),
    body: String = stringResource(R.string.disclosure_body),
    acceptText: String = stringResource(R.string.disclosure_accept),
    showRestrictedTip: Boolean = true
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (showRestrictedTip) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.disclosure_restricted_tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onAccept, shape = RoundedCornerShape(24.dp)) {
                Text(acceptText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.not_now))
            }
        }
    )
}

@Composable
fun BatteryGuideDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.battery_dialog_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Text(
                text = stringResource(R.string.battery_dialog_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(onClick = onOpenSettings, shape = RoundedCornerShape(24.dp)) {
                Text(stringResource(R.string.battery_dialog_open))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

/** Drawn − / + so the stepper reads clearly whatever the font's own glyphs look like. */
@Composable
private fun StepperGlyph(plus: Boolean) {
    val color = LocalContentColor.current
    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(18.dp, 2.dp).background(color, RoundedCornerShape(1.dp)))
        if (plus) Box(Modifier.size(2.dp, 18.dp).background(color, RoundedCornerShape(1.dp)))
    }
}

@Composable
fun DailyWalkPickerDialog(
    currentGoal: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(currentGoal) { mutableIntStateOf(currentGoal) }

    AlertDialog(
        onDismissRequest = onDismiss,
        // The platform width leaves ~83 dp per preset on a 360 dp phone: "Recomendado" broke
        // mid-word. Use most of the screen instead (still capped by Material's 560 dp max).
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.92f),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.settings_walk_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Presets in 2x2 grid
                DEFAULT_WALK_PRESETS.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { preset ->
                            val isSelected = selected == preset.steps
                            Surface(
                                onClick = { selected = preset.steps },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = stringResource(preset.labelRes),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = stepsToWalkMinutes(preset.steps).let { minutes ->
                                            pluralStringResource(R.plurals.approx_min, minutes, minutes)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = pluralStringResource(R.plurals.steps_count, preset.steps, formatNumber(preset.steps)),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Gentle fine-tune ±250 row: fixed round buttons, the middle takes the rest, so a
                // narrow phone can never squeeze a label into a vertical stack ("+2 / 5 / 0").
                val stepLabel = pluralStringResource(R.plurals.steps_count, 250, formatNumber(250))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedIconButton(
                        onClick = { selected = (selected - 250).coerceAtLeast(TrechoState.MIN_DAILY_GOAL) },
                        enabled = selected > TrechoState.MIN_DAILY_GOAL,
                        modifier = Modifier
                            .size(52.dp)
                            .semantics { contentDescription = "− $stepLabel" }
                    ) {
                        StepperGlyph(plus = false)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stepsToWalkMinutes(selected).let { minutes ->
                                pluralStringResource(R.plurals.approx_min, minutes, minutes)
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = pluralStringResource(R.plurals.steps_count, selected, formatNumber(selected)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedIconButton(
                        onClick = { selected = (selected + 250).coerceAtMost(TrechoState.MAX_DAILY_GOAL) },
                        enabled = selected < TrechoState.MAX_DAILY_GOAL,
                        modifier = Modifier
                            .size(52.dp)
                            .semantics { contentDescription = "+ $stepLabel" }
                    ) {
                        StepperGlyph(plus = true)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selected) }, shape = RoundedCornerShape(24.dp)) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
