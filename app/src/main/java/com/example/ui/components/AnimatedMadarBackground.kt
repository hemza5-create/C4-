package com.example.ui.components

import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SlateVoid
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class CosmicStarSeed(
    val radiusFraction: Float,
    val baseAngleRad: Float,
    val angularSpeedRadPerSec: Float,
    val radialAmp: Float,
    val radialFreq: Float,
    val radialPhaseRad: Float,
    val dotRadiusDp: Float,
    val baseAlpha: Float,
    val shimmerPhaseRad: Float,
    val shimmerSpeedRad: Float,
    val tint: Color
)

private data class OrbitalParticleSeed(
    val baseAngleDeg: Float,
    val orbitScale: Float,
    val tiltOffsetDeg: Float,
    val tiltOscillationDeg: Float,
    val periodMs: Double,
    val radialAmp: Float,
    val radialFreq: Float,
    val radialPhaseRad: Float,
    val radiusDp: Float,
    val hasTrail: Boolean,
    val tint: Color
)

private data class MeteorSeed(
    val startXFrac: Float,
    val startYFrac: Float,
    val angleDeg: Float,
    val travelDistanceFrac: Float,
    val trailLengthFrac: Float,
    val cyclePeriodSec: Float,
    val activeDurationSec: Float,
    val phaseOffsetSec: Float,
    val thicknessDp: Float,
    val coreColor: Color,
    val tailColor: Color
)

private val STAR_PALETTE = listOf(
    Color(0xFFFFFFFF),
    Color(0xFFBFDBFE),
    Color(0xFFFEF3C7),
    Color(0xFFE0E7FF),
    Color(0xFFBAE6FD)
)

// Earth spins slowly clockwise (+); all cosmic background & orbiting elements move counter-clockwise (-)
private const val EARTH_SPIN_PERIOD_MS = 48_000.0
private const val ORBIT_CHAT_PERIOD_MS = 48_000.0
private const val ORBIT_VIDEO_PERIOD_MS = 62_000.0
private const val ORBIT_CAMERA_PERIOD_MS = 78_000.0

// Distant Milky Way & nebulae in deep space move at half speed for a serene, gradual backdrop
private const val SPACE_PRIMARY_ROTATE_PERIOD_MS = 144_000.0
private const val SPACE_SECONDARY_ROTATE_PERIOD_MS = 112_000.0
private const val NEBULA_SWEEP_PERIOD_MS = 84_000.0
private const val NEBULA_SECONDARY_PERIOD_MS = 116_000.0
private const val PULSE_PERIOD_MS = 28_000.0

// Slowed-down, graceful orbital rings
private const val OUTER_RING_PERIOD_MS = 22_000.0
private const val SECONDARY_RING_PERIOD_MS = 28_000.0

// Natural planetary axial tilt for Earth spinning around its local North-South axis
private const val EARTH_AXIAL_TILT_DEG = 14f

private const val EARTH_SPHERE_AGSL = """
uniform shader earthTex;
uniform float2 texSize;
uniform float2 resolution;
uniform float spinRad;
uniform float axialTiltRad;

half4 main(float2 fragCoord) {
    float2 center = resolution * 0.5;
    float radius = min(resolution.x, resolution.y) * 0.495;
    float2 p = (fragCoord - center) / radius;
    float r2 = dot(p, p);

    float dist = sqrt(r2);
    if (dist > 1.015) {
        return half4(0.0);
    }

    float edgeAlpha = 1.0 - smoothstep(0.985, 1.005, dist);
    if (r2 >= 1.0) {
        float outerGlow = (1.0 - smoothstep(0.995, 1.015, dist)) * 0.35;
        return half4(0.22 * outerGlow, 0.74 * outerGlow, 0.97 * outerGlow, outerGlow);
    }

    float z = sqrt(max(0.0, 1.0 - r2));
    float3 normal = float3(p.x, p.y, z);

    // Tilt polar axis locally so Earth spins West-to-East around its own North-South axis
    float ct = cos(axialTiltRad);
    float st = sin(axialTiltRad);
    float nx = normal.x * ct + normal.y * st;
    float ny = -normal.x * st + normal.y * ct;
    float nz = normal.z;

    float lat = asin(clamp(ny, -1.0, 1.0));
    float lon = atan(nx, nz) - spinRad;

    float u = fract(lon / 6.28318530718 + 0.5);
    float v = clamp(0.5 + lat / 3.14159265359, 0.002, 0.998);

    half4 texColor = earthTex.eval(float2(u * texSize.x, v * texSize.y));

    float3 sunDir = normalize(float3(-0.35, -0.32, 0.88));
    float diffuse = max(dot(normal, sunDir), 0.0);
    float lighting = 0.30 + 0.78 * pow(diffuse, 0.75);

    float rim = pow(clamp(1.0 - z, 0.0, 1.0), 2.6);
    float3 lit = clamp(texColor.rgb * lighting + float3(0.24, 0.68, 0.98) * (rim * 0.48), 0.0, 1.0);

    return half4(lit * edgeAlpha, edgeAlpha);
}
"""

