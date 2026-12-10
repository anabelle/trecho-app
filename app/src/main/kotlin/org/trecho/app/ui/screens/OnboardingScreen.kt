package org.trecho.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.trecho.app.R
import org.trecho.app.domain.InstalledAppInfo
import org.trecho.app.domain.TrechoState
import org.trecho.app.domain.stepsToWalkMinutes
import org.trecho.app.ui.components.AccessibilityDisclosureDialog
import org.trecho.app.ui.components.AppIconBadge
import org.trecho.app.ui.components.ArrowBackIcon
import org.trecho.app.ui.components.CheckStrokeIcon
import org.trecho.app.ui.components.DEFAULT_WALK_PRESETS
import org.trecho.app.ui.components.SearchStrokeIcon
import org.trecho.app.ui.components.ZAxisWalkScene
import org.trecho.app.ui.components.formatNumber
import org.trecho.app.ui.components.rememberWalkProgressAnimation

private enum class OnboardingDisclosure {
    USAGE,
    OVERLAY,
    ACCESSIBILITY
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    state: TrechoState,
    installedApps: List<InstalledAppInfo>,
    hasActivityPermission: Boolean,
    hasNotificationPermission: Boolean,
    hasAccessibilityPermission: Boolean,
    hasUsageAccess: Boolean = hasAccessibilityPermission,
    hasOverlayPermission: Boolean = hasAccessibilityPermission,
    needsTwoStepPauseGrant: Boolean = false,
    onSelectGoal: (Int) -> Unit,
    onToggleApp: (String, Boolean) -> Unit,
    onRequestActivityPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit = onOpenAccessibilitySettings,
    onOpenOverlaySettings: () -> Unit = onOpenAccessibilitySettings,
    onFinish: () -> Unit,
    languageOfferText: String? = null,
    onAcceptLanguageOffer: () -> Unit = {},
    onDismissLanguageOffer: () -> Unit = {}
) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    var activeDisclosure by remember { mutableStateOf<OnboardingDisclosure?>(null) }

    BackHandler(enabled = step > 1) {
        step = (step - 1).coerceAtLeast(1)
    }

    activeDisclosure?.let { kind ->
        when (kind) {
            OnboardingDisclosure.USAGE -> AccessibilityDisclosureDialog(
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
            OnboardingDisclosure.OVERLAY -> AccessibilityDisclosureDialog(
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
            OnboardingDisclosure.ACCESSIBILITY -> AccessibilityDisclosureDialog(
                showRestrictedTip = true,
                onAccept = {
                    activeDisclosure = null
                    onOpenAccessibilitySettings()
                },
                onDismiss = { activeDisclosure = null }
            )
        }
    }

    if (step == 1) {
        val anim = rememberWalkProgressAnimation(
            targetProgress = 0.58f,
            animateFromZero = true,
            animationKey = "onb_welcome"
        )
        Box(modifier = Modifier.fillMaxSize()) {
            ZAxisWalkScene(
                progress = anim,
                targetProgress = 0.58f,
                modifier = Modifier.fillMaxSize(),
                showBottomScrim = true
            )
            // Soft paper-colored haze behind the headline so dark text stays readable
            // over both the bright sky and the tree canopy.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0xFFF6F2EA).copy(alpha = 0.94f),
                            0.6f to Color(0xFFF6F2EA).copy(alpha = 0.78f),
                            1f to Color(0xFFF6F2EA).copy(alpha = 0f)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF1A2B2A)
                    )
                    Text(
                        text = stringResource(R.string.onb_1_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color(0xFF141E1E),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.onb_1_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFF1E3231),
                        textAlign = TextAlign.Center
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (languageOfferText != null) {
                        // Phone in one language, region in another (e.g. English phone in Colombia).
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = onAcceptLanguageOffer,
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFFCFBF7).copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, Color(0xFF181E1D))
                            ) {
                                Text(
                                    text = languageOfferText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF181E1D),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                )
                            }
                            TextButton(onClick = onDismissLanguageOffer) {
                                Text(
                                    text = stringResource(R.string.onb_language_offer_dismiss),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFF6F2EA)
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.onb_1_seal),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFF6F2EA).copy(alpha = 0.88f)
                    )
                    Button(
                        onClick = { step = 2 },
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
                            text = stringResource(R.string.onb_start),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
        return
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            OnboardingStepHeader(
                currentStep = step,
                totalSteps = 4,
                onBack = { step = (step - 1).coerceAtLeast(1) }
            )
            when (step) {
                2 -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.onb_2_title),
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Text(
                            text = stringResource(R.string.onb_2_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))

                        DEFAULT_WALK_PRESETS.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { preset ->
                                    val isSelected = state.dailyGoal == preset.steps
                                    Surface(
                                        onClick = { onSelectGoal(preset.steps) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(24.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        shadowElevation = if (isSelected) 0.dp else 1.5.dp,
                                        border = if (isSelected) {
                                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        } else {
                                            null
                                        }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(preset.labelRes),
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = stepsToWalkMinutes(preset.steps).let { minutes ->
                                                    pluralStringResource(R.plurals.approx_min, minutes, minutes)
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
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
                    }

                    Button(
                        onClick = { step = 3 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Text(stringResource(R.string.onb_next))
                    }
                }

                3 -> {
                    var appQuery by remember { mutableStateOf("") }
                    var showAllApps by remember { mutableStateOf(false) }

                    val suggestedApps = remember(installedApps) {
                        installedApps.filter { it.isSuggested }
                    }
                    val otherApps = remember(installedApps) {
                        installedApps.filter { !it.isSuggested }
                    }
                    val searchMatches = remember(installedApps, appQuery) {
                        val q = appQuery.trim().lowercase()
                        if (q.isEmpty()) emptyList()
                        else installedApps.filter { it.label.lowercase().contains(q) }
                    }

                    val hasSelectedChatApp = remember(installedApps, state.blockedPackages) {
                        installedApps.any { it.isChatApp && it.packageName in state.blockedPackages }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.onb_3_title),
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Text(
                            text = stringResource(R.string.onb_3_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (state.blockedPackages.isEmpty()) {
                                stringResource(R.string.onb_apps_none_hint)
                            } else {
                                pluralStringResource(
                                    R.plurals.onb_apps_selected_count,
                                    state.blockedPackages.size,
                                    state.blockedPackages.size
                                )
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.blockedPackages.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        if (hasSelectedChatApp) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.apps_chat_caution),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = appQuery,
                            onValueChange = { appQuery = it },
                            placeholder = { Text(stringResource(R.string.apps_search_hint)) },
                            leadingIcon = {
                                SearchStrokeIcon(size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (appQuery.isNotBlank()) {
                            AppChipCloud(searchMatches, state.blockedPackages, onToggleApp)
                        } else {
                            if (suggestedApps.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.apps_section_suggested),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                AppChipCloud(suggestedApps, state.blockedPackages, onToggleApp)
                            }

                            if (otherApps.isNotEmpty()) {
                                val effectiveShowAll = showAllApps || suggestedApps.isEmpty()
                                if (suggestedApps.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { showAllApps = !showAllApps },
                                        shape = RoundedCornerShape(22.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            if (showAllApps) stringResource(R.string.apps_hide_other)
                                            else pluralStringResource(R.plurals.apps_show_all, otherApps.size, otherApps.size)
                                        )
                                    }
                                }
                                if (effectiveShowAll) {
                                    AppChipCloud(otherApps, state.blockedPackages, onToggleApp)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    Button(
                        onClick = { step = 4 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Text(
                            stringResource(
                                if (state.blockedPackages.isEmpty()) R.string.onb_skip_for_now
                                else R.string.onb_next
                            )
                        )
                    }
                }

                else -> {
                    val allEssentialGranted = hasActivityPermission && hasAccessibilityPermission
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.onb_4_title),
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Text(
                            text = stringResource(R.string.onb_4_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))

                        PermissionCard(
                            title = stringResource(R.string.onb_perm_steps_title),
                            subtitle = stringResource(R.string.onb_perm_steps_sub),
                            actionLabel = stringResource(R.string.onb_perm_allow),
                            granted = hasActivityPermission,
                            onClick = onRequestActivityPermission
                        )
                        PermissionCard(
                            title = stringResource(R.string.onb_perm_notif_title),
                            subtitle = stringResource(R.string.onb_perm_notif_sub),
                            actionLabel = stringResource(R.string.onb_perm_allow),
                            granted = hasNotificationPermission,
                            onClick = onRequestNotificationPermission
                        )
                        if (needsTwoStepPauseGrant) {
                            PermissionCard(
                                title = stringResource(R.string.onb_perm_usage_title),
                                subtitle = stringResource(R.string.onb_perm_usage_sub),
                                actionLabel = stringResource(R.string.onb_perm_turn_on),
                                granted = hasUsageAccess,
                                onClick = { activeDisclosure = OnboardingDisclosure.USAGE }
                            )
                            PermissionCard(
                                title = stringResource(R.string.onb_perm_overlay_title),
                                subtitle = stringResource(R.string.onb_perm_overlay_sub),
                                actionLabel = stringResource(R.string.onb_perm_turn_on),
                                granted = hasOverlayPermission,
                                onClick = { activeDisclosure = OnboardingDisclosure.OVERLAY }
                            )
                        } else {
                            PermissionCard(
                                title = stringResource(R.string.onb_perm_acc_title),
                                subtitle = stringResource(R.string.onb_perm_acc_sub),
                                actionLabel = stringResource(R.string.onb_perm_turn_on),
                                granted = hasAccessibilityPermission,
                                onClick = { activeDisclosure = OnboardingDisclosure.ACCESSIBILITY }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!allEssentialGranted) {
                            Text(
                                text = stringResource(R.string.onb_perm_missing_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        Button(
                            onClick = onFinish,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Text(
                                stringResource(
                                    if (allEssentialGranted) R.string.onb_done else R.string.onb_done_later
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppChipCloud(
    apps: List<InstalledAppInfo>,
    blockedPackages: Set<String>,
    onToggleApp: (String, Boolean) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        apps.forEach { app ->
            val selected = app.packageName in blockedPackages
            FilterChip(
                selected = selected,
                onClick = { onToggleApp(app.packageName, !selected) },
                leadingIcon = {
                    AppIconBadge(
                        packageName = app.packageName,
                        label = app.label,
                        size = 20.dp
                    )
                },
                label = { Text(app.label) },
                shape = RoundedCornerShape(50)
            )
        }
    }
}

@Composable
private fun OnboardingStepHeader(
    currentStep: Int,
    totalSteps: Int,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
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
            text = stringResource(R.string.step_progress, currentStep, totalSteps),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (!granted) onClick() },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = if (granted) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CheckStrokeIcon(size = 14.dp, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.onb_perm_done),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
