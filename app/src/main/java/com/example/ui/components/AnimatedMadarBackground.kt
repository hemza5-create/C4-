package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SlateVoid
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class AmbientStar(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseRad: Float,
    val tint: Color
)

private const val EARTH_SPIN_PERIOD_MS = 36_000.0
private const val ORBIT_PERIOD_MS = 28_000.0
private const val OUTER_RING_PERIOD_MS = 44_000.0
private const val PULSE_PERIOD_MS = 11_200.0

@Composable
fun AnimatedMadarBackground(
    modifier: Modifier = Modifier
) {
    // Monotonic wall-clock frame loop using Choreographer vsync + System.nanoTime(),
    // deliberately independent of MotionDurationScale / animator_duration_scale so
    // Android Battery Saver / Power Saving Mode cannot pause or freeze the animation.
    var elapsedNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val startNanos = System.nanoTime()
        while (isActive) {
            withFrameNanos {
                elapsedNanos = System.nanoTime() - startNanos
            }
        }
    }

    val ambientStars = remember {
        listOf(
            AmbientStar(0.11f, 0.08f, 1.4f, 0.2f, Color(0xFF93C5FD)),
            AmbientStar(0.27f, 0.14f, 1.1f, 1.4f, Color.White),
            AmbientStar(0.44f, 0.05f, 1.6f, 2.5f, Color(0xFFFDE68A)),
            AmbientStar(0.68f, 0.10f, 1.2f, 0.8f, Color.White),
            AmbientStar(0.86f, 0.06f, 1.5f, 3.1f, Color(0xFFBAE6FD)),
            AmbientStar(0.18f, 0.90f, 1.3f, 2.0f, Color.White),
            AmbientStar(0.38f, 0.94f, 1.5f, 0.6f, Color(0xFFFDE68A)),
            AmbientStar(0.64f, 0.91f, 1.2f, 3.9f, Color(0xFF93C5FD)),
            AmbientStar(0.84f, 0.88f, 1.4f, 1.7f, Color.White),
            AmbientStar(0.92f, 0.16f, 1.0f, 4.4f, Color(0xFFE0E7FF))
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SlateVoid)
    ) {
        // Extended deep-space ambience so tall/wide aspect ratios blend smoothly around the square artwork
        Canvas(modifier = Modifier.fillMaxSize()) {
            val elapsedMs = elapsedNanos / 1_000_000.0
            val pulseWave = ((sin((elapsedMs / PULSE_PERIOD_MS) * 2.0 * PI) + 1.0) * 0.5).toFloat()

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E1B38).copy(alpha = 0.55f + 0.10f * pulseWave),
                        Color(0xFF070D1D).copy(alpha = 0.85f),
                        SlateVoid
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = maxOf(size.width, size.height) * 0.72f
                )
            )
            ambientStars.forEach { star ->
                val twinkle = 0.35f + 0.55f * ((sin(pulseWave * PI.toFloat() * 2f + star.phaseRad) + 1f) * 0.5f)
                drawCircle(
                    color = star.tint.copy(alpha = twinkle),
                    radius = star.radiusDp.dp.toPx(),
                    center = Offset(size.width * star.xFraction, size.height * star.yFraction)
                )
            }
        }

        // Full-fit 1:1 square container ensuring the entire Madar artwork is visible without cropping
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val sceneSize = minOf(maxWidth, maxHeight)
            val density = LocalDensity.current
            val scenePx = with(density) { sceneSize.toPx() }

            // Exact normalized coordinates matched to bg_madar_backdrop (1080x1080)
            val earthCenterX = 538f / 1080f
            val earthCenterY = 536f / 1080f
            val earthDiameter = sceneSize * (512f / 1080f)

            // Slightly inclined planetary orbit clearing the "Madar" calligraphy below Earth
            val orbitCenterX = earthCenterX
            val orbitCenterY = 0.484f
            val orbitRadiusX = scenePx * 0.320f
            val orbitRadiusY = scenePx * 0.268f

            Box(
                modifier = Modifier.size(sceneSize)
            ) {
                // 1. Clean starry nebula backdrop + golden "Madar" calligraphy (fit cleanly inside sceneSize)
                Image(
                    painter = painterResource(R.drawable.bg_madar_backdrop),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                // 2. Harmonious cosmic orbital rings, Earth atmospheric glow, & orbiting energy nodes
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val elapsedMs = elapsedNanos / 1_000_000.0
                    val orbitAngleDeg = (((elapsedMs % ORBIT_PERIOD_MS) / ORBIT_PERIOD_MS) * 360.0).toFloat()
                    val outerRingSpin = (((elapsedMs % OUTER_RING_PERIOD_MS) / OUTER_RING_PERIOD_MS) * 360.0).toFloat()
                    val pulseWave = ((sin((elapsedMs / PULSE_PERIOD_MS) * 2.0 * PI) + 1.0) * 0.5).toFloat()

                    val cx = size.width * orbitCenterX
                    val cy = size.height * orbitCenterY
                    val earthCx = size.width * earthCenterX
                    val earthCy = size.height * earthCenterY

                    // Earth atmospheric glow halo
                    val glowRadius = size.width * 0.31f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.24f + 0.08f * pulseWave),
                                Color(0xFF2563EB).copy(alpha = 0.11f),
                                Color.Transparent
                            ),
                            center = Offset(earthCx, earthCy),
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = Offset(earthCx, earthCy)
                    )

                    // Primary tilted orbital track matching the 3 orbiting icons
                    rotate(degrees = -5f, pivot = Offset(cx, cy)) {
                        drawOval(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFF60A5FA).copy(alpha = 0.08f),
                                    Color(0xFF93C5FD).copy(alpha = 0.38f),
                                    Color(0xFFFDE68A).copy(alpha = 0.30f),
                                    Color(0xFF38BDF8).copy(alpha = 0.14f),
                                    Color(0xFF60A5FA).copy(alpha = 0.08f)
                                ),
                                center = Offset(cx, cy)
                            ),
                            topLeft = Offset(cx - orbitRadiusX, cy - orbitRadiusY),
                            size = Size(orbitRadiusX * 2f, orbitRadiusY * 2f),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }

                    // Counter-rotating dashed celestial arc + golden stardust nodes
                    val arcRx = orbitRadiusX * 1.12f
                    val arcRy = orbitRadiusY * 1.12f
                    rotate(degrees = 7f + outerRingSpin * 0.5f, pivot = Offset(cx, cy)) {
                        drawOval(
                            color = Color(0xFFD4AF37).copy(alpha = 0.20f + 0.06f * pulseWave),
                            topLeft = Offset(cx - arcRx, cy - arcRy),
                            size = Size(arcRx * 2f, arcRy * 2f),
                            style = Stroke(
                                width = 1.1.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 20f), phase = outerRingSpin)
                            )
                        )
                    }

                    // Secondary luminous satellite particles smoothly gliding in harmony
                    val particleAngles = listOf(
                        orbitAngleDeg + 25f,
                        orbitAngleDeg + 205f
                    )
                    particleAngles.forEachIndexed { idx, deg ->
                        val rad = deg * (PI.toFloat() / 180f)
                        val rx = if (idx == 0) orbitRadiusX * 1.11f else orbitRadiusX * 0.89f
                        val ry = if (idx == 0) orbitRadiusY * 1.11f else orbitRadiusY * 0.89f
                        val px = cx + rx * cos(rad)
                        val py = cy + ry * sin(rad)
                        val dotColor = if (idx == 0) Color(0xFFFDE68A) else Color(0xFF7DD3FC)

                        drawCircle(
                            color = dotColor.copy(alpha = 0.26f),
                            radius = 6.dp.toPx(),
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = dotColor.copy(alpha = 0.85f),
                            radius = 2.1.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }

                // 3. Rotating Earth Globe centered on its exact position
                val earthSizePx = with(density) { earthDiameter.toPx() }
                Image(
                    painter = painterResource(R.drawable.madar_earth),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(earthDiameter)
                        .offset {
                            IntOffset(
                                x = (scenePx * earthCenterX - earthSizePx / 2f).roundToInt(),
                                y = (scenePx * earthCenterY - earthSizePx / 2f).roundToInt()
                            )
                        }
                        .graphicsLayer {
                            val elapsedMs = elapsedNanos / 1_000_000.0
                            rotationZ = (((elapsedMs % EARTH_SPIN_PERIOD_MS) / EARTH_SPIN_PERIOD_MS) * 360.0).toFloat()
                        }
                )

                // 4. Three Icons Orbiting Harmoniously Around Earth
                val chatSize = sceneSize * (114f / 1080f)
                val badgeSize = sceneSize * (100f / 1080f)
                val orbitCenterPx = Offset(scenePx * orbitCenterX, scenePx * orbitCenterY)

                OrbitingIcon(
                    drawableRes = R.drawable.madar_icon_chat,
                    iconSizeDp = chatSize,
                    baseAngleDeg = -90f,
                    elapsedProvider = { elapsedNanos },
                    centerPx = orbitCenterPx,
                    orbitRadiusX = orbitRadiusX,
                    orbitRadiusY = orbitRadiusY
                )

                OrbitingIcon(
                    drawableRes = R.drawable.madar_icon_video,
                    iconSizeDp = badgeSize,
                    baseAngleDeg = 145f,
                    elapsedProvider = { elapsedNanos },
                    centerPx = orbitCenterPx,
                    orbitRadiusX = orbitRadiusX,
                    orbitRadiusY = orbitRadiusY
                )

                OrbitingIcon(
                    drawableRes = R.drawable.madar_icon_camera,
                    iconSizeDp = badgeSize,
                    baseAngleDeg = 35f,
                    elapsedProvider = { elapsedNanos },
                    centerPx = orbitCenterPx,
                    orbitRadiusX = orbitRadiusX,
                    orbitRadiusY = orbitRadiusY
                )
            }
        }
    }
}

