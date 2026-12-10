package org.trecho.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.trecho.app.domain.AppLanguages
import org.trecho.app.domain.InstalledAppInfo
import org.trecho.app.domain.ProtectedApps
import org.trecho.app.service.LiveStepSyncEffect
import org.trecho.app.service.PermissionHelper
import org.trecho.app.service.TrechoNotifications
import org.trecho.app.service.TrechoStepService
import org.trecho.app.ui.screens.AppsScreen
import org.trecho.app.ui.screens.DiaryScreen
import org.trecho.app.ui.screens.HomeScreen
import org.trecho.app.ui.screens.OnboardingScreen
import org.trecho.app.ui.screens.SettingsScreen
import org.trecho.app.ui.theme.TrechoTheme

private enum class TrechoRoute {
    HOME,
    APPS,
    DIARY,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as TrechoApplication
        val repo = app.repository

        setContent {
            val state by repo.state.collectAsState()
            val sceneDebug by app.sceneDebugOverride.collectAsState()
            TrechoTheme(dynamicColor = state.useDynamicColor) {
                // Saveable: changing the language recreates the activity; stay on the same screen.
                var route by rememberSaveable { mutableStateOf(TrechoRoute.HOME) }
                var languageTag by remember { mutableStateOf(AppLocale.current(this)) }
                var languageOfferDismissed by remember { mutableStateOf(AppLocale.isOfferDismissed(this)) }
                val languageOfferTag = remember(languageTag, languageOfferDismissed) {
                    if (languageTag != null || languageOfferDismissed) null
                    else AppLanguages.suggestionFor(AppLocale.systemLocale(), AppLocale.regionCountry(this))
                }
                val setLanguage: (String?) -> Unit = { tag ->
                    AppLocale.set(this, tag)
                    languageTag = AppLocale.current(this)
                }
                var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
                var hasActivityPerm by remember { mutableStateOf(TrechoStepService.hasActivityRecognition(this)) }
                var hasNotifPerm by remember { mutableStateOf(TrechoNotifications.canPostNotifications(this)) }
                var hasAccPerm by remember { mutableStateOf(PermissionHelper.isAccessibilityEnabled(this)) }
                var hasUsagePerm by remember { mutableStateOf(PermissionHelper.hasUsageAccess(this)) }
                var hasOverlayPerm by remember { mutableStateOf(PermissionHelper.hasOverlayPermission(this)) }
                val needsTwoStepPause = PermissionHelper.needsTwoStepPauseGrant

                LiveStepSyncEffect(repository = repo, enabled = hasActivityPerm)

                val refreshSystemState: () -> Unit = {
                    repo.refreshState()
                    hasActivityPerm = TrechoStepService.hasActivityRecognition(this)
                    hasNotifPerm = TrechoNotifications.canPostNotifications(this)
                    hasAccPerm = PermissionHelper.isAccessibilityEnabled(this)
                    hasUsagePerm = PermissionHelper.hasUsageAccess(this)
                    hasOverlayPerm = PermissionHelper.hasOverlayPermission(this)
                    languageTag = AppLocale.current(this)
                    // Starts for step counting and/or for the pause detector (checks both itself).
                    TrechoStepService.startIfPermitted(this)
                }

                LaunchedEffect(Unit) {
                    installedApps = ProtectedApps.loadSelectableUserApps(this@MainActivity)
                    refreshSystemState()
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            refreshSystemState()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                var activityPermAskedAtMs by remember { mutableLongStateOf(0L) }
                val activityPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    // A denial that comes back instantly means Android won't show the dialog anymore
                    // ("don't ask again", or OEM skins like HyperOS): send the user to the app's settings.
                    if (!granted && System.currentTimeMillis() - activityPermAskedAtMs < 600) {
                        PermissionHelper.openAppDetailsSettings(this)
                    }
                    refreshSystemState()
                }
                val requestActivityPermission: () -> Unit = {
                    activityPermAskedAtMs = System.currentTimeMillis()
                    activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }

                val notifPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) {
                    refreshSystemState()
                }

                if (!state.onboardingCompleted) {
                    OnboardingScreen(
                        state = state,
                        installedApps = installedApps,
                        hasActivityPermission = hasActivityPerm,
                        hasNotificationPermission = hasNotifPerm,
                        hasAccessibilityPermission = hasAccPerm,
                        hasUsageAccess = hasUsagePerm,
                        hasOverlayPermission = hasOverlayPerm,
                        needsTwoStepPauseGrant = needsTwoStepPause,
                        onSelectGoal = { repo.setDailyGoal(it) },
                        onToggleApp = { pkg, blocked -> repo.setAppBlocked(pkg, blocked) },
                        onRequestActivityPermission = requestActivityPermission,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                refreshSystemState()
                            }
                        },
                        onOpenAccessibilitySettings = {
                            PermissionHelper.openAccessibilitySettings(this)
                        },
                        onOpenUsageAccessSettings = {
                            PermissionHelper.openUsageAccessSettings(this)
                        },
                        onOpenOverlaySettings = {
                            PermissionHelper.openOverlaySettings(this)
                        },
                        onFinish = {
                            repo.completeOnboarding()
                            refreshSystemState()
                        },
                        languageOfferText = languageOfferTag?.let {
                            AppLocale.stringIn(this, it, R.string.onb_language_offer)
                        },
                        onAcceptLanguageOffer = { languageOfferTag?.let(setLanguage) },
                        onDismissLanguageOffer = {
                            AppLocale.dismissOffer(this)
                            languageOfferDismissed = true
                        }
                    )
                } else {
                    BackHandler(enabled = route != TrechoRoute.HOME) {
                        route = TrechoRoute.HOME
                    }

                    when (route) {
                        TrechoRoute.HOME -> HomeScreen(
                            state = state,
                            installedApps = installedApps,
                            hasAccessibilityPermission = hasAccPerm,
                            hasUsageAccess = hasUsagePerm,
                            hasOverlayPermission = hasOverlayPerm,
                            needsTwoStepPauseGrant = needsTwoStepPause,
                            hasActivityPermission = hasActivityPerm,
                            onRequestActivityPermission = requestActivityPermission,
                            sceneDebug = sceneDebug,
                            onOpenSettings = { route = TrechoRoute.SETTINGS },
                            onOpenApps = { route = TrechoRoute.APPS },
                            onOpenDiary = { route = TrechoRoute.DIARY },
                            onOpenAccessibilitySettings = {
                                PermissionHelper.openAccessibilitySettings(this)
                            },
                            onOpenUsageAccessSettings = {
                                PermissionHelper.openUsageAccessSettings(this)
                            },
                            onOpenOverlaySettings = {
                                PermissionHelper.openOverlaySettings(this)
                            },
                            onCancelEmergency = { repo.cancelActiveEmergency() },
                            onRespondStreak = { raise -> repo.respondToStreakPrompt(raise) },
                            onSetRestDayToday = { rest -> repo.setRestDayToday(rest) }
                        )

                        TrechoRoute.APPS -> AppsScreen(
                            state = state,
                            installedApps = installedApps,
                            onToggleApp = { pkg, blocked -> repo.setAppBlocked(pkg, blocked) },
                            onBack = { route = TrechoRoute.HOME }
                        )

                        TrechoRoute.DIARY -> DiaryScreen(
                            state = state,
                            onBack = { route = TrechoRoute.HOME }
                        )

                        TrechoRoute.SETTINGS -> SettingsScreen(
                            state = state,
                            hasActivityPermission = hasActivityPerm,
                            hasAccessibilityPermission = hasAccPerm,
                            hasUsageAccess = hasUsagePerm,
                            hasOverlayPermission = hasOverlayPerm,
                            needsTwoStepPauseGrant = needsTwoStepPause,
                            onRequestActivityPermission = requestActivityPermission,
                            onSetGoal = { repo.setDailyGoal(it) },
                            onSetResetHour = { repo.setResetHour(it) },
                            onSetSessionBreakMinutes = { repo.setSessionBreakMinutes(it) },
                            onSetRestDayToday = { repo.setRestDayToday(it) },
                            onSetUseDynamicColor = { repo.setUseDynamicColor(it) },
                            onOpenApps = { route = TrechoRoute.APPS },
                            onOpenAccessibilitySettings = {
                                PermissionHelper.openAccessibilitySettings(this)
                            },
                            onOpenUsageAccessSettings = {
                                PermissionHelper.openUsageAccessSettings(this)
                            },
                            onOpenOverlaySettings = {
                                PermissionHelper.openOverlaySettings(this)
                            },
                            onOpenBatterySettings = {
                                PermissionHelper.openBatterySettings(this)
                            },
                            currentLanguageTag = languageTag,
                            onSetLanguage = setLanguage,
                            onDebugAddSteps = { repo.addSimulatedSteps(it) },
                            onDebugSimulateReboot = { repo.simulateSensorReboot() },
                            onDebugNextDay = { repo.simulateNextDay() },
                            onDebugSevenDayStreak = {
                                repo.simulateSevenDayStreak()
                                route = TrechoRoute.HOME
                            },
                            onDebugPreviewPause = {
                                val samplePkg = state.blockedPackages.firstOrNull() ?: "com.example.demo"
                                val sampleLabel = installedApps
                                    .firstOrNull { it.packageName == samplePkg }
                                    ?.label ?: "Instagram"
                                val intent = Intent(this, LockActivity::class.java).apply {
                                    putExtra(LockActivity.EXTRA_PACKAGE_NAME, samplePkg)
                                    putExtra(LockActivity.EXTRA_APP_LABEL, sampleLabel)
                                }
                                startActivity(intent)
                            },
                            onDebugSessionBreak = {
                                repo.triggerSessionBreak()
                                val samplePkg = state.blockedPackages.firstOrNull() ?: "com.example.demo"
                                val sampleLabel = installedApps
                                    .firstOrNull { it.packageName == samplePkg }
                                    ?.label ?: "Instagram"
                                val intent = Intent(this, LockActivity::class.java).apply {
                                    putExtra(LockActivity.EXTRA_PACKAGE_NAME, samplePkg)
                                    putExtra(LockActivity.EXTRA_APP_LABEL, sampleLabel)
                                }
                                startActivity(intent)
                            },
                            sceneDebug = sceneDebug,
                            onUpdateSceneDebug = { app.sceneDebugOverride.value = it },
                            onBack = { route = TrechoRoute.HOME }
                        )
                    }
                }
            }
        }
    }
}
