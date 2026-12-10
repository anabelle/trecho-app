package org.trecho.app.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import org.trecho.app.R
import org.trecho.app.domain.DailySceneEngine
import org.trecho.app.domain.DailySceneSpec
import org.trecho.app.domain.SceneAtmosphere
import org.trecho.app.domain.SceneTimeOfDay
import org.trecho.app.domain.ScenicDetail
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Responsive 50Hz handheld gravity sensor returning smooth normalized (x, y) in [-1, 1]
 * for unmistakable, silky 2.5D diorama perspective tilt & parallax.
 * Gently auto-calibrates vertical posture baseline so it feels natural whether walking,
 * sitting, or holding the phone angled down (portrait or landscape).
 */
@Composable
private fun rememberTiltParallax(): State<Offset> {
    val context = LocalContext.current
    val tiltState = remember { mutableStateOf(Offset.Zero) }

    // Listen only while the screen is actually visible. The composition outlives ON_STOP (and the
    // step service keeps the process un-idle), so an always-on 50 Hz gravity listener would keep
    // waking the CPU in the background.
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isStarted = true
                Lifecycle.Event.ON_STOP -> isStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context, isStarted) {
        if (!isStarted) return@DisposableEffect onDispose { }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensor == null) {
            onDispose { }
        } else {
            var smoothX = 0f
            var smoothY = 0f
            var baselineY = 6.2f
            var initialized = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    val gx = values[0]
                    val gy = values[1]
                    if (!initialized) {
                        baselineY = gy.coerceIn(1.5f, 9.2f)
                        initialized = true
                    } else {
                        baselineY += (gy.coerceIn(1.5f, 9.2f) - baselineY) * 0.005f
                    }
                    val targetX = (-gx / 2.2f).coerceIn(-1f, 1f)
                    val targetY = ((gy - baselineY) / 2.2f).coerceIn(-1f, 1f)
                    smoothX += (targetX - smoothX) * 0.18f
                    smoothY += (targetY - smoothY) * 0.18f
                    tiltState.value = Offset(smoothX, smoothY)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            sensorManager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }
    return tiltState
}

/**
 * Animates a progress value smoothly from 0 -> targetProgress ONCE per [animationKey] (screen entry),
 * then smoothly tracks live step increments in place without ever snapping back to 0.
 */