@Composable
fun AnimatedMadarBackground(
    modifier: Modifier = Modifier,
    boardBoundsInRoot: Rect? = null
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

    // Distant cosmic starfield drifting calmly and gradually counter-clockwise with gentle breathing
    // and minimal twinkle (nearly steady luminance)
    val cosmicStars = remember {
        val rng = Random(20261217)
        List(72) { idx ->
            CosmicStarSeed(
                radiusFraction = 0.14f + rng.nextFloat() * 0.56f,
                baseAngleRad = rng.nextFloat() * (2f * PI.toFloat()),
                angularSpeedRadPerSec = 0.007f + rng.nextFloat() * 0.012f,
                radialAmp = 0.035f + rng.nextFloat() * 0.055f,
                radialFreq = 0.06f + rng.nextFloat() * 0.07f,
                radialPhaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                dotRadiusDp = 0.75f + rng.nextFloat() * 1.25f,
                baseAlpha = 0.48f + rng.nextFloat() * 0.38f,
                shimmerPhaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                shimmerSpeedRad = 0.08f + rng.nextFloat() * 0.11f,
                tint = STAR_PALETTE[idx % STAR_PALETTE.size]
            )
        }
    }

    // Slowed-down, graceful multi-track orbital particles moving counter-clockwise (opposite Earth)
    // along intertwined crossing planes with dynamic radial convergence and divergence
    val orbitalParticles = remember {
        listOf(
            OrbitalParticleSeed(0f, 1.08f, -14f, 6f, 13_500.0, 0.12f, 0.45f, 0.0f, 2.5f, true, Color(0xFFFDE68A)),
            OrbitalParticleSeed(90f, 1.08f, -14f, 6f, 13_500.0, 0.12f, 0.45f, 1.5f, 1.8f, false, Color(0xFF93C5FD)),
            OrbitalParticleSeed(180f, 1.08f, -14f, 6f, 13_500.0, 0.12f, 0.45f, 3.1f, 2.4f, true, Color(0xFF7DD3FC)),
            OrbitalParticleSeed(270f, 1.08f, -14f, 6f, 13_500.0, 0.12f, 0.45f, 4.6f, 1.7f, false, Color(0xFFFDE68A)),
            OrbitalParticleSeed(30f, 1.00f, 16f, -7f, 11_800.0, 0.14f, 0.55f, 0.7f, 2.3f, true, Color(0xFFC4B5FD)),
            OrbitalParticleSeed(150f, 1.00f, 16f, -7f, 11_800.0, 0.14f, 0.55f, 2.8f, 1.9f, true, Color(0xFF93C5FD)),
            OrbitalParticleSeed(270f, 1.00f, 16f, -7f, 11_800.0, 0.14f, 0.55f, 4.9f, 2.2f, true, Color(0xFFFCD34D)),
            OrbitalParticleSeed(20f, 0.90f, -4f, 5f, 16_000.0, 0.11f, 0.40f, 1.1f, 2.2f, true, Color(0xFF7DD3FC)),
            OrbitalParticleSeed(110f, 0.90f, -4f, 5f, 16_000.0, 0.11f, 0.40f, 2.6f, 1.6f, false, Color(0xFFE0E7FF)),
            OrbitalParticleSeed(200f, 0.90f, -4f, 5f, 16_000.0, 0.11f, 0.40f, 4.2f, 2.1f, true, Color(0xFFFDE68A)),
            OrbitalParticleSeed(290f, 0.90f, -4f, 5f, 16_000.0, 0.11f, 0.40f, 5.7f, 1.6f, false, Color(0xFFBAE6FD)),
            OrbitalParticleSeed(55f, 1.17f, 24f, -8f, 18_500.0, 0.15f, 0.50f, 0.4f, 2.0f, true, Color(0xFF93C5FD)),
            OrbitalParticleSeed(175f, 1.17f, 24f, -8f, 18_500.0, 0.15f, 0.50f, 2.5f, 1.8f, false, Color(0xFFFDE68A)),
            OrbitalParticleSeed(295f, 1.17f, 24f, -8f, 18_500.0, 0.15f, 0.50f, 4.5f, 2.1f, true, Color(0xFFC4B5FD)),
            OrbitalParticleSeed(15f, 0.96f, -24f, 8f, 14_800.0, 0.13f, 0.58f, 1.9f, 2.0f, true, Color(0xFF38BDF8)),
            OrbitalParticleSeed(135f, 0.96f, -24f, 8f, 14_800.0, 0.13f, 0.58f, 3.8f, 1.9f, true, Color(0xFFFDE68A)),
            OrbitalParticleSeed(255f, 0.96f, -24f, 8f, 14_800.0, 0.13f, 0.58f, 5.4f, 1.7f, false, Color(0xFFBAE6FD))
        )
    }

    // Dynamic meteors that smoothly materialize, streak across deep space, and fade out harmoniously
    val meteors = remember {
        listOf(
            MeteorSeed(0.08f, 0.14f, 32f, 0.56f, 0.18f, 6.4f, 2.0f, 0.5f, 1.5f, Color(0xFFE0F2FE), Color(0xFF38BDF8)),
            MeteorSeed(0.88f, 0.18f, 146f, 0.52f, 0.17f, 7.3f, 2.2f, 2.1f, 1.4f, Color(0xFFFEF3C7), Color(0xFFF59E0B)),
            MeteorSeed(0.22f, 0.06f, 52f, 0.48f, 0.15f, 8.1f, 1.8f, 4.0f, 1.3f, Color(0xFFF5F3FF), Color(0xFFA78BFA)),
            MeteorSeed(0.94f, 0.42f, 158f, 0.58f, 0.20f, 6.9f, 2.1f, 5.2f, 1.6f, Color(0xFFFFFFFF), Color(0xFF60A5FA)),
            MeteorSeed(0.05f, 0.58f, 24f, 0.50f, 0.16f, 8.7f, 2.3f, 1.3f, 1.3f, Color(0xFFBAE6FD), Color(0xFF0EA5E9)),
            MeteorSeed(0.74f, 0.08f, 128f, 0.46f, 0.16f, 7.7f, 1.9f, 3.3f, 1.4f, Color(0xFFFDE68A), Color(0xFFD4AF37)),
            MeteorSeed(0.14f, 0.78f, -28f, 0.54f, 0.17f, 9.2f, 2.4f, 6.1f, 1.5f, Color(0xFFE0E7FF), Color(0xFF818CF8)),
            MeteorSeed(0.84f, 0.76f, -152f, 0.50f, 0.16f, 7.9f, 2.0f, 4.7f, 1.3f, Color(0xFFFFFFFF), Color(0xFF7DD3FC))
        )
    }

    val nebulaBitmap = ImageBitmap.imageResource(R.drawable.img_cosmic_nebula_clouds)
    val earthMapBitmap = ImageBitmap.imageResource(R.drawable.img_earth_equirectangular)
    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SlateVoid)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                if (abs(rootOriginInRoot.x - pos.x) > 0.5f || abs(rootOriginInRoot.y - pos.y) > 0.5f) {
                    rootOriginInRoot = pos
                }
            }
    ) {
        // 1A. Realistic Milky Way galaxy core gliding calmly counter-clockwise & parallax-drifting
        Image(
            painter = painterResource(R.drawable.img_milky_way_nebula),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val elapsedMs = elapsedNanos / 1_000_000.0
                    val elapsedSec = (elapsedMs / 1_000.0).toFloat()
                    val breatheScale = 1.52f + 0.08f * sin(elapsedSec * 0.08f)
                    scaleX = breatheScale
                    scaleY = breatheScale
                    rotationZ = -(((elapsedMs / SPACE_PRIMARY_ROTATE_PERIOD_MS) * 360.0) % 360.0).toFloat()
                    translationX = size.width * 0.048f * cos(elapsedSec * 0.07f)
                    translationY = size.height * 0.048f * sin(elapsedSec * 0.055f)
                    alpha = 0.96f
                }
        )

        // 1B. Screen-blended realistic emission nebulae, cosmic rays, drifting stars, & dynamic meteor trails
        Canvas(modifier = Modifier.fillMaxSize()) {
            val elapsedMs = elapsedNanos / 1_000_000.0
            val elapsedSec = (elapsedMs / 1_000.0).toFloat()
            val pulseWave = ((sin((elapsedMs / PULSE_PERIOD_MS) * 2.0 * PI) + 1.0) * 0.5).toFloat()
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxDim = maxOf(size.width, size.height)

            // Realistic emission nebula clouds gliding calmly over the Milky Way via BlendMode.Screen
            val nebulaSide = (maxDim * (1.44f + 0.11f * cos(elapsedSec * 0.075f + 1.2f))).roundToInt()
            val nebulaCenter = Offset(
                x = center.x - size.width * 0.055f * sin(elapsedSec * 0.065f),
                y = center.y + size.height * 0.055f * cos(elapsedSec * 0.08f)
            )
            val nebulaAngle = -75f - (((elapsedMs / SPACE_SECONDARY_ROTATE_PERIOD_MS) * 360.0) % 360.0).toFloat()
            rotate(degrees = nebulaAngle, pivot = nebulaCenter) {
                drawImage(
                    image = nebulaBitmap,
                    dstOffset = IntOffset(
                        x = (nebulaCenter.x - nebulaSide / 2f).roundToInt(),
                        y = (nebulaCenter.y - nebulaSide / 2f).roundToInt()
                    ),
                    dstSize = IntSize(nebulaSide, nebulaSide),
                    alpha = 0.72f + 0.12f * sin(elapsedSec * 0.10f),
                    blendMode = BlendMode.Screen
                )
            }

            // Subtle breathing outer vignette (leaves central Milky Way & nebulae crisp and vivid)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF070D1D).copy(alpha = 0.28f),
                        SlateVoid.copy(alpha = 0.64f)
                    ),
                    center = Offset(
                        x = center.x + size.width * 0.04f * cos(elapsedSec * 0.075f),
                        y = center.y + size.height * 0.04f * sin(elapsedSec * 0.06f)
                    ),
                    radius = maxDim * (0.70f + 0.07f * pulseWave)
                )
            )

            // Primary cosmic nebula rays rotating calmly counter-clockwise (opposite Earth's clockwise spin)
            val primaryNebulaAngle = -(((elapsedMs / NEBULA_SWEEP_PERIOD_MS) * 360.0) % 360.0).toFloat()
            rotate(degrees = primaryNebulaAngle, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF1D4ED8).copy(alpha = 0.15f),
                            Color.Transparent,
                            Color(0xFF7C3AED).copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    radius = maxDim * (0.68f + 0.06f * sin(elapsedSec * 0.10f)),
                    center = center
                )
            }

            // Secondary intertwined cosmic nebula sweep counter-rotating calmly at a distinct period & radial phase
            val secondaryNebulaAngle = -(((elapsedMs / NEBULA_SECONDARY_PERIOD_MS) * 360.0) % 360.0).toFloat()
            rotate(degrees = secondaryNebulaAngle + 45f, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF0EA5E9).copy(alpha = 0.11f),
                            Color.Transparent,
                            Color(0xFFD4AF37).copy(alpha = 0.09f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    radius = maxDim * (0.64f + 0.06f * cos(elapsedSec * 0.08f)),
                    center = center
                )
            }

            // Outer-field cosmic stars revolving counter-clockwise & breathing inward/outward dynamically
            for (i in 0 until 28) {
                val star = cosmicStars[i]
                val theta = star.baseAngleRad - elapsedSec * star.angularSpeedRadPerSec
                val breatheRadius = star.radiusFraction * (1f + star.radialAmp * sin(elapsedSec * star.radialFreq + star.radialPhaseRad))
                val starCenter = Offset(
                    x = center.x + maxDim * breatheRadius * cos(theta),
                    y = center.y + maxDim * breatheRadius * sin(theta)
                )
                val subtleShimmer = 0.03f * sin(elapsedSec * star.shimmerSpeedRad + star.shimmerPhaseRad)
                val alpha = (star.baseAlpha + subtleShimmer).coerceIn(0.30f, 0.90f)
                val radPx = star.dotRadiusDp.dp.toPx()

                drawCircle(
                    color = star.tint.copy(alpha = alpha * 0.22f),
                    radius = radPx * 2.2f,
                    center = starCenter
                )
                drawCircle(
                    color = star.tint.copy(alpha = alpha),
                    radius = radPx,
                    center = starCenter
                )
            }

            // Harmonious dynamic meteor trails appearing and fading smoothly across deep space
            meteors.forEach { meteor ->
                val cycleTime = (elapsedSec + meteor.phaseOffsetSec) % meteor.cyclePeriodSec
                if (cycleTime <= meteor.activeDurationSec) {
                    val u = (cycleTime / meteor.activeDurationSec).coerceIn(0f, 1f)
                    val easedU = 1f - (1f - u) * (1f - u) * (1f - 0.30f * u)
                    val fadeIn = (u / 0.22f).coerceIn(0f, 1f)
                    val fadeOut = ((1f - u) / 0.38f).coerceIn(0f, 1f)
                    val envelope = sin(fadeIn * (PI.toFloat() / 2f)) * sin(fadeOut * (PI.toFloat() / 2f))

                    if (envelope > 0.01f) {
                        val totalDist = maxDim * meteor.travelDistanceFrac
                        val headDist = totalDist * easedU
                        val dynamicTrailLen = maxDim * meteor.trailLengthFrac * (0.30f + 0.70f * envelope)
                        val tailDist = (headDist - dynamicTrailLen).coerceAtLeast(0f)

                        val rad = meteor.angleDeg * (PI.toFloat() / 180f)
                        val dirX = cos(rad)
                        val dirY = sin(rad)
                        val origin = Offset(size.width * meteor.startXFrac, size.height * meteor.startYFrac)
                        val head = Offset(origin.x + dirX * headDist, origin.y + dirY * headDist)
                        val tail = Offset(origin.x + dirX * tailDist, origin.y + dirY * tailDist)

                        if ((head - tail).getDistance() > 2f) {
                            // Outer glowing plasma wake
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        meteor.tailColor.copy(alpha = 0.20f * envelope),
                                        meteor.coreColor.copy(alpha = 0.55f * envelope)
                                    ),
                                    start = tail,
                                    end = head
                                ),
                                start = tail,
                                end = head,
                                strokeWidth = (meteor.thicknessDp * 3.0f).dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            // Crisp luminous core streak
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        meteor.tailColor.copy(alpha = 0.55f * envelope),
                                        Color.White.copy(alpha = 0.96f * envelope)
                                    ),
                                    start = tail,
                                    end = head
                                ),
                                start = tail,
                                end = head,
                                strokeWidth = meteor.thicknessDp.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            // Meteor head flare
                            val headRad = (meteor.thicknessDp * 1.45f).dp.toPx()
                            drawCircle(
                                color = meteor.tailColor.copy(alpha = 0.44f * envelope),
                                radius = headRad * 3.4f,
                                center = head
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.98f * envelope),
                                radius = headRad,
                                center = head
                            )
                        }
                    }
                }
            }
        }

        // 2. Full-screen container centering Earth & its orbits directly on the chessboard center
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val sceneSize = minOf(maxWidth, maxHeight)
            val density = LocalDensity.current
            val scenePx = with(density) { sceneSize.toPx() }
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val maxHeightPx = with(density) { maxHeight.toPx() }

            val useRail = maxWidth >= 680.dp
            val railWidth = if (useRail) 80.dp else 0.dp
            val railWidthPx = with(density) { railWidth.toPx() }
            val fallbackBoardSize = (minOf(maxWidth - railWidth, 640.dp) - 32.dp).coerceAtLeast(160.dp)
            val fallbackBoardPx = with(density) { fallbackBoardSize.toPx() }
            val rawBoardPx = boardBoundsInRoot?.width ?: fallbackBoardPx
            val effectiveBoardPx = minOf(rawBoardPx, maxHeightPx * 0.80f)
            val effectiveBoardSize = with(density) { effectiveBoardPx.toDp() }
            val squareSize = effectiveBoardSize / 8f

            val topInsetPx = WindowInsets.safeDrawing.getTop(density).toFloat()
            val fallbackCenterXPx = railWidthPx + (maxWidthPx - railWidthPx) * 0.5f
            val fallbackCenterYPx = topInsetPx + with(density) { 106.dp.toPx() } + effectiveBoardPx * 0.5f

            // Earth coordinates centered directly in the middle of the chessboard
            val earthCenterXPx = boardBoundsInRoot?.let { it.center.x - rootOriginInRoot.x } ?: fallbackCenterXPx
            val earthCenterYPx = boardBoundsInRoot?.let { it.center.y - rootOriginInRoot.y } ?: fallbackCenterYPx

            // Earth diameter scaled cleanly to 6x6 squares of the 8x8 chessboard
            val earthDiameter = squareSize * 6f
            val earthDiameterPx = with(density) { earthDiameter.toPx() }

            // Concentric orbital center & radii aligned with Earth at the chessboard center
            val orbitCenterXPx = earthCenterXPx
            val orbitCenterYPx = earthCenterYPx
            val orbitRadiusX = effectiveBoardPx * 0.46f
            val orbitRadiusY = effectiveBoardPx * 0.39f

            Box(modifier = Modifier.fillMaxSize()) {
                // Slowed-down intertwined counter-rotating cosmic rings, drifting stars, & orbital particles
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val elapsedMs = elapsedNanos / 1_000_000.0
                    val elapsedSec = (elapsedMs / 1_000.0).toFloat()
                    // Negative spin for counter-clockwise motion opposite Earth's clockwise spin
                    val outerRingSpin = -(((elapsedMs / OUTER_RING_PERIOD_MS) * 360.0) % 360.0).toFloat()
                    val secondaryRingSpin = -(((elapsedMs / SECONDARY_RING_PERIOD_MS) * 360.0) % 360.0).toFloat()
                    val pulseWave = ((sin((elapsedMs / PULSE_PERIOD_MS) * 2.0 * PI) + 1.0) * 0.5).toFloat()

                    val cx = orbitCenterXPx
                    val cy = orbitCenterYPx
                    val earthCx = earthCenterXPx
                    val earthCy = earthCenterYPx
                    val sceneCenter = Offset(cx, cy)

                    // Inner scene stars drifting calmly counter-clockwise with gentle radial breathing
                    for (i in 28 until cosmicStars.size) {
                        val star = cosmicStars[i]
                        val theta = star.baseAngleRad - elapsedSec * (star.angularSpeedRadPerSec * 1.05f)
                        val breatheRadius = star.radiusFraction * 0.86f *
                            (1f + star.radialAmp * sin(elapsedSec * star.radialFreq + star.radialPhaseRad))
                        val starCenter = Offset(
                            x = cx + scenePx * breatheRadius * cos(theta),
                            y = cy + scenePx * breatheRadius * sin(theta)
                        )
                        val subtleShimmer = 0.03f * sin(elapsedSec * star.shimmerSpeedRad + star.shimmerPhaseRad)
                        val alpha = (star.baseAlpha + subtleShimmer).coerceIn(0.30f, 0.90f)
                        val radPx = star.dotRadiusDp.dp.toPx()

                        drawCircle(
                            color = star.tint.copy(alpha = alpha * 0.22f),
                            radius = radPx * 2.2f,
                            center = starCenter
                        )
                        drawCircle(
                            color = star.tint.copy(alpha = alpha),
                            radius = radPx,
                            center = starCenter
                        )
                    }

                    // Earth atmospheric glow halo scaled proportionally to the chessboard-sized Earth
                    val glowRadius = earthDiameterPx * (0.65f + 0.04f * pulseWave)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.28f + 0.06f * pulseWave),
                                Color(0xFF2563EB).copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(earthCx, earthCy),
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = Offset(earthCx, earthCy)
                    )

                    // Ring 1: Slowed primary tilted orbital track rotating counter-clockwise & breathing radially
                    val ring1Scale = 0.98f + 0.09f * sin(elapsedSec * 0.45f)
                    val ring1Rx = orbitRadiusX * ring1Scale
                    val ring1Ry = orbitRadiusY * ring1Scale
                    rotate(degrees = -14f + outerRingSpin * 0.5f, pivot = sceneCenter) {
                        drawOval(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFF60A5FA).copy(alpha = 0.14f),
                                    Color(0xFF93C5FD).copy(alpha = 0.52f),
                                    Color(0xFFFDE68A).copy(alpha = 0.42f),
                                    Color(0xFF38BDF8).copy(alpha = 0.22f),
                                    Color(0xFF60A5FA).copy(alpha = 0.14f)
                                ),
                                center = sceneCenter
                            ),
                            topLeft = Offset(cx - ring1Rx, cy - ring1Ry),
                            size = Size(ring1Rx * 2f, ring1Ry * 2f),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }

                    // Ring 2: Slowed intertwined counter-tilted dashed celestial arc (out-of-phase convergence/divergence)
                    val ring2Scale = 1.07f + 0.11f * sin(elapsedSec * 0.45f + 2.1f)
                    val ring2Rx = orbitRadiusX * ring2Scale
                    val ring2Ry = orbitRadiusY * ring2Scale
                    rotate(degrees = 16f + outerRingSpin * 0.5f, pivot = sceneCenter) {
                        drawOval(
                            color = Color(0xFFD4AF37).copy(alpha = 0.30f + 0.07f * pulseWave),
                            topLeft = Offset(cx - ring2Rx, cy - ring2Ry),
                            size = Size(ring2Rx * 2f, ring2Ry * 2f),
                            style = Stroke(
                                width = 1.3.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 20f), phase = outerRingSpin)
                            )
                        )
                    }

                    // Ring 3: Slowed overlapping oblique cosmic ring converging & diverging dynamically
                    val ring3Scale = 1.02f + 0.12f * sin(elapsedSec * 0.55f + 4.2f)
                    val ring3Rx = orbitRadiusX * ring3Scale
                    val ring3Ry = orbitRadiusY * ring3Scale * 0.88f
                    rotate(degrees = 4f + secondaryRingSpin * 0.5f, pivot = sceneCenter) {
                        drawOval(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFFC4B5FD).copy(alpha = 0.10f),
                                    Color(0xFF7DD3FC).copy(alpha = 0.40f),
                                    Color(0xFFC4B5FD).copy(alpha = 0.32f),
                                    Color(0xFF7DD3FC).copy(alpha = 0.12f),
                                    Color(0xFFC4B5FD).copy(alpha = 0.10f)
                                ),
                                center = sceneCenter
                            ),
                            topLeft = Offset(cx - ring3Rx, cy - ring3Ry),
                            size = Size(ring3Rx * 2f, ring3Ry * 2f),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }

                    // Slowed continuously flowing counter-clockwise orbital particles with converging/diverging lanes
                    orbitalParticles.forEach { p ->
                        val angleDeg = p.baseAngleDeg -
                            (((elapsedMs / p.periodMs) * 360.0) % 360.0).toFloat()
                        val breathe = 1f + p.radialAmp * sin(elapsedSec * p.radialFreq + p.radialPhaseRad)
                        val rx = orbitRadiusX * p.orbitScale * breathe
                        val ry = orbitRadiusY * p.orbitScale * breathe
                        val dynamicTiltDeg = p.tiltOffsetDeg +
                            p.tiltOscillationDeg * sin(elapsedSec * 0.28f + p.radialPhaseRad)
                        val tiltRad = dynamicTiltDeg * (PI.toFloat() / 180f)
                        val cosTilt = cos(tiltRad)
                        val sinTilt = sin(tiltRad)

                        fun orbitPoint(deg: Float): Offset {
                            val rad = deg * (PI.toFloat() / 180f)
                            val lx = rx * cos(rad)
                            val ly = ry * sin(rad)
                            return Offset(
                                x = cx + lx * cosTilt - ly * sinTilt,
                                y = cy + lx * sinTilt + ly * cosTilt
                            )
                        }

                        if (p.hasTrail) {
                            for (step in 1..4) {
                                // Trailing behind counter-clockwise motion (+)
                                val trailDeg = angleDeg + step * 3.8f
                                val trailPos = orbitPoint(trailDeg)
                                val fade = (5 - step) / 5f
                                drawCircle(
                                    color = p.tint.copy(alpha = 0.48f * fade),
                                    radius = (p.radiusDp * (0.45f + 0.45f * fade)).dp.toPx(),
                                    center = trailPos
                                )
                            }
                        }

                        val headPos = orbitPoint(angleDeg)
                        val headRadius = p.radiusDp.dp.toPx()
                        drawCircle(
                            color = p.tint.copy(alpha = 0.34f),
                            radius = headRadius * 2.8f,
                            center = headPos
                        )
                        drawCircle(
                            color = p.tint.copy(alpha = 0.96f),
                            radius = headRadius,
                            center = headPos
                        )
                    }
                }

                // 3. Stationary Chessboard-Centered Earth Spinning Purely Around Its Own Local Polar Axis
                LocalAxisEarthGlobe(
                    earthDiameter = earthDiameter,
                    earthMapBitmap = earthMapBitmap,
                    elapsedProvider = { elapsedNanos },
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (earthCenterXPx - earthDiameterPx / 2f).roundToInt(),
                            y = (earthCenterYPx - earthDiameterPx / 2f).roundToInt()
                        )
                    }
                )

                // 4. Three Icons Orbiting Slowly Counter-Clockwise (Opposite Earth) on Intertwined Dynamic Orbits
                val chatSize = earthDiameter * (104f / 512f)
                val badgeSize = earthDiameter * (92f / 512f)
                val orbitCenterPx = Offset(orbitCenterXPx, orbitCenterYPx)

                OrbitingIcon(
                    drawableRes = R.drawable.madar_icon_chat,
                    iconSizeDp = chatSize,
                    baseAngleDeg = -90f,
                    orbitPeriodMs = ORBIT_CHAT_PERIOD_MS,
                    baseTiltDeg = -12f,
                    tiltOscillationAmp = 6f,
                    radialBreathingAmp = 0.13f,
                    radialBreathingFreq = 0.40f,
                    radialPhaseRad = 0.0f,
                    elapsedProvider = { elapsedNanos },
                    centerPx = orbitCenterPx,
                    orbitRadiusX = orbitRadiusX * 0.97f,
                    orbitRadiusY = orbitRadiusY * 0.97f
                )

                OrbitingIcon(
                    drawableRes = R.drawable.madar_icon_video,
                    iconSizeDp = badgeSize,
                    baseAngleDeg = 145f,
                    orbitPeriodMs = ORBIT_VIDEO_PERIOD_MS,
                    baseTiltDeg = 16f,
                    tiltOscillationAmp = -7f,
                    radialBreathingAmp = 0.14f,
                    radialBreathingFreq = 0.48f,
                    radialPhaseRad = 2.1f,
                    elapsedProvider = { elapsedNanos },
                    centerPx = orbitCenterPx,
                    orbitRadiusX = orbitRadiusX * 0.94f,
                    orbitRadiusY = orbitRadiusY * 0.94f
                )

                OrbitingIcon(
                    drawableRes = R.drawable.madar_icon_camera,
                    iconSizeDp = badgeSize,
                    baseAngleDeg = 35f,
                    orbitPeriodMs = ORBIT_CAMERA_PERIOD_MS,
                    baseTiltDeg = -4f,
                    tiltOscillationAmp = 8f,
                    radialBreathingAmp = 0.13f,
                    radialBreathingFreq = 0.34f,
                    radialPhaseRad = 4.2f,
                    elapsedProvider = { elapsedNanos },
                    centerPx = orbitCenterPx,
                    orbitRadiusX = orbitRadiusX * 1.00f,
                    orbitRadiusY = orbitRadiusY * 1.00f
                )

                // 5. Crisp golden "Madar" calligraphy anchored cleanly below the orbits
                Image(
                    painter = painterResource(R.drawable.madar_logo_text),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(sceneSize)
                        .align(Alignment.Center)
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
    orbitPeriodMs: Double,
    baseTiltDeg: Float,
    tiltOscillationAmp: Float,
    radialBreathingAmp: Float,
    radialBreathingFreq: Float,
    radialPhaseRad: Float,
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
                val elapsedSec = (elapsedMs / 1_000.0).toFloat()
                // Counter-clockwise orbital progression (opposite Earth's clockwise spin)
                val orbitAngleDeg = -(((elapsedMs / orbitPeriodMs) * 360.0) % 360.0).toFloat()
                val angleRad = (baseAngleDeg + orbitAngleDeg) * (PI.toFloat() / 180f)

                val breathe = 1f + radialBreathingAmp * sin(elapsedSec * radialBreathingFreq + radialPhaseRad)
                val dynamicRx = orbitRadiusX * breathe
                val dynamicRy = orbitRadiusY * breathe

                val sinVal = sin(angleRad)
                val cosVal = cos(angleRad)
                val lx = dynamicRx * cosVal
                val ly = dynamicRy * sinVal

                val dynamicTiltRad = (baseTiltDeg + tiltOscillationAmp * sin(elapsedSec * 0.26f + radialPhaseRad)) *
                    (PI.toFloat() / 180f)
                val cosTilt = cos(dynamicTiltRad)
                val sinTilt = sin(dynamicTiltRad)

                val posX = centerPx.x + lx * cosTilt - ly * sinTilt
                val posY = centerPx.y + lx * sinTilt + ly * cosTilt
                val depthScale = 0.94f + 0.10f * sinVal

                translationX = posX - sizePx / 2f
                translationY = posY - sizePx / 2f
                scaleX = depthScale
                scaleY = depthScale
                rotationZ = -cosVal * 4f
                alpha = 0.92f + 0.08f * ((sinVal + 1f) * 0.5f)
            }
    )
}

