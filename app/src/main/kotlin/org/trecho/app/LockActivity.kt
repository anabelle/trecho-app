package org.trecho.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.trecho.app.domain.TrechoState
import org.trecho.app.domain.stepsToWalkMinutes
import org.trecho.app.service.LiveStepSyncEffect
import org.trecho.app.service.TrechoStepService
import org.trecho.app.ui.components.AbetoHardShadowChip
import org.trecho.app.ui.components.AbetoInk
import org.trecho.app.ui.components.AbetoPaper
import org.trecho.app.ui.components.AbetoSage
import org.trecho.app.ui.components.AbetoStatusPill
import org.trecho.app.ui.components.AbetoTerracotta
import org.trecho.app.ui.components.AppIconBadge
import org.trecho.app.ui.components.CelOutlinedText
import org.trecho.app.ui.components.CheckStrokeIcon
import org.trecho.app.ui.components.SceneDebugOverride
import org.trecho.app.ui.components.ZAxisWalkScene
import org.trecho.app.ui.components.formatNumber
import org.trecho.app.ui.components.rememberDailySceneSpec
import org.trecho.app.ui.components.rememberWalkProgressAnimation
import org.trecho.app.ui.components.rememberWalkStepsAnimation
import org.trecho.app.ui.theme.BricolageFamily
import org.trecho.app.ui.theme.TrechoTheme
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val BREATH_MS = 10_000
private const val INHALE_FRACTION = 0.4f

private enum class EmergencySheetStage {
    CHOOSE,
    BREATHE,
    CONFIRM
}

class LockActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private var targetPackage by mutableStateOf("")
    private var appLabel by mutableStateOf("App")
    private var intentVersion by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyIntent(intent)

        val app = application as TrechoApplication
        val repo = app.repository

        setContent {
            val state by repo.state.collectAsState()
            val sceneDebug by app.sceneDebugOverride.collectAsState()
            LiveStepSyncEffect(
                repository = repo,
                enabled = TrechoStepService.hasActivityRecognition(this)
            )
            TrechoTheme(dynamicColor = state.useDynamicColor) {
                val view = LocalView.current
                val wasPauseRequiredOnEntry = remember(intentVersion) { state.isPauseRequiredNow }
                val wasSessionBreakOnEntry = remember(intentVersion) { state.activeSessionBreak != null && state.isGoalMet }
                var celebratingUnlock by remember(intentVersion) { mutableStateOf(false) }

                LaunchedEffect(state.isPauseRequiredNow, state.isRestDayToday, intentVersion) {
                    if (!state.isPauseRequiredNow) {
                        if (wasPauseRequiredOnEntry && !state.isRestDayToday) {
                            celebratingUnlock = true
                            val hapticConst = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                HapticFeedbackConstants.CONFIRM
                            } else {
                                HapticFeedbackConstants.LONG_PRESS
                            }
                            view.performHapticFeedback(hapticConst)
                            delay(145L)
                            view.performHapticFeedback(hapticConst)
                            delay(1_600L)
                            launchUnlockedApp(targetPackage)
                            finish()
                        } else {
                            finish()
                        }
                    }
                }

                BackHandler {
                    repo.recordWentBack()
                    navigateToHomeLauncher()
                }

                PauseScreenContent(
                    packageName = targetPackage,
                    appLabel = appLabel,
                    intentVersion = intentVersion,
                    state = state,
                    sceneDebug = sceneDebug,
                    isSessionBreakMode = wasSessionBreakOnEntry || (state.isGoalMet && state.activeSessionBreak != null),
                    isCelebrating = celebratingUnlock,
                    onGoBack = {
                        repo.recordWentBack()
                        navigateToHomeLauncher()
                    },
                    onConfirmMoment = { minutes, note ->
                        val pkg = targetPackage
                        if (pkg.isNotBlank()) {
                            repo.grantEmergencyUnlock(
                                packageName = pkg,
                                appLabel = appLabel,
                                durationMinutes = minutes,
                                note = note
                            )
                            launchUnlockedApp(pkg)
                        }
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isFinishing) {
            finish()
        }
    }

    private fun applyIntent(newIntent: Intent?) {
        targetPackage = newIntent?.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        appLabel = newIntent?.getStringExtra(EXTRA_APP_LABEL) ?: "App"
        intentVersion += 1
    }

    private fun navigateToHomeLauncher() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    private fun launchUnlockedApp(pkg: String) {
        if (pkg.isBlank()) return
        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        if (launchIntent != null) {
            runCatching { startActivity(launchIntent) }
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_LABEL = "extra_app_label"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PauseScreenContent(
    packageName: String,
    appLabel: String,
    intentVersion: Int,
    state: TrechoState,
    sceneDebug: SceneDebugOverride,
    isSessionBreakMode: Boolean,
    isCelebrating: Boolean,
    onGoBack: () -> Unit,
    onConfirmMoment: (Int, String) -> Unit
) {
    var showMomentSheet by remember(intentVersion) { mutableStateOf(false) }
    val sceneSpec = rememberDailySceneSpec(state.logicalDate, sceneDebug)

    val activeBreak = state.activeSessionBreak
    val displayTargetSteps = if (isSessionBreakMode) {
        activeBreak?.targetSteps ?: TrechoState.SESSION_BREAK_STEPS
    } else {
        state.dailyGoal
    }
    val displayCurrentSteps = if (isSessionBreakMode) {
        if (isCelebrating) displayTargetSteps else (activeBreak?.stepsDone(state.stepsToday) ?: 0)
    } else {
        state.stepsToday
    }
    val displayProgress = if (isCelebrating) {
        1f
    } else if (isSessionBreakMode) {
        activeBreak?.progressFraction(state.stepsToday) ?: 0f
    } else {
        state.progressFraction
    }
    val displayRemainingMinutes = if (isSessionBreakMode) {
        val rem = activeBreak?.remainingSteps(state.stepsToday) ?: TrechoState.SESSION_BREAK_STEPS
        stepsToWalkMinutes(rem)
    } else {
        state.remainingWalkMinutes
    }

    // Live 0 -> currentProgress entrance once per pause, then smooth real-time step increments
    val animProgress = rememberWalkProgressAnimation(
        targetProgress = displayProgress,
        animateFromZero = true,
        animationKey = intentVersion
    )
    val animatedSteps = rememberWalkStepsAnimation(
        targetSteps = displayCurrentSteps,
        animateFromZero = true,
        animationKey = intentVersion
    )
    val pctInt = (animProgress * 100f).roundToInt().coerceIn(0, 100)

    if (showMomentSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var stage by remember { mutableStateOf(EmergencySheetStage.CHOOSE) }
        var chosenMinutes by remember { mutableIntStateOf(5) }
        var note by remember { mutableStateOf("") }
        val breathAnim = remember { Animatable(0f) }

        LaunchedEffect(stage) {
            if (stage == EmergencySheetStage.BREATHE) {
                breathAnim.snapTo(0f)
                breathAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = BREATH_MS, easing = LinearEasing)
                )
                stage = EmergencySheetStage.CONFIRM
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showMomentSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (stage) {
                    EmergencySheetStage.CHOOSE -> {
                        Text(
                            text = stringResource(R.string.sheet_intent_title, appLabel),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.sheet_intent_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(5, 15).forEach { mins ->
                                val isSelected = chosenMinutes == mins
                                Surface(
                                    onClick = { chosenMinutes = mins },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.background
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
                                    Box(
                                        modifier = Modifier.padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = "$mins min", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = note,
                            onValueChange = { if (it.length <= 60) note = it },
                            placeholder = { Text(stringResource(R.string.sheet_note_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { stage = EmergencySheetStage.BREATHE },
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text(stringResource(R.string.sheet_breathe_cta))
                        }

                        OutlinedButton(
                            onClick = { showMomentSheet = false },
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text(stringResource(R.string.sheet_later))
                        }
                    }

                    EmergencySheetStage.BREATHE -> {
                        val p = breathAnim.value
                        val isInhaling = p < INHALE_FRACTION
                        val totalSeconds = BREATH_MS / 1000
                        val secondsRemaining = ceil((1f - p) * totalSeconds).toInt().coerceIn(1, totalSeconds)
                        // 10 s = one sec's measured dose (PNAS 2023): 4 s in, 6 s slower out
                        val circleScale = if (isInhaling) {
                            0.82f + (p / INHALE_FRACTION) * 0.30f
                        } else {
                            1.12f - ((p - INHALE_FRACTION) / (1f - INHALE_FRACTION)) * 0.24f
                        }

                        Text(
                            text = stringResource(
                                if (isInhaling) R.string.sheet_inhale else R.string.sheet_exhale
                            ),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(6.dp))

                        val ringColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.primaryContainer
                        Box(
                            modifier = Modifier.size(124.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .scale(circleScale)
                                    .background(trackColor.copy(alpha = 0.72f), CircleShape)
                            )
                            Canvas(modifier = Modifier.size(114.dp)) {
                                val strokePx = 4.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                                    size = Size(size.width - strokePx, size.height - strokePx)
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * p,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                                    size = Size(size.width - strokePx, size.height - strokePx)
                                )
                            }
                            Text(
                                text = secondsRemaining.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { showMomentSheet = false },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.sheet_later))
                        }
                    }

                    EmergencySheetStage.CONFIRM -> {
                        Text(
                            text = stringResource(R.string.sheet_confirm_title, appLabel),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        // Choice architecture (PNAS 2023): explicit calm "go back" agency as primary button
                        Button(
                            onClick = {
                                showMomentSheet = false
                                onGoBack()
                            },
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.sheet_confirm_cancel),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        // Opening stays clearly tappable while keeping "Go back" as the big primary option
                        OutlinedButton(
                            onClick = {
                                showMomentSheet = false
                                onConfirmMoment(chosenMinutes, note)
                            },
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = pluralStringResource(R.plurals.sheet_confirm_open, chosenMinutes, appLabel, chosenMinutes),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    val cueText = when {
        displayProgress <= 0.01f -> stringResource(R.string.cue_start)
        displayProgress < 0.45f -> stringResource(R.string.cue_early)
        displayProgress < 0.80f -> stringResource(R.string.cue_halfway)
        else -> stringResource(R.string.cue_almost)
    }

    // FULL-BLEED EDGE-TO-EDGE MULTI-FORMAT 2.5D WORLD (portrait, landscape, tablet, foldable, square!)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight

        ZAxisWalkScene(
            progress = animProgress,
            targetProgress = displayProgress,
            modifier = Modifier.fillMaxSize(),
            sceneSpec = sceneSpec,
            isCelebrating = isCelebrating,
            showBottomScrim = !isLandscape,
            showLeftScrim = isLandscape,
            showTopSkyScrim = false,
            horizontalFocalShiftFraction = if (isLandscape) 0.08f else 0f
        )

        val statusPillText = if (isSessionBreakMode) {
            if (state.sessionBreakMinutes > 0) {
                pluralStringResource(
                    R.plurals.pause_break_after_min,
                    state.sessionBreakMinutes,
                    state.sessionBreakMinutes,
                    displayRemainingMinutes
                )
            } else {
                pluralStringResource(R.plurals.pause_break_body, displayRemainingMinutes, displayRemainingMinutes)
            }
        } else {
            pluralStringResource(R.plurals.pause_body, displayRemainingMinutes, displayRemainingMinutes)
        }

        if (isLandscape) {
            // Deliberate Landscape Panorama composition: HUD anchored cleanly to the left third
            // while the right two-thirds frame the unobstructed hillside path & walker.
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.43f)
                    .widthIn(min = 290.dp, max = 380.dp)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AbetoHardShadowChip(
                        shape = RoundedCornerShape(50),
                        shadowOffset = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppIconBadge(packageName = packageName, label = appLabel, size = 20.dp)
                            Text(
                                text = stringResource(
                                    if (isSessionBreakMode) R.string.pause_break_headline else R.string.pause_headline,
                                    appLabel
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = AbetoInk
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CelOutlinedText(
                            text = formatNumber(animatedSteps),
                            style = androidx.compose.ui.text.TextStyle(
                                fontFamily = BricolageFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 44.sp,
                                lineHeight = 46.sp,
                                letterSpacing = (-1.1).sp
                            ),
                            fillColor = AbetoPaper,
                            outlineColor = AbetoInk,
                            strokeWidth = 4.6.dp,
                            shadowOffsetX = 2.dp,
                            shadowOffsetY = 2.5.dp
                        )
                        CelOutlinedText(
                            text = stringResource(R.string.steps_goal_suffix, formatNumber(displayTargetSteps)),
                            style = androidx.compose.ui.text.TextStyle(
                                fontFamily = BricolageFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                lineHeight = 22.sp,
                                letterSpacing = (-0.4).sp
                            ),
                            fillColor = Color(0xFFF3EFE6),
                            outlineColor = AbetoInk,
                            strokeWidth = 3.dp,
                            shadowOffsetX = 1.5.dp,
                            shadowOffsetY = 2.dp,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    if (isCelebrating) {
                        AbetoHardShadowChip(
                            shape = RoundedCornerShape(50),
                            shadowOffset = 2.dp,
                            containerColor = AbetoSage
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                CheckStrokeIcon(size = 15.dp, tint = AbetoPaper)
                                val titleRes = if (isSessionBreakMode) R.string.celebrate_break_title else R.string.celebrate_pause_title
                                Text(
                                    text = "${stringResource(titleRes)} · ${stringResource(R.string.celebrate_pause_opening, appLabel)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = AbetoPaper
                                )
                            }
                        }
                    } else {
                        AbetoStatusPill(
                            text = statusPillText,
                            dotColor = AbetoTerracotta
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                                .background(if (isCelebrating) Color(0xFF7BC9A4) else Color(0xFFE46743))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = cueText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF6F2EA).copy(alpha = 0.92f)
                        )
                        Text(
                            text = "$pctInt%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF6F2EA)
                        )
                    }
                    Button(
                        onClick = onGoBack,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFCFBF7),
                            contentColor = Color(0xFF181E1D)
                        ),
                        border = BorderStroke(1.5.dp, Color(0xFF181E1D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.pause_primary),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (!isCelebrating) {
                        TextButton(
                            onClick = { showMomentSheet = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.pause_secondary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF6F2EA).copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }
        } else {
            // Portrait / Square / Tall composition: top open-sky HUD + grounded bottom action bar
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
            // Top editorial HUD floating over open turquoise sky — high-contrast cel-shaded & pill-backed
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Crisp Abeto-style ink-outlined app pill with hard shadow
                AbetoHardShadowChip(
                    shape = RoundedCornerShape(50),
                    shadowOffset = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppIconBadge(
                            packageName = packageName,
                            label = appLabel,
                            size = 22.dp
                        )
                        Text(
                            text = stringResource(
                                if (isSessionBreakMode) R.string.pause_break_headline else R.string.pause_headline,
                                appLabel
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = AbetoInk
                        )
                    }
                }

                // Sculptural cel-shaded ivory numerals with crisp dark-ink outline (>16:1 contrast over sky & clouds)
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CelOutlinedText(
                        text = formatNumber(animatedSteps),
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = BricolageFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 50.sp,
                            lineHeight = 52.sp,
                            letterSpacing = (-1.2).sp
                        ),
                        fillColor = AbetoPaper,
                        outlineColor = AbetoInk,
                        strokeWidth = 5.dp,
                        shadowOffsetX = 2.5.dp,
                        shadowOffsetY = 3.dp
                    )
                    CelOutlinedText(
                        text = stringResource(R.string.steps_goal_suffix, formatNumber(displayTargetSteps)),
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = BricolageFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            lineHeight = 24.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        fillColor = Color(0xFFF3EFE6),
                        outlineColor = AbetoInk,
                        strokeWidth = 3.4.dp,
                        shadowOffsetX = 1.5.dp,
                        shadowOffsetY = 2.dp,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }

                // Astigmatism-proof solid warm-ivory pill subheading (flips to sage celebration on completion!)
                if (isCelebrating) {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() + scaleIn(initialScale = 0.92f)
                    ) {
                        AbetoHardShadowChip(
                            shape = RoundedCornerShape(50),
                            shadowOffset = 2.5.dp,
                            containerColor = AbetoSage
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CheckStrokeIcon(size = 16.dp, tint = AbetoPaper)
                                val titleRes = if (isSessionBreakMode) R.string.celebrate_break_title else R.string.celebrate_pause_title
                                Text(
                                    text = "${stringResource(titleRes)} · ${stringResource(R.string.celebrate_pause_opening, appLabel)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = AbetoPaper
                                )
                            }
                        }
                    }
                } else {
                    AbetoStatusPill(
                        text = statusPillText,
                        dotColor = AbetoTerracotta
                    )
                }
            }

            // Bottom floating HUD directly over the lower scrim (no boxed card!)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                                    if (isCelebrating) Color(0xFF7BC9A4) else Color(0xFFE46743)
                                )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = cueText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF6F2EA).copy(alpha = 0.90f)
                        )
                        Text(
                            text = "$pctInt%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF6F2EA)
                        )
                    }
                }

                Button(
                    onClick = onGoBack,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFCFBF7),
                        contentColor = Color(0xFF181E1D)
                    ),
                    border = BorderStroke(1.5.dp, Color(0xFF181E1D)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = stringResource(R.string.pause_primary),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (!isCelebrating) {
                    TextButton(
                        onClick = { showMomentSheet = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.pause_secondary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF6F2EA).copy(alpha = 0.92f)
                        )
                    }
                } else {
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
        }
    }
}