@Composable
fun rememberWalkProgressAnimation(
    targetProgress: Float,
    animateFromZero: Boolean,
    animationKey: Any = Unit
): Float {
    val clamped = targetProgress.coerceIn(0f, 1f)
    val anim = remember { Animatable(if (animateFromZero) 0f else clamped) }
    val playedIntroKey = remember { mutableStateOf<Any?>(null) }

    LaunchedEffect(animationKey, clamped, animateFromZero) {
        if (animateFromZero && playedIntroKey.value != animationKey) {
            playedIntroKey.value = animationKey
            anim.snapTo(0f)
            delay(130L)
            anim.animateTo(
                targetValue = clamped,
                animationSpec = tween(
                    durationMillis = (720 + (clamped * 820)).roundToInt(),
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            anim.animateTo(
                targetValue = clamped,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }
    return anim.value
}

/**
 * Animates the displayed step counter from 0 -> targetSteps ONCE per [animationKey],
 * then ticks upward smoothly in real time as live steps arrive (even beyond the daily goal).
 */
@Composable
fun rememberWalkStepsAnimation(
    targetSteps: Int,
    animateFromZero: Boolean,
    animationKey: Any = Unit
): Int {
    val target = targetSteps.coerceAtLeast(0).toFloat()
    val anim = remember { Animatable(if (animateFromZero) 0f else target) }
    val playedIntroKey = remember { mutableStateOf<Any?>(null) }

    LaunchedEffect(animationKey, target, animateFromZero) {
        if (animateFromZero && playedIntroKey.value != animationKey) {
            playedIntroKey.value = animationKey
            anim.snapTo(0f)
            delay(130L)
            val progressApprox = (target / 2000f).coerceIn(0f, 1f)
            anim.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = (720 + (progressApprox * 820)).roundToInt(),
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            anim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }
    }
    return anim.value.roundToInt()
}

private const val PORT_IMG_W = 1024f
private const val PORT_IMG_H = 1536f
private const val WIDE_IMG_W = 1536f
private const val WIDE_IMG_H = 1024f
private const val CREST_PROGRESS_START = 0.82f
private const val PERSPECTIVE_K = 2.0f

private fun worldProgressToImgV(p: Float, startImgV: Float, crestImgV: Float): Float {
    val pc = p.coerceIn(0f, 1f)
    val u = (1f - pc) / (1f + PERSPECTIVE_K * pc)
    return crestImgV + (startImgV - crestImgV) * u
}

/**
 * Multi-format, full-bleed 2.5D Z-axis perspective scene.
 *
 * - Automatically picks dedicated Portrait (1024x1536) vs Panoramic Wide (1536x1024) art layers
 *   according to the container aspect ratio (portrait phone, 20:9+, square foldable, tablet, landscape).
 * - Supports Rule-of-Thirds focal framing in landscape via [horizontalFocalShiftFraction] so HUD
 *   panels never cover the climbing footpath or walker.
 * - Renders deterministic daily biome, real-sky time-of-day color grading, real lunar phase,
 *   atmosphere (mist, drizzle, breezy petals, fireflies), and combinatorial scenic details.
 */
@Composable
fun ZAxisWalkScene(
    progress: Float,
    targetProgress: Float = progress,
    modifier: Modifier = Modifier,
    sceneSpec: DailySceneSpec = remember { DailySceneEngine.composeForDate(LocalDate.now()) },
    isRestDay: Boolean = false,
    isCelebrating: Boolean = false,
    scrollParallax: Float = 0f,
    showBottomScrim: Boolean = true,
    showLeftScrim: Boolean = false,
    showTopSkyScrim: Boolean = false,
    walkerStartFractionY: Float = 0.84f,
    verticalCropBias: Float = 0.0f,
    horizontalFocalShiftFraction: Float = 0f
) {
    val isDark = isSystemInDarkTheme()
    val cur = progress.coerceIn(0f, 1f)
    val isWalkingNow = abs(cur - targetProgress.coerceIn(0f, 1f)) > 0.0002f

    val tilt by rememberTiltParallax()
    val infinite = rememberInfiniteTransition(label = "zAxisMotion")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient"
    )
    val weatherPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weather"
    )
    val stridePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stride"
    )

    val swayX = sin(ambientPhase) * 0.09f
    val swayY = cos(ambientPhase * 0.7f) * 0.06f

    BoxWithConstraints(
        modifier = modifier.clipToBounds()
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val aspect = if (heightPx > 0f) widthPx / heightPx else 0.56f

        // Deliberate composition swap: wide painted panorama for square/tablet/foldable/landscape!
        val useWidePanorama = aspect >= 0.92f
        val worldImgW = if (useWidePanorama) WIDE_IMG_W else PORT_IMG_W
        val worldImgH = if (useWidePanorama) WIDE_IMG_H else PORT_IMG_H

        val biome = sceneSpec.biome
        val crestImgV = if (useWidePanorama) biome.crestImgVWide else biome.crestImgVPort
        val trackCrestHW = if (useWidePanorama) biome.trackCrestHalfWWide else biome.trackCrestHalfWPort
        val trackBottomHW = if (useWidePanorama) biome.trackBottomHalfWWide else biome.trackBottomHalfWPort

        fun trackHalfWidthFraction(v: Float): Float {
            val t = ((v - crestImgV) / (1.0f - crestImgV)).coerceIn(0f, 1f)
            return trackCrestHW + (trackBottomHW - trackCrestHW) * t
        }

        // Responsive parallax scale (proportional to shortest screen edge so tablets & phones match feel)
        val refSpan = minOf(widthPx, heightPx).coerceAtLeast(360f)
        val pxBase = (tilt.x + swayX) * (refSpan * 0.082f)
        val pyBase = (tilt.y + swayY) * (refSpan * 0.050f) + (scrollParallax.coerceIn(-45f, 45f) * 0.25f)

        // Exact ContentScale.Crop + BiasAlignment projection
        val cropScale = max(widthPx / worldImgW, heightPx / worldImgH)
        val renderedW = worldImgW * cropScale
        val renderedH = worldImgH * cropScale
        val imgLeft = (widthPx - renderedW) * 0.5f
        val effectiveVerticalBias = if (useWidePanorama) verticalCropBias.coerceIn(-0.15f, 0.25f) else verticalCropBias
        val imgTop = (heightPx - renderedH) * ((effectiveVerticalBias + 1f) * 0.5f)
        val cropAlignment = BiasAlignment(0f, effectiveVerticalBias)

        // Rule-of-thirds horizontal shift in landscape (e.g. +0.08f shifts vanishing point right of left HUD)
        val focalShiftPx = (horizontalFocalShiftFraction.coerceIn(-0.12f, 0.12f)) * widthPx

        val crestBaseY = imgTop + crestImgV * renderedH
        val vanishOrigin = TransformOrigin(
            pivotFractionX = 0.5f,
            pivotFractionY = if (heightPx > 0f) crestBaseY / heightPx else crestImgV
        )

        // Generous overscan guarantees zero exposed borders during 3D diorama tilt or Rule-of-Thirds shift
        val baseDolly = if (abs(horizontalFocalShiftFraction) > 0.01f) 1.24f else 1.15f
        val worldDolly = baseDolly + cur * 0.12f
        val worldTransX = pxBase * 0.54f + focalShiftPx
        val worldTransY = pyBase * 0.46f
        val worldRotY = tilt.x * 4.0f
        val worldRotX = -tilt.y * 2.6f
        val camDist = 16f * density.density

        val crestScreenY = crestBaseY + worldTransY

        fun imgVToScreenY(v: Float): Float {
            val baseY = imgTop + v * renderedH
            return crestBaseY + (baseY - crestBaseY) * worldDolly + worldTransY
        }

        val desiredStartY = heightPx * walkerStartFractionY
        val startImgV = ((desiredStartY - imgTop) / renderedH).coerceIn(crestImgV + 0.10f, 0.94f)

        val climbT = (cur / CREST_PROGRESS_START).coerceIn(0f, 1f)
        val crestT = ((cur - CREST_PROGRESS_START) / (1f - CREST_PROGRESS_START)).coerceIn(0f, 1f)
        val crestEase = crestT.pow(1.08f)

        val footImgV = worldProgressToImgV(climbT, startImgV, crestImgV)
        val depthT = ((startImgV - footImgV) / (startImgV - crestImgV)).coerceIn(0f, 1f)

        val colorFilter = remember(sceneSpec.palette) { sceneSpec.worldColorFilter() }
        val skyTint = remember(sceneSpec.palette) { sceneSpec.skyOverlayTint() }

        // ============================================================
        // PLANE 0: Full-bleed Painted Biome World (Portrait or Panoramic Wide)
        // ============================================================
        Image(
            painter = painterResource(biome.worldDrawableRes(isWide = useWidePanorama)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = cropAlignment,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = vanishOrigin
                    scaleX = worldDolly
                    scaleY = worldDolly
                    translationX = worldTransX
                    translationY = worldTransY
                    rotationY = worldRotY
                    rotationX = worldRotX
                    cameraDistance = camDist
                }
        )

        // Subtle time-of-day atmospheric color wash
        if (skyTint != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to skyTint,
                            0.62f to skyTint.copy(alpha = skyTint.alpha * 0.55f),
                            1.0f to Color.Transparent
                        )
                    )
            )
        }

        // ============================================================
        // PLANE 0.5: Sky Celestial & Combinatorial Details (Moon/Stars, Kite, Birds, Sunbeams, Horizon Mist)
        // ============================================================
        Canvas(modifier = Modifier.fillMaxSize()) {
            val skyClipBottom = crestScreenY.coerceIn(0f, size.height)
            clipRect(0f, 0f, size.width, skyClipBottom) {
                val skyParallaxX = pxBase * 0.25f + focalShiftPx * 0.65f
                val skyParallaxY = pyBase * 0.20f

                // 1. Real lunar phase moon + quiet stars during clear twilight/night
                if (ScenicDetail.MOON_AND_STARS in sceneSpec.details &&
                    sceneSpec.timeOfDay == SceneTimeOfDay.TWILIGHT_NIGHT &&
                    sceneSpec.atmosphere != SceneAtmosphere.LIGHT_DRIZZLE
                ) {
                    val starCount = 18
                    for (i in 0 until starCount) {
                        val s = (i + 1) * 1.913f
                        val sx = ((s * 0.43f) % 0.92f + 0.04f) * size.width + skyParallaxX * 0.5f
                        val sy = ((s * 0.29f) % 0.42f + 0.05f) * size.height + skyParallaxY * 0.5f
                        val twinkle = 0.45f + 0.45f * sin(ambientPhase * 1.8f + s * 6f)
                        drawCircle(
                            color = Color(0xFFFFF8E6).copy(alpha = twinkle * 0.72f),
                            radius = (1.1f + (i % 3) * 0.55f) * density.density,
                            center = Offset(sx, sy)
                        )
                    }

                    // True transparent-cutout cel-shaded crescent/full moon in clean open sky
                    val moonX = size.width * (if (useWidePanorama) 0.62f else 0.58f) + skyParallaxX
                    val moonY = size.height * 0.19f + skyParallaxY
                    val moonR = (if (useWidePanorama) 16f else 14f) * density.density
                    drawCircle(
                        color = Color(0xFFFFF5D6).copy(alpha = 0.18f),
                        radius = moonR * 1.9f,
                        center = Offset(moonX, moonY)
                    )
                    val lit = sceneSpec.moonPhaseFraction
                    val fullMoonPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                moonX - moonR,
                                moonY - moonR,
                                moonX + moonR,
                                moonY + moonR
                            )
                        )
                    }
                    val moonPath = if (lit >= 0.90f) {
                        fullMoonPath
                    } else {
                        val offsetDir = if (sceneSpec.isMoonWaxing) -1f else 1f
                        val shadowShift = moonR * (0.42f + lit * 1.25f) * offsetDir
                        val cutout = Path().apply {
                            addOval(
                                androidx.compose.ui.geometry.Rect(
                                    moonX + shadowShift - moonR * 0.95f,
                                    moonY - moonR * 1.02f,
                                    moonX + shadowShift + moonR * 0.95f,
                                    moonY + moonR * 0.88f
                                )
                            )
                        }
                        Path.combine(PathOperation.Difference, fullMoonPath, cutout)
                    }
                    drawPath(moonPath, color = Color(0xFFFFF6DE))
                    drawPath(moonPath, color = Color(0xFF1A252E).copy(alpha = 0.55f), style = Stroke(1.2f * density.density))
                }

                // 2. Diagonal warm sunbeams at dawn/golden hour
                if (ScenicDetail.WARM_SUNBEAMS in sceneSpec.details) {
                    for (i in 0..2) {
                        val x0 = size.width * (0.08f + i * 0.26f) + skyParallaxX
                        val beamW = size.width * 0.14f
                        val beam = Path().apply {
                            moveTo(x0, 0f)
                            lineTo(x0 + beamW, 0f)
                            lineTo(x0 + beamW + size.width * 0.22f, skyClipBottom)
                            lineTo(x0 + size.width * 0.22f, skyClipBottom)
                            close()
                        }
                        drawPath(
                            path = beam,
                            brush = Brush.verticalGradient(
                                0f to Color(0xFFFFEAB8).copy(alpha = 0.14f),
                                1f to Color.Transparent,
                                startY = 0f,
                                endY = skyClipBottom
                            )
                        )
                    }
                }

                // 3. Distant swaying paper kite (daytime breezy detail)
                if (ScenicDetail.DISTANT_KITE in sceneSpec.details &&
                    sceneSpec.timeOfDay != SceneTimeOfDay.TWILIGHT_NIGHT
                ) {
                    val kiteBaseX = size.width * (if (useWidePanorama) 0.74f else 0.72f) + skyParallaxX
                    val kiteBaseY = size.height * 0.30f + skyParallaxY
                    val kx = kiteBaseX + sin(ambientPhase * 1.4f) * 14f
                    val ky = kiteBaseY + cos(ambientPhase * 1.1f) * 8f
                    val ks = 8.5f * density.density
                    val kitePath = Path().apply {
                        moveTo(kx, ky - ks * 1.2f)
                        lineTo(kx + ks * 0.85f, ky)
                        lineTo(kx, ky + ks * 1.3f)
                        lineTo(kx - ks * 0.85f, ky)
                        close()
                    }
                    // Trailing string
                    drawLine(
                        color = Color(0xFF1F2B2B).copy(alpha = 0.32f),
                        start = Offset(kx, ky + ks * 1.3f),
                        end = Offset(kx - ks * 1.6f, ky + ks * 4.8f),
                        strokeWidth = 1.1f * density.density
                    )
                    drawPath(kitePath, color = Color(0xFFE46743))
                    drawPath(kitePath, color = Color(0xFF1A2424), style = Stroke(1.3f * density.density))
                }

                // 4. Distant gliding bird flock
                if (ScenicDetail.FLYING_FLOCK in sceneSpec.details &&
                    sceneSpec.timeOfDay != SceneTimeOfDay.TWILIGHT_NIGHT
                ) {
                    val flockShift = ((ambientPhase / (2.0 * PI)).toFloat() * 0.18f) * size.width
                    val birdOffsets = listOf(0f to 0f, 18f to -7f, 34f to 4f, -15f to 8f)
                    val bx0 = size.width * 0.28f + flockShift + skyParallaxX
                    val by0 = size.height * 0.27f + skyParallaxY
                    val wingLift = sin(ambientPhase * 5f) * 2.5f * density.density
                    birdOffsets.forEach { (dx, dy) ->
                        val bx = bx0 + dx * density.density
                        val by = by0 + dy * density.density
                        val span = 5.5f * density.density
                        val bird = Path().apply {
                            moveTo(bx - span, by - wingLift)
                            quadraticTo(bx - span * 0.4f, by - 3.5f * density.density, bx, by)
                            quadraticTo(bx + span * 0.4f, by - 3.5f * density.density, bx + span, by - wingLift)
                        }
                        drawPath(
                            path = bird,
                            color = Color(0xFF1D2C2E).copy(alpha = 0.58f),
                            style = Stroke(width = 1.4f * density.density, cap = StrokeCap.Round)
                        )
                    }
                }

                // 5. Layered horizon mist ribbons (soft mist atmosphere or mountain biomes)
                if (sceneSpec.atmosphere == SceneAtmosphere.SOFT_MIST ||
                    ScenicDetail.HORIZON_MIST_BAND in sceneSpec.details
                ) {
                    val mistAlpha = if (sceneSpec.atmosphere == SceneAtmosphere.SOFT_MIST) 0.42f else 0.22f
                    val mistH = size.height * 0.14f
                    val mistTop = (skyClipBottom - mistH).coerceAtLeast(0f)
                    drawRect(
                        // startY/endY must match the rect: the default gradient spans the whole
                        // canvas, which left a hard visible seam at the top of the mist band.
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.65f to Color(0xFFECF6F4).copy(alpha = mistAlpha),
                            1f to Color(0xFFECF6F4).copy(alpha = mistAlpha * 1.15f),
                            startY = mistTop,
                            endY = skyClipBottom
                        ),
                        topLeft = Offset(0f, mistTop),
                        size = Size(size.width, mistH)
                    )
                }

                // 6. Sunlit horizon crest glow (blooms brightly when celebrating goal completion!)
                if (!isRestDay && (crestT > 0.05f || isCelebrating || ScenicDetail.WARM_HORIZON_GLOW in sceneSpec.details)) {
                    val bloom = when {
                        isCelebrating -> 1f
                        crestT > 0.05f -> crestEase
                        else -> 0.42f
                    }
                    val glowRadius = renderedW * (0.28f + 0.22f * bloom)
                    val glowAlpha = (if (isCelebrating) 0.56f else 0.34f) * bloom
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFF0C8).copy(alpha = glowAlpha),
                                Color(0xFFFFE0A3).copy(alpha = glowAlpha * 0.40f),
                                Color.Transparent
                            ),
                            center = Offset(widthPx * 0.5f + worldTransX, crestScreenY),
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = Offset(widthPx * 0.5f + worldTransX, crestScreenY)
                    )
                }
            }
        }

        // ============================================================
        // PLANE 1: True 1/z 3D Perspective Highlighted Pedestrian Track
        // ============================================================
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = vanishOrigin
                    scaleX = worldDolly
                    scaleY = worldDolly
                    translationX = worldTransX
                    translationY = worldTransY
                    rotationY = worldRotY
                    rotationX = worldRotX
                    cameraDistance = camDist
                }
        ) {
            if (!isRestDay && cur > 0.01f) {
                val centerX = imgLeft + renderedW * 0.501f
                val bottomV = 1.0f
                val topV = footImgV.coerceAtLeast(crestImgV)
                val bottomY = imgTop + bottomV * renderedH
                val topY = imgTop + topV * renderedH

                val slices = 20
                val leftPoints = ArrayList<Offset>(slices + 1)
                val rightPoints = ArrayList<Offset>(slices + 1)
                for (i in 0..slices) {
                    val f = i / slices.toFloat()
                    val v = bottomV + (topV - bottomV) * f
                    val y = imgTop + v * renderedH
                    val hw = trackHalfWidthFraction(v) * renderedW
                    leftPoints.add(Offset(centerX - hw, y))
                    rightPoints.add(Offset(centerX + hw, y))
                }

                val ribbon = Path().apply {
                    moveTo(leftPoints.first().x, leftPoints.first().y)
                    for (i in 1..slices) lineTo(leftPoints[i].x, leftPoints[i].y)
                    for (i in slices downTo 0) lineTo(rightPoints[i].x, rightPoints[i].y)
                    close()
                }
                drawPath(
                    path = ribbon,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFD95B38).copy(alpha = 0.30f),
                            Color(0xFFD95B38).copy(alpha = 0.19f),
                            Color(0xFFD95B38).copy(alpha = 0.05f)
                        ),
                        startY = topY,
                        endY = bottomY
                    )
                )

                val normRefHW = trackBottomHW.coerceAtLeast(0.10f)
                for (i in 0 until slices) {
                    val vMid = bottomV + (topV - bottomV) * ((i + 0.5f) / slices.toFloat())
                    val scaleFactor = (trackHalfWidthFraction(vMid) / normRefHW).coerceIn(0.14f, 1.25f)
                    val railStroke = (4.4f * scaleFactor).coerceAtLeast(1.1f)
                    val railAlpha = (0.76f * (0.35f + 0.65f * ((i + 1f) / slices))).coerceIn(0.18f, 0.78f)
                    val railColor = Color(0xFFD14F2E).copy(alpha = railAlpha)

                    drawLine(railColor, leftPoints[i], leftPoints[i + 1], strokeWidth = railStroke, cap = StrokeCap.Round)
                    drawLine(railColor, rightPoints[i], rightPoints[i + 1], strokeWidth = railStroke, cap = StrokeCap.Round)
                }

                val markerCount = 11
                for (i in 1..markerCount) {
                    val worldP = i / (markerCount + 0.6f)
                    if (worldP > climbT - 0.015f) break
                    val v = worldProgressToImgV(worldP, startImgV, crestImgV)
                    if (v <= crestImgV + 0.005f) continue

                    val hw = trackHalfWidthFraction(v) * renderedW
                    val scale = (hw / (renderedW * normRefHW)).coerceIn(0.11f, 1.15f)
                    val yBase = imgTop + v * renderedH
                    val chevronDepthY = renderedH * 0.024f * scale.pow(1.60f)
                    val chevronHalfW = hw * 0.56f
                    val strokeW = (5.0f * scale).coerceAtLeast(1.2f)
                    val alpha = (0.38f + 0.46f * (1f - worldP * 0.35f)).coerceIn(0.32f, 0.84f)

                    val chevron = Path().apply {
                        moveTo(centerX - chevronHalfW, yBase + chevronDepthY)
                        lineTo(centerX, yBase - chevronDepthY * 0.35f)
                        lineTo(centerX + chevronHalfW, yBase + chevronDepthY)
                    }
                    drawPath(
                        path = chevron,
                        color = Color(0xFF9F3B20).copy(alpha = alpha * 0.38f),
                        style = Stroke(width = strokeW + 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = chevron,
                        color = Color(0xFFFFFBF4).copy(alpha = alpha),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                val ringAlpha = (1f - (crestT / 0.25f).coerceIn(0f, 1f)) * 0.62f
                if (ringAlpha > 0.02f) {
                    val tipHw = trackHalfWidthFraction(topV) * renderedW
                    val ringRx = (tipHw * 0.72f).coerceAtLeast(12f)
                    val ringRy = ringRx * 0.24f
                    drawOval(
                        color = Color(0xFFD95B38).copy(alpha = ringAlpha),
                        topLeft = Offset(centerX - ringRx, topY - ringRy),
                        size = Size(ringRx * 2f, ringRy * 2f),
                        style = Stroke(width = (3.0f * (tipHw / (renderedW * normRefHW))).coerceIn(1.2f, 3.2f))
                    )
                }
            }
        }

        // ============================================================
        // PLANE 2: Back-view Androgynous Walker (Daily Outfit + Horizon Occlusion)
        // ============================================================
        if (!isRestDay && crestEase < 0.995f) {
            val zScale = if (crestT <= 0f) {
                1f / (1f + PERSPECTIVE_K * climbT)
            } else {
                (1f / (1f + PERSPECTIVE_K)) - 0.07f * crestEase
            }
            val walkerHeightFactor = if (useWidePanorama) 0.295f else 0.255f
            val baseWalkerH = (renderedH * walkerHeightFactor).coerceIn(
                with(density) { 125.dp.toPx() },
                with(density) { 245.dp.toPx() }
            )
            val walkerHPx = baseWalkerH * zScale
            val walkerWPx = walkerHPx * 0.42f

            val strideBouncePx = if (isWalkingNow) {
                -abs(sin(stridePhase)) * (10f * zScale) * (1f - 0.45f * crestEase)
            } else {
                sin(ambientPhase * 2f) * (1.6f * zScale) * (1f - 0.5f * crestEase)
            }
            val strideSwayDeg = if (isWalkingNow) sin(stridePhase) * 2.2f else 0f

            val walkerParallaxX = 1.20f - 0.66f * depthT
            val walkerCenterX = widthPx * 0.50f + pxBase * walkerParallaxX + focalShiftPx

            val sinkBehindCrestPx = crestEase * walkerHPx * 1.04f
            val walkerFootY = if (crestT <= 0f) {
                imgVToScreenY(footImgV) + (1f - depthT) * pyBase * 0.24f
            } else {
                crestScreenY + sinkBehindCrestPx
            }

            val shadowAlpha = 0.34f * (1f - (crestT / 0.22f).coerceIn(0f, 1f))
            if (shadowAlpha > 0.01f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val shadowW = walkerWPx * 1.15f
                    val shadowH = walkerWPx * 0.28f
                    val shadowY = walkerFootY.coerceAtLeast(crestScreenY + shadowH * 0.45f)
                    drawOval(
                        color = Color(0xFF1D272E).copy(alpha = shadowAlpha),
                        topLeft = Offset(walkerCenterX - shadowW * 0.46f, shadowY - shadowH * 0.45f),
                        size = Size(shadowW, shadowH)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        if (crestT > 0f) {
                            clipRect(0f, 0f, size.width, crestScreenY.coerceIn(0f, size.height)) {
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
            ) {
                Image(
                    painter = painterResource(sceneSpec.outfit.drawableRes()),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = colorFilter,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (walkerCenterX - walkerWPx * 0.5f).roundToInt(),
                                y = (walkerFootY - walkerHPx * 0.99f + strideBouncePx).roundToInt()
                            )
                        }
                        .size(
                            width = with(density) { walkerWPx.toDp() },
                            height = with(density) { walkerHPx.toDp() }
                        )
                        .graphicsLayer {
                            rotationZ = strideSwayDeg
                            rotationY = tilt.x * 2.4f
                            cameraDistance = camDist
                        }
                )
            }
        }

        // ============================================================
        // PLANE 2.5: Procedural Weather & Atmospheric Foreground Particles
        // ============================================================
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (sceneSpec.atmosphere) {
                SceneAtmosphere.LIGHT_DRIZZLE -> {
                    val dropCount = 34
                    for (i in 0 until dropCount) {
                        val seed = (i + 1) * 0.731f
                        val progressDrop = (weatherPhase + seed) % 1f
                        val x = ((seed * 3.17f) % 1f) * size.width + progressDrop * size.width * 0.14f + pxBase * 1.2f
                        val y = progressDrop * (size.height + 120f) - 60f
                        drawLine(
                            color = Color(0xFFE6F4F6).copy(alpha = 0.40f),
                            start = Offset(x, y),
                            end = Offset(x + 9f * density.density, y + 26f * density.density),
                            strokeWidth = 1.3f * density.density,
                            cap = StrokeCap.Round
                        )
                    }
                }
                SceneAtmosphere.FIREFLIES -> {
                    val flyCount = 16
                    for (i in 0 until flyCount) {
                        val seed = (i + 1) * 1.618f
                        val bx = ((seed * 0.37f) % 0.92f + 0.04f) * size.width
                        val by = (0.48f + ((seed * 0.53f) % 0.42f)) * size.height
                        val fx = bx + sin(ambientPhase * 1.4f + seed * 5f) * 24f + pxBase * 1.35f
                        val fy = by + cos(ambientPhase * 1.1f + seed * 4f) * 16f + pyBase * 0.9f
                        val pulse = 0.35f + 0.65f * abs(sin(ambientPhase * 2.2f + seed * 7f))
                        drawCircle(
                            color = Color(0xFFFFE57F).copy(alpha = 0.24f * pulse),
                            radius = 9f * density.density,
                            center = Offset(fx, fy)
                        )
                        drawCircle(
                            color = Color(0xFFFFF8C4).copy(alpha = 0.85f * pulse),
                            radius = 2.6f * density.density,
                            center = Offset(fx, fy)
                        )
                    }
                }
                SceneAtmosphere.BREEZY_PETALS -> {
                    val leafCount = 14
                    for (i in 0 until leafCount) {
                        val seed = (i + 1) * 1.414f
                        val p = ((weatherPhase * 0.45f) + seed) % 1f
                        val lx = p * (size.width + 80f) - 40f + pxBase * 1.4f
                        val ly = (0.12f + ((seed * 0.61f) % 0.72f)) * size.height + sin(p * 6.28f + seed) * 22f + pyBase * 0.9f
                        val leafColor = if (i % 2 == 0) Color(0xFF7CCB85) else Color(0xFFFFF3DC)
                        drawOval(
                            color = leafColor.copy(alpha = 0.72f),
                            topLeft = Offset(lx, ly),
                            size = Size(7.5f * density.density, 4.2f * density.density)
                        )
                    }
                }
                else -> {
                    // Calm sunlit morning air motes
                    val moteCount = 11
                    for (i in 0 until moteCount) {
                        val seed = i * 1.6180339f
                        val baseX = ((seed * 0.37f) % 1f) * size.width
                        val baseY = (0.14f + ((seed * 0.53f) % 0.68f)) * size.height
                        val driftX = sin(ambientPhase + seed * 4f) * 18f
                        val driftY = cos(ambientPhase * 0.85f + seed * 3f) * 14f
                        val depthMult = 1.15f + (i % 3) * 0.28f
                        val mx = baseX + driftX + pxBase * depthMult
                        val my = baseY + driftY + pyBase * (depthMult * 0.72f)
                        val radius = (2.2f + (i % 3) * 1.1f) * density.density
                        val alpha = (0.20f + 0.14f * sin(ambientPhase * 1.5f + seed * 5f)) *
                            if (isCelebrating) 1.55f else 1f
                        drawCircle(
                            color = Color(0xFFFFF8E2).copy(alpha = alpha.coerceIn(0.08f, 0.55f)),
                            radius = radius,
                            center = Offset(mx, my)
                        )
                    }
                }
            }
        }

        // ============================================================
        // PLANE 3: Foreground Concrete & Foliage Corners (Portrait or Panoramic Wide)
        // ============================================================
        val fgDolly = (if (abs(horizontalFocalShiftFraction) > 0.01f) 1.22f else 1.16f) + cur * 0.24f
        Image(
            painter = painterResource(if (useWidePanorama) R.drawable.z_fg_frame_wide else R.drawable.z_fg_frame),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = cropAlignment,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = vanishOrigin
                    scaleX = fgDolly
                    scaleY = fgDolly
                    translationX = pxBase * 1.85f + focalShiftPx * 1.1f
                    translationY = pyBase * 1.35f
                    rotationY = tilt.x * 5.8f
                    rotationX = -tilt.y * 3.6f
                    cameraDistance = camDist
                }
        )

        // Subtle twilight dim in system dark mode (only if scene isn't already night-graded)
        if (isDark && sceneSpec.timeOfDay != SceneTimeOfDay.TWILIGHT_NIGHT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E171A).copy(alpha = 0.30f))
            )
        }

        if (showTopSkyScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xFF5DCBC5).copy(alpha = if (isDark) 0.0f else 0.70f),
                            0.18f to Color(0xFF69D2CC).copy(alpha = if (isDark) 0.0f else 0.34f),
                            0.32f to Color.Transparent
                        )
                    )
            )
        }

        // Landscape left-side HUD scrim (keeps left HUD razor-legible over panoramic scene)
        if (showLeftScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xFF10191C).copy(alpha = 0.72f),
                            0.36f to Color(0xFF10191C).copy(alpha = 0.38f),
                            0.54f to Color.Transparent
                        )
                    )
            )
        }

        if (showBottomScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.64f to Color.Transparent,
                            0.84f to Color(0xFF161D21).copy(alpha = 0.56f),
                            1.0f to Color(0xFF12181C).copy(alpha = 0.84f)
                        )
                    )
            )
        }
    }
}