@Composable
private fun LocalAxisEarthGlobe(
    earthDiameter: Dp,
    earthMapBitmap: ImageBitmap,
    elapsedProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    val runtimeShader = remember(earthMapBitmap) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val shader = RuntimeShader(EARTH_SPHERE_AGSL)
                val bitmapShader = BitmapShader(
                    earthMapBitmap.asAndroidBitmap(),
                    Shader.TileMode.REPEAT,
                    Shader.TileMode.CLAMP
                )
                shader.setInputShader("earthTex", bitmapShader)
                shader.setFloatUniform(
                    "texSize",
                    earthMapBitmap.width.toFloat(),
                    earthMapBitmap.height.toFloat()
                )
                shader.setFloatUniform(
                    "axialTiltRad",
                    EARTH_AXIAL_TILT_DEG * (PI.toFloat() / 180f)
                )
                shader
            }.getOrNull()
        } else {
            null
        }
    }

    val spherePath = remember { Path() }

    Canvas(modifier = modifier.size(earthDiameter)) {
        val elapsedMs = elapsedProvider() / 1_000_000.0
        val spinRad = (((elapsedMs / EARTH_SPIN_PERIOD_MS) * 2.0 * PI) % (2.0 * PI)).toFloat()

        if (runtimeShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runtimeShader.setFloatUniform("resolution", size.width, size.height)
            runtimeShader.setFloatUniform("spinRad", spinRad)
            drawRect(brush = ShaderBrush(runtimeShader))
        } else {
            // Fallback spherical longitude strip renderer around local polar axis (API 24-32 / Robolectric)
            val radius = minOf(size.width, size.height) * 0.495f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val left = center.x - radius
            val top = center.y - radius
            val diameter = radius * 2f

            spherePath.reset()
            spherePath.addOval(Rect(left, top, left + diameter, top + diameter))

            clipPath(spherePath) {
                rotate(degrees = EARTH_AXIAL_TILT_DEG, pivot = center) {
                    val texW = earthMapBitmap.width
                    val texH = earthMapBitmap.height
                    val slices = 32
                    for (s in 0 until slices) {
                        val f0 = (s.toFloat() / slices) * 2f - 1f
                        val f1 = ((s + 1).toFloat() / slices) * 2f - 1f
                        val lon0 = asin(f0.coerceIn(-0.999f, 0.999f))
                        val lon1 = asin(f1.coerceIn(-0.999f, 0.999f))

                        val u0 = (((lon0 - spinRad) / (2f * PI.toFloat()) + 0.5f) % 1f + 1f) % 1f
                        val u1 = (((lon1 - spinRad) / (2f * PI.toFloat()) + 0.5f) % 1f + 1f) % 1f
                        val dstX0 = (center.x + f0 * radius).roundToInt()
                        val dstX1 = (center.x + f1 * radius).roundToInt().coerceAtLeast(dstX0 + 1)

                        val srcX0 = (u0 * texW).roundToInt().coerceIn(0, texW - 1)
                        val srcX1 = (u1 * texW).roundToInt().coerceIn(0, texW)
                        if (srcX1 > srcX0) {
                            drawImage(
                                image = earthMapBitmap,
                                srcOffset = IntOffset(srcX0, 0),
                                srcSize = IntSize((srcX1 - srcX0).coerceAtLeast(1), texH),
                                dstOffset = IntOffset(dstX0, top.roundToInt()),
                                dstSize = IntSize(dstX1 - dstX0, diameter.roundToInt().coerceAtLeast(1))
                            )
                        } else {
                            drawImage(
                                image = earthMapBitmap,
                                srcOffset = IntOffset(srcX0, 0),
                                srcSize = IntSize((texW - srcX0).coerceAtLeast(1), texH),
                                dstOffset = IntOffset(dstX0, top.roundToInt()),
                                dstSize = IntSize(dstX1 - dstX0, diameter.roundToInt().coerceAtLeast(1))
                            )
                        }
                    }
                }

                // 3D spherical lighting + Fresnel blue atmospheric rim
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF020617).copy(alpha = 0.22f),
                            Color(0xFF38BDF8).copy(alpha = 0.42f)
                        ),
                        center = Offset(center.x - radius * 0.22f, center.y - radius * 0.22f),
                        radius = radius * 1.15f
                    ),
                    radius = radius,
                    center = center
                )
            }
        }
    }
}
