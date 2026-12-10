package org.trecho.app.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.trecho.app.BuildConfig
import org.trecho.app.R
import org.trecho.app.domain.InstalledAppInfo
import org.trecho.app.domain.TrechoState
import org.trecho.app.domain.stepsToWalkMinutes
import org.trecho.app.ui.components.AbetoHardShadowChip
import org.trecho.app.ui.components.AbetoInk
import org.trecho.app.ui.components.AbetoPaper
import org.trecho.app.ui.components.AbetoSage
import org.trecho.app.ui.components.AbetoStatusPill
import org.trecho.app.ui.components.AbetoTerracotta
import org.trecho.app.ui.components.AccessibilityDisclosureDialog
import org.trecho.app.ui.components.AppIconBadge
import org.trecho.app.ui.components.CalmConfirmDialog
import org.trecho.app.ui.components.CheckStrokeIcon
import org.trecho.app.ui.components.ChevronRightIcon
import org.trecho.app.ui.components.CrescentMoonIcon
import org.trecho.app.ui.components.GearIcon
import org.trecho.app.ui.components.SceneDebugOverride
import org.trecho.app.ui.components.TrechoWordmark
import org.trecho.app.ui.components.ZAxisWalkScene
import org.trecho.app.ui.components.formatNumber
import org.trecho.app.ui.components.rememberDailySceneSpec
import org.trecho.app.ui.components.rememberWalkProgressAnimation
import org.trecho.app.ui.components.rememberWalkStepsAnimation
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: TrechoState,
    installedApps: List<InstalledAppInfo>,
    hasAccessibilityPermission: Boolean,
    hasUsageAccess: Boolean = hasAccessibilityPermission,
    hasOverlayPermission: Boolean = hasAccessibilityPermission,
    needsTwoStepPauseGrant: Boolean = false,
    hasActivityPermission: Boolean = true,
    onRequestActivityPermission: () -> Unit = {},
    sceneDebug: SceneDebugOverride = SceneDebugOverride(),
    onOpenSettings: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit = onOpenAccessibilitySettings,
    onOpenOverlaySettings: () -> Unit = onOpenAccessibilitySettings,
    onCancelEmergency: () -> Unit,
    onRespondStreak: (Boolean) -> Unit,
    onSetRestDayToday: (Boolean) -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDisclosure by remember { mutableStateOf(false) }
    var showRestDayConfirm by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val view = LocalView.current

    var wasGoalMet by remember(state.logicalDate) { mutableStateOf(state.isGoalMet) }
    var showHomeCelebration by remember(state.logicalDate) { mutableStateOf(false) }

    LaunchedEffect(state.isGoalMet) {
        if (!wasGoalMet && state.isGoalMet && !state.isRestDayToday) {
            wasGoalMet = true
            showHomeCelebration = true
            val hapticConst = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(hapticConst)
            delay(145L)
            view.performHapticFeedback(hapticConst)
            delay(4_200L)
            showHomeCelebration = false
        } else if (!state.isGoalMet) {
            wasGoalMet = false
        }
    }

    val targetProgress = if (state.isRestDayToday) 1f else state.progressFraction
    val animProgress = rememberWalkProgressAnimation(
        targetProgress = targetProgress,
        animateFromZero = true,
        animationKey = state.logicalDate
    )
    val animatedSteps = rememberWalkStepsAnimation(
        targetSteps = state.stepsToday,
        animateFromZero = true,
        animationKey = state.logicalDate
    )
    val pctInt = (animProgress * 100f).roundToInt().coerceIn(0, 100)

    LaunchedEffect(state.activeEmergency) {
        while (state.activeEmergency != null) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    if (showDisclosure) {
        if (needsTwoStepPauseGrant && !hasUsageAccess) {
            AccessibilityDisclosureDialog(
                title = stringResource(R.string.disclosure_usage_title),
                body = stringResource(R.string.disclosure_usage_body),
                acceptText = stringResource(R.string.disclosure_accept),
                showRestrictedTip = true,
                onAccept = {
                    showDisclosure = false
                    onOpenUsageAccessSettings()
                },
                onDismiss = { showDisclosure = false }
            )
        } else if (needsTwoStepPauseGrant && !hasOverlayPermission) {
            AccessibilityDisclosureDialog(
                title = stringResource(R.string.disclosure_overlay_title),
                body = stringResource(R.string.disclosure_overlay_body),
                acceptText = stringResource(R.string.disclosure_accept),
                showRestrictedTip = false,
                onAccept = {
                    showDisclosure = false
                    onOpenOverlaySettings()
                },
                onDismiss = { showDisclosure = false }
            )
        } else {
            AccessibilityDisclosureDialog(
                showRestrictedTip = true,
                onAccept = {
                    showDisclosure = false
                    onOpenAccessibilitySettings()
                },
                onDismiss = { showDisclosure = false }
            )
        }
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

    val appLabelsByPackage = remember(installedApps) {
        installedApps.associate { it.packageName to it.label }
    }
    val blockedAppsList = remember(state.blockedPackages, appLabelsByPackage) {
        state.blockedPackages.map { pkg -> pkg to (appLabelsByPackage[pkg] ?: pkg) }
    }
    val sceneSpec = rememberDailySceneSpec(state.logicalDate, sceneDebug)

    val heroBlock: @Composable (Modifier, Boolean) -> Unit = { heroMod, isSideBySide ->
        Box(modifier = heroMod) {
            ZAxisWalkScene(
                progress = animProgress,
                targetProgress = targetProgress,
                modifier = Modifier.fillMaxSize(),
                sceneSpec = sceneSpec,
                isRestDay = state.isRestDayToday,
                isCelebrating = showHomeCelebration,
                scrollParallax = if (isSideBySide) 0f else scrollState.value * 0.25f,
                showBottomScrim = true,
                showTopSkyScrim = false,
                walkerStartFractionY = 0.86f,
                verticalCropBias = if (isSideBySide) 0.04f else 0.16f
            )

            // Floating HUD directly over the open sky & lower path
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .let { if (isSideBySide) it.navigationBarsPadding() else it }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top row: Hand-inked cel-shaded wordmark + high-contrast status pill + Settings chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrechoWordmark(fontSize = 36.sp)
                        val statusLine = when {
                            state.isRestDayToday -> stringResource(R.string.home_greeting_rest_day)
                            state.isGoalMet -> stringResource(R.string.home_greeting_done)
                            state.remainingWalkMinutes <= 2 -> pluralStringResource(R.plurals.home_greeting_almost, state.remainingWalkMinutes, state.remainingWalkMinutes)
                            else -> pluralStringResource(R.plurals.home_greeting_locked, state.remainingWalkMinutes, state.remainingWalkMinutes)
                        }
                        val statusDot = when {
                            state.isGoalMet -> AbetoSage
                            state.isRestDayToday -> Color(0xFF4B7C88)
                            else -> AbetoTerracotta
                        }
                        if (showHomeCelebration) {
                            AbetoHardShadowChip(
                                shape = RoundedCornerShape(50),
                                shadowOffset = 2.dp,
                                containerColor = AbetoSage
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    CheckStrokeIcon(size = 15.dp, tint = AbetoPaper)
                                    Text(
                                        text = stringResource(R.string.celebrate_home_badge),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = AbetoPaper
                                    )
                                }
                            }
                        } else {
                            AbetoStatusPill(
                                text = statusLine,
                                dotColor = statusDot
                            )
                        }
                    }

                    // Universal gear icon for Settings with accessible label
                    val settingsCd = stringResource(R.string.settings_title)
                    AbetoHardShadowChip(
                        shape = RoundedCornerShape(14.dp),
                        shadowOffset = 2.5.dp,
                        onClick = onOpenSettings,
                        modifier = Modifier.semantics { contentDescription = settingsCd }
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GearIcon(size = 20.dp, tint = AbetoInk)
                        }
                    }
                }

                // Bottom hero HUD over asphalt scrim: big crisp numeric counter + slim progress bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.isRestDayToday) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.diary_rest_day),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFFCFBF7)
                            )
                            Surface(
                                onClick = { onSetRestDayToday(false) },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFFCFBF7),
                                border = BorderStroke(1.5.dp, Color(0xFF181E1D))
                            ) {
                                Text(
                                    text = stringResource(R.string.home_rest_day_resume),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF181E1D),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = formatNumber(animatedSteps),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = 38.sp,
                                        lineHeight = 40.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = Color(0xFFFCFBF7)
                                )
                                Text(
                                    text = stringResource(R.string.steps_goal_suffix, formatNumber(state.dailyGoal)),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFFFCFBF7).copy(alpha = 0.86f),
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Text(
                                text = "$pctInt%",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFCFBF7),
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.28f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animProgress.coerceAtLeast(0.02f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (state.isGoalMet) Color(0xFF7BC9A4)
                                        else Color(0xFFE46743)
                                    )
                            )
                        }

                        if (state.stepsToday == 0 && hasActivityPermission) {
                            Text(
                                text = stringResource(R.string.home_walk_tip),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFCFBF7).copy(alpha = 0.90f)
                            )
                        }
                    }
                }
            }
        }
    }

    val paperBlock: @Composable (Modifier) -> Unit = { paperMod ->
        Column(
            modifier = paperMod
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!hasAccessibilityPermission && state.blockedPackages.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_perm_banner_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = stringResource(R.string.home_perm_banner_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Button(
                            onClick = { showDisclosure = true },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(stringResource(R.string.home_perm_banner_btn))
                        }
                    }
                }
            }

            // Without Physical activity the counter stays at 0 forever and nothing told the user why.
            if (!hasActivityPermission && (state.hasHardwareStepSensor || BuildConfig.DEBUG)) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_steps_perm_banner_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = stringResource(R.string.home_steps_perm_banner_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Button(
                            onClick = onRequestActivityPermission,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(stringResource(R.string.home_steps_perm_banner_btn))
                        }
                    }
                }
            }

            // Debug builds run on emulators with the step simulator, so the warning only adds noise there.
            if (!state.hasHardwareStepSensor && !BuildConfig.DEBUG) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.home_no_sensor_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            val active = state.activeEmergency?.takeIf { it.isActive(nowMs) }
            if (active != null) {
                val secs = active.remainingSeconds(nowMs)
                val mmss = String.format(Locale.getDefault(), "%d:%02d", secs / 60, secs % 60)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconBadge(packageName = active.packageName, label = active.appLabel, size = 30.dp)
                        Text(
                            text = stringResource(R.string.home_moment_active, active.appLabel, mmss),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = onCancelEmergency, shape = RoundedCornerShape(16.dp)) {
                            Text(stringResource(R.string.home_moment_end))
                        }
                    }
                }
            }

            if (state.showSevenDayStreakPrompt) {
                val nextGoal = state.dailyGoal + 500
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.5.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_streak_title),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = pluralStringResource(
                                R.plurals.home_streak_body,
                                nextGoal,
                                formatNumber(nextGoal),
                                stepsToWalkMinutes(nextGoal)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(onClick = { onRespondStreak(true) }, shape = RoundedCornerShape(16.dp)) {
                                Text(stringResource(R.string.home_streak_yes))
                            }
                            OutlinedButton(
                                onClick = { onRespondStreak(false) },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(stringResource(R.string.home_streak_no))
                            }
                        }
                    }
                }
            }

            // Resting Apps
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (state.isFreeToday) R.string.home_resting_done_title else R.string.home_resting_title
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when {
                                    blockedAppsList.isEmpty() -> stringResource(R.string.home_resting_empty)
                                    state.isFreeToday -> pluralStringResource(R.plurals.home_resting_done_count, blockedAppsList.size, blockedAppsList.size)
                                    else -> pluralStringResource(R.plurals.home_resting_locked_count, blockedAppsList.size, blockedAppsList.size)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = onOpenApps, shape = RoundedCornerShape(16.dp)) {
                            Text(stringResource(R.string.home_change))
                        }
                    }

                    if (blockedAppsList.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            blockedAppsList.take(8).forEach { (pkg, label) ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        AppIconBadge(packageName = pkg, label = label, size = 22.dp)
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            if (blockedAppsList.size > 8) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_more_apps, blockedAppsList.size - 8),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Your Week 7-day strip
            val byDate = remember(state.history) { state.history.associateBy { it.logicalDate } }
            val last7Dates = remember(state.logicalDate) {
                (6L downTo 0L).map { state.logicalDate.minusDays(it) }
            }

            Surface(
                onClick = onOpenDiary,
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.home_week_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_see_diary),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            ChevronRightIcon(size = 16.dp, tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    val appLocale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
                    val anyMomentsThisWeek = last7Dates.any { byDate[it]?.emergencies?.isNotEmpty() == true }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last7Dates.forEach { date ->
                            val record = byDate[date]
                            val met = record?.isMet == true
                            val isRest = record?.isRestDay == true
                            val isToday = date == state.logicalDate
                            val hadMoments = record?.emergencies?.isNotEmpty() == true
                            val dayInitial = date.dayOfWeek
                                .getDisplayName(TextStyle.NARROW, appLocale)
                                .uppercase(appLocale)

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                met -> MaterialTheme.colorScheme.primary
                                                isRest -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.background
                                            }
                                        )
                                        .border(
                                            width = if (isToday && !met) 2.dp else 1.dp,
                                            color = when {
                                                met -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primary
                                                isRest -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        met -> CheckStrokeIcon(size = 15.dp, tint = MaterialTheme.colorScheme.onPrimary)
                                        isRest -> CrescentMoonIcon(size = 15.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    }
                                }
                                Text(
                                    text = dayInitial,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isToday) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                if (anyMomentsThisWeek) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (hadMoments) MaterialTheme.colorScheme.tertiary
                                                else Color.Transparent
                                            )
                                    )
                                }
                            }
                        }
                    }

                    if (anyMomentsThisWeek) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary)
                            )
                            Text(
                                text = stringResource(R.string.home_dot_legend),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!state.isFreeToday) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(onClick = { showRestDayConfirm = true }) {
                        Text(
                            text = stringResource(R.string.home_rest_day_link),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Multi-format responsive studio composition:
    // - Wide / Landscape / Tablet / Open Foldable -> side-by-side panoramic world + calm paper column
    // - Portrait / Tall 20:9+ -> proportional full-bleed hero + scrollable warm paper cards
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideStudio = maxWidth >= 600.dp || maxWidth > maxHeight
        if (isWideStudio) {
            Row(modifier = Modifier.fillMaxSize()) {
                heroBlock(
                    Modifier
                        .weight(1.22f)
                        .fillMaxHeight(),
                    true
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(scrollState)
                        .statusBarsPadding()
                ) {
                    paperBlock(Modifier.fillMaxWidth())
                }
            }
        } else {
            val heroHeight = (maxHeight * 0.54f).coerceIn(430.dp, 535.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                heroBlock(
                    Modifier
                        .fillMaxWidth()
                        .height(heroHeight),
                    false
                )
                paperBlock(Modifier.fillMaxWidth())
            }
        }
    }
}
