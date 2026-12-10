package org.trecho.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.trecho.app.BuildConfig
import org.trecho.app.R
import org.trecho.app.domain.AppLanguages
import org.trecho.app.domain.SceneAtmosphere
import org.trecho.app.domain.SceneBiome
import org.trecho.app.domain.SceneTimeOfDay
import org.trecho.app.domain.TrechoState
import org.trecho.app.domain.stepsToWalkMinutes
import org.trecho.app.ui.components.AccessibilityDisclosureDialog
import org.trecho.app.ui.components.ArrowBackIcon
import org.trecho.app.ui.components.BatteryGuideDialog
import org.trecho.app.ui.components.CalmConfirmDialog
import org.trecho.app.ui.components.ChevronRightIcon
import org.trecho.app.ui.components.DailyWalkPickerDialog
import org.trecho.app.ui.components.SceneDebugOverride
import org.trecho.app.ui.components.formatNumber
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class SettingsDisclosure {
    USAGE,
    OVERLAY,
    ACCESSIBILITY
}

private fun formatResetHour(hour: Int, is24Hour: Boolean, locale: Locale): String {
    return if (is24Hour) {
        String.format(locale, "%02d:00", hour)
    } else {
        LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern("h a", locale))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: TrechoState,
    hasActivityPermission: Boolean = true,
    hasAccessibilityPermission: Boolean,
    hasUsageAccess: Boolean = hasAccessibilityPermission,
    hasOverlayPermission: Boolean = hasAccessibilityPermission,
    needsTwoStepPauseGrant: Boolean = false,
    onRequestActivityPermission: () -> Unit = {},
    onSetGoal: (Int) -> Unit,
    onSetResetHour: (Int) -> Unit,
    onSetSessionBreakMinutes: (Int) -> Unit,
    onSetRestDayToday: (Boolean) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onOpenApps: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit = onOpenAccessibilitySettings,
    onOpenOverlaySettings: () -> Unit = onOpenAccessibilitySettings,
    onOpenBatterySettings: () -> Unit,
    currentLanguageTag: String? = null,
    onSetLanguage: (String?) -> Unit = {},
    onDebugAddSteps: (Int) -> Unit,
    onDebugSimulateReboot: () -> Unit,
    onDebugNextDay: () -> Unit,
    onDebugSevenDayStreak: () -> Unit,
    onDebugPreviewPause: () -> Unit,
    onDebugSessionBreak: () -> Unit,
    sceneDebug: SceneDebugOverride = SceneDebugOverride(),
    onUpdateSceneDebug: (SceneDebugOverride) -> Unit = {},
    onBack: () -> Unit
) {
    var showWalkPicker by remember { mutableStateOf(false) }
    var pendingLowerGoal by remember { mutableStateOf<Int?>(null) }
    var showTechDetails by remember { mutableStateOf(false) }
    var activeDisclosure by remember { mutableStateOf<SettingsDisclosure?>(null) }
    var showBatteryGuide by remember { mutableStateOf(false) }
    var showRestDayConfirm by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val appLocale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            currentTag = currentLanguageTag,
            onPick = { tag ->
                showLanguagePicker = false
                if (tag != currentLanguageTag) onSetLanguage(tag)
            },
            onDismiss = { showLanguagePicker = false }
        )
    }

    if (showWalkPicker) {
        DailyWalkPickerDialog(
            currentGoal = state.dailyGoal,
            onSave = { chosen ->
                showWalkPicker = false
                if (!state.isFreeToday && chosen < state.dailyGoal) {
                    pendingLowerGoal = chosen
                } else {
                    onSetGoal(chosen)
                }
            },
            onDismiss = { showWalkPicker = false }
        )
    }

    pendingLowerGoal?.let { lowerGoal ->
        CalmConfirmDialog(
            title = pluralStringResource(R.plurals.confirm_goal_title, lowerGoal, formatNumber(lowerGoal)),
            body = pluralStringResource(R.plurals.confirm_goal_body, state.remainingWalkMinutes, state.remainingWalkMinutes),
            confirmText = stringResource(R.string.confirm_yes),
            dismissText = stringResource(R.string.confirm_cancel),
            onConfirm = {
                onSetGoal(lowerGoal)
                pendingLowerGoal = null
            },
            onDismiss = { pendingLowerGoal = null }
        )
    }

    activeDisclosure?.let { kind ->
        when (kind) {
            SettingsDisclosure.USAGE -> AccessibilityDisclosureDialog(
                title = stringResource(R.string.disclosure_usage_title),
                body = stringResource(R.string.disclosure_usage_body),
                acceptText = stringResource(R.string.disclosure_accept),
                showRestrictedTip = true,
                onAccept = {
                    activeDisclosure = null
                    onOpenUsageAccessSettings()
                },
                onDismiss = { activeDisclosure = null }
            )
            SettingsDisclosure.OVERLAY -> AccessibilityDisclosureDialog(
                title = stringResource(R.string.disclosure_overlay_title),
                body = stringResource(R.string.disclosure_overlay_body),
                acceptText = stringResource(R.string.disclosure_accept),
                showRestrictedTip = false,
                onAccept = {
                    activeDisclosure = null
                    onOpenOverlaySettings()
                },
                onDismiss = { activeDisclosure = null }
            )
            SettingsDisclosure.ACCESSIBILITY -> AccessibilityDisclosureDialog(
                showRestrictedTip = true,
                onAccept = {
                    activeDisclosure = null
                    onOpenAccessibilitySettings()
                },
                onDismiss = { activeDisclosure = null }
            )
        }
    }

    if (showBatteryGuide) {
        BatteryGuideDialog(
            onOpenSettings = {
                showBatteryGuide = false
                onOpenBatterySettings()
            },
            onDismiss = { showBatteryGuide = false }
        )
    }

    if (showRestDayConfirm) {
        val reserveLine = if (state.restDaysThisMonth == 0) {
            stringResource(R.string.rest_day_reserve_zero)
        } else {
            pluralStringResource(R.plurals.rest_day_reserve_used, state.restDaysThisMonth, state.restDaysThisMonth)
        }
        CalmConfirmDialog(
            title = stringResource(R.string.rest_day_confirm_title),
            body = "${stringResource(R.string.rest_day_confirm_body)}\n\n$reserveLine",
            confirmText = stringResource(R.string.rest_day_confirm_yes),
            dismissText = stringResource(R.string.rest_day_confirm_no),
            onConfirm = {
                showRestDayConfirm = false
                onSetRestDayToday(true)
            },
            onDismiss = { showRestDayConfirm = false }
        )
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TextButton(onClick = onBack) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ArrowBackIcon(size = 18.dp, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.back))
                }
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge
            )

            // Minimal human-facing settings group
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Surface(
                        onClick = { showWalkPicker = true },
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_walk_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.settings_walk_sub,
                                        state.dailyGoal,
                                        formatNumber(state.dailyGoal),
                                        stepsToWalkMinutes(state.dailyGoal)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ChevronRightIcon(tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        onClick = onOpenApps,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_apps_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = pluralStringResource(R.plurals.settings_apps_sub, state.blockedPackages.size, state.blockedPackages.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ChevronRightIcon(tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        onClick = { showLanguagePicker = true },
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_language_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = AppLanguages.endonymFor(currentLanguageTag)
                                        ?: stringResource(R.string.settings_language_system),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ChevronRightIcon(tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_rest_day_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(
                                    if (state.isRestDayToday) R.string.settings_rest_day_on
                                    else R.string.settings_rest_day_off
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.isRestDayToday,
                            onCheckedChange = { checked ->
                                if (checked) showRestDayConfirm = true else onSetRestDayToday(false)
                            }
                        )
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_session_break_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.settings_session_break_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 20, 30, 45).forEach { mins ->
                                FilterChip(
                                    selected = state.sessionBreakMinutes == mins,
                                    onClick = { onSetSessionBreakMinutes(mins) },
                                    label = {
                                        Text(
                                            if (mins == 0) stringResource(R.string.settings_session_break_off)
                                            else pluralStringResource(R.plurals.settings_session_break_min, mins, mins)
                                        )
                                    },
                                    shape = RoundedCornerShape(50)
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_day_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_day_reset_sub,
                                formatResetHour(state.resetHour, is24Hour, appLocale)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 2, 3, 4, 5).forEach { hour ->
                                FilterChip(
                                    selected = state.resetHour == hour,
                                    onClick = { onSetResetHour(hour) },
                                    label = { Text(formatResetHour(hour, is24Hour, appLocale)) },
                                    shape = RoundedCornerShape(50)
                                )
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_dynamic_color),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            )
                            Switch(
                                checked = state.useDynamicColor,
                                onCheckedChange = onSetUseDynamicColor
                            )
                        }
                    }
                }
            }

            // Always-visible phone permissions & battery card (never buried inside Privacy)
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_permissions_title),
                        style = MaterialTheme.typography.titleMedium
                    )

                    PermissionStatusRow(
                        label = stringResource(R.string.settings_perm_steps_btn),
                        isGranted = hasActivityPermission,
                        onClick = onRequestActivityPermission
                    )

                    if (needsTwoStepPauseGrant) {
                        PermissionStatusRow(
                            label = stringResource(R.string.onb_perm_usage_title),
                            isGranted = hasUsageAccess,
                            onClick = { activeDisclosure = SettingsDisclosure.USAGE }
                        )
                        PermissionStatusRow(
                            label = stringResource(R.string.onb_perm_overlay_title),
                            isGranted = hasOverlayPermission,
                            onClick = { activeDisclosure = SettingsDisclosure.OVERLAY }
                        )
                    } else {
                        PermissionStatusRow(
                            label = stringResource(R.string.settings_acc_btn),
                            isGranted = hasAccessibilityPermission,
                            onClick = { activeDisclosure = SettingsDisclosure.ACCESSIBILITY }
                        )
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.settings_battery_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showBatteryGuide = true },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.settings_battery_btn))
                        }
                    }
                }
            }

            // Calm collapsible section for privacy & about
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Surface(
                        onClick = { showTechDetails = !showTechDetails },
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_how_title),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (showTechDetails) "▴" else "▾",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (showTechDetails) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_how_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.settings_license, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (BuildConfig.DEBUG) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_debug_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(onClick = { onDebugAddSteps(250) }) { Text("+250") }
                            FilledTonalButton(onClick = { onDebugAddSteps(500) }) { Text("+500") }
                            FilledTonalButton(
                                onClick = {
                                    val needed = (state.dailyGoal - state.stepsToday).coerceAtLeast(250)
                                    onDebugAddSteps(needed)
                                }
                            ) { Text("+Goal") }
                            OutlinedButton(onClick = onDebugSimulateReboot) {
                                Text(stringResource(R.string.settings_debug_reboot))
                            }
                            OutlinedButton(onClick = onDebugNextDay) {
                                Text(stringResource(R.string.settings_debug_next_day))
                            }
                            OutlinedButton(onClick = onDebugSevenDayStreak) {
                                Text(stringResource(R.string.settings_debug_streak))
                            }
                            OutlinedButton(onClick = onDebugPreviewPause) {
                                Text(stringResource(R.string.settings_debug_preview_pause))
                            }
                            OutlinedButton(onClick = onDebugSessionBreak) {
                                Text(stringResource(R.string.settings_debug_session_break))
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Scene Seed Explorer (offset: ${sceneDebug.dateOffsetDays}d · ${sceneDebug.biome?.name ?: "AUTO"} · ${sceneDebug.timeOfDay?.name ?: "CLOCK"} · ${sceneDebug.atmosphere?.name ?: "AUTO"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = { onUpdateSceneDebug(sceneDebug.copy(dateOffsetDays = sceneDebug.dateOffsetDays - 1)) }) {
                                Text("← Day")
                            }
                            OutlinedButton(onClick = { onUpdateSceneDebug(sceneDebug.copy(dateOffsetDays = sceneDebug.dateOffsetDays + 1)) }) {
                                Text("Day →")
                            }
                            OutlinedButton(onClick = {
                                val nextBiome = when (sceneDebug.biome) {
                                    null -> SceneBiome.HILLSIDE_BARRIO
                                    else -> {
                                        val list = SceneBiome.entries
                                        val idx = list.indexOf(sceneDebug.biome)
                                        if (idx + 1 < list.size) list[idx + 1] else null
                                    }
                                }
                                onUpdateSceneDebug(sceneDebug.copy(biome = nextBiome))
                            }) { Text("Biome") }
                            OutlinedButton(onClick = {
                                val nextTime = when (sceneDebug.timeOfDay) {
                                    null -> SceneTimeOfDay.DAWN
                                    else -> {
                                        val list = SceneTimeOfDay.entries
                                        val idx = list.indexOf(sceneDebug.timeOfDay)
                                        if (idx + 1 < list.size) list[idx + 1] else null
                                    }
                                }
                                onUpdateSceneDebug(sceneDebug.copy(timeOfDay = nextTime))
                            }) { Text("Time") }
                            OutlinedButton(onClick = {
                                val nextAtmo = when (sceneDebug.atmosphere) {
                                    null -> SceneAtmosphere.SOFT_MIST
                                    else -> {
                                        val list = SceneAtmosphere.entries
                                        val idx = list.indexOf(sceneDebug.atmosphere)
                                        if (idx + 1 < list.size) list[idx + 1] else null
                                    }
                                }
                                onUpdateSceneDebug(sceneDebug.copy(atmosphere = nextAtmo))
                            }) { Text("Weather") }
                            FilledTonalButton(onClick = { onUpdateSceneDebug(SceneDebugOverride()) }) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                val creditText = buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        // aapt trims trailing spaces in resources, so add the separator here.
                        append(stringResource(R.string.settings_credit_prefix).trimEnd() + " ")
                    }
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline
                        )
                    ) {
                        append(stringResource(R.string.settings_credit_domain))
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append(".")
                    }
                }
                Text(
                    text = creditText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://heyanabelle.com"))
                            runCatching { context.startActivity(intent) }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/** One tap = applied. Endonyms so anyone can find their language from any UI language. */
@Composable
private fun LanguagePickerDialog(
    currentTag: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val options: List<Pair<String?, String>> =
        listOf<Pair<String?, String>>(null to stringResource(R.string.settings_language_system)) +
            AppLanguages.SUPPORTED.map { it.tag to it.endonym }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.settings_language_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEach { (tag, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(tag) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = tag == currentTag, onClick = { onPick(tag) })
                        Text(text = label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

@Composable
private fun PermissionStatusRow(
    label: String,
    isGranted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                1.dp,
                if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Text(
                stringResource(
                    if (isGranted) R.string.settings_status_on
                    else R.string.settings_status_off
                )
            )
        }
    }
}