@Composable
private fun OrbitingIcon(
    drawableRes: Int,
    iconSizeDp: Dp,
    baseAngleDeg: Float,
    elapsedProvider: () -> Long,
    centerPx: Offset,
    orbitRadiusX: Float,
    orbitRadiusY: Float
) {
    val density = LocalDensity.current
    val sizePx = with(density) { iconSizeDp.toPx() }

    Image(
        painter = painterResource(drawableRes),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(iconSizeDp)
            .graphicsLayer {
                val elapsedMs = elapsedProvider() / 1_000_000.0
                val orbitAngleDeg = (((elapsedMs % ORBIT_PERIOD_MS) / ORBIT_PERIOD_MS) * 360.0).toFloat()
                val angleRad = (baseAngleDeg + orbitAngleDeg) * (PI.toFloat() / 180f)
                val sinVal = sin(angleRad)
                val cosVal = cos(angleRad)
                val depthScale = 0.96f + 0.08f * sinVal

                translationX = centerPx.x + orbitRadiusX * cosVal - sizePx / 2f
                translationY = centerPx.y + orbitRadiusY * sinVal - sizePx / 2f
                scaleX = depthScale
                scaleY = depthScale
                rotationZ = cosVal * 4f
                alpha = 0.90f + 0.10f * ((sinVal + 1f) * 0.5f)
            }
    )
}
