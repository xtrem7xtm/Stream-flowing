package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AzureBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact, YouTube-sized Play-Store-inspired rotating & shape-morphing loader.
 * Continuously morphs seamlessly between rounded polygon shapes (squircle -> clover ->
 * scallop -> soft triangle) while rotating with zero visible loop seam and zero text clutter.
 */
@Composable
fun MorphingStreamLoader(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    primaryColor: Color = ElectricCyan,
    secondaryColor: Color = TextPrimary,
    showBackdrop: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "morph_stream_loader")

    // Continuous 360 rotation
    val rotationDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "morph_rotation"
    )

    // Continuous morph phase over [0, 2*PI] so start and end values match identically
    val morphPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "morph_phase"
    )

    // Variable Play-Store-style outer sweep angle breathing smoothly
    val sweepAngle by transition.animateFloat(
        initialValue = 95f,
        targetValue = 260f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweep_angle"
    )

    val path = remember { Path() }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showBackdrop) {
                    Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                } else {
                    Modifier
                }
            )
            .testTag("morphing_stream_loader"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val baseRadius = (minOf(w, h) / 2f) * 0.68f
            val strokePx = (minOf(w, h) * 0.085f).coerceIn(2.dp.toPx(), 4.dp.toPx())

            // Periodic weights for seamless shape morphing
            val c1 = cos(morphPhase.toDouble()).toFloat()
            val s1 = sin(morphPhase.toDouble()).toFloat()
            val c2 = cos((2f * morphPhase).toDouble()).toFloat()

            val lobe3Amp = 0.085f * (0.5f + 0.5f * c1)
            val lobe4Amp = 0.135f * (0.5f + 0.5f * s1)
            val lobe6Amp = 0.095f * (0.5f - 0.5f * c2)

            path.reset()
            val steps = 84
            for (i in 0 until steps) {
                val theta = (2.0 * PI * i / steps).toFloat()
                val mod = 1f +
                    lobe3Amp * cos(3.0 * theta).toFloat() +
                    lobe4Amp * cos(4.0 * theta).toFloat() +
                    lobe6Amp * cos(6.0 * theta).toFloat()
                val r = baseRadius * mod
                val x = cx + r * cos(theta.toDouble()).toFloat()
                val y = cy + r * sin(theta.toDouble()).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()

            // Rotating morphing core silhouette + outline
            rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
                drawPath(
                    path = path,
                    color = primaryColor.copy(alpha = 0.16f)
                )
                drawPath(
                    path = path,
                    brush = Brush.sweepGradient(
                        colors = listOf(primaryColor, secondaryColor, AzureBlue, primaryColor),
                        center = Offset(cx, cy)
                    ),
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // Thin Play-Store-style sweeping accent arc outside
            val arcInset = strokePx * 0.65f
            rotate(degrees = -rotationDeg * 1.45f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryColor.copy(alpha = 0.9f),
                            secondaryColor
                        ),
                        center = Offset(cx, cy)
                    ),
                    startAngle = 0f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = Size(w - arcInset * 2f, h - arcInset * 2f),
                    style = Stroke(width = (strokePx * 0.65f).coerceAtLeast(1.8.dp.toPx()), cap = StrokeCap.Round)
                )
            }
        }
    }
}

/**
 * Seamless, continuous launch screen animation while the app initializes playlists,
 * database state, and the initial live stream. Uses continuous periodic trigonometry so
 * there is no perceptible loop boundary regardless of how long startup takes.
 */
@Composable
fun StreamFlowLaunchScreen(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "streamflow_launch")

    // Single seamless continuous cycle [0, 2*PI] + full rotation [0, 360]
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "launch_phase"
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "launch_rotation"
    )
    val shimmerFraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "launch_shimmer"
    )

    val auraBreath = 0.5f + 0.5f * sin(phase.toDouble()).toFloat()
    val morphPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("streamflow_launch_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Ambient studio glow using seamless sinusoidal breathing
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.45f
            val maxDim = maxOf(size.width, size.height)
            val glowRadius = maxDim * (0.36f + 0.06f * auraBreath)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricCyan.copy(alpha = 0.13f + 0.05f * auraBreath),
                        AzureBlue.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(cx, cy)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            // Center morphing broadcast emblem
            Box(
                modifier = Modifier.size(108.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rOuter = (minOf(size.width, size.height) / 2f) * 0.92f
                    val rMorph = rOuter * 0.78f

                    // Outer orbital arcs rotating smoothly in opposite directions
                    rotate(degrees = rotation, pivot = Offset(cx, cy)) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ElectricCyan.copy(alpha = 0.85f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy)
                            ),
                            startAngle = 0f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(cx - rOuter, cy - rOuter),
                            size = Size(rOuter * 2f, rOuter * 2f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    rotate(degrees = -rotation * 2f, pivot = Offset(cx, cy)) {
                        drawArc(
                            color = AzureBlue.copy(alpha = 0.55f),
                            startAngle = 40f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(cx - rOuter * 0.88f, cy - rOuter * 0.88f),
                            size = Size(rOuter * 1.76f, rOuter * 1.76f),
                            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Seamless morphing rounded crest
                    val c1 = cos(phase.toDouble()).toFloat()
                    val s1 = sin(phase.toDouble()).toFloat()
                    val c2 = cos((2f * phase).toDouble()).toFloat()

                    val a3 = 0.06f * (0.5f + 0.5f * c1)
                    val a4 = 0.11f * (0.5f + 0.5f * s1)
                    val a6 = 0.07f * (0.5f - 0.5f * c2)

                    morphPath.reset()
                    val steps = 90
                    for (i in 0 until steps) {
                        val theta = (2.0 * PI * i / steps).toFloat()
                        val mod = 1f +
                            a3 * cos(3.0 * theta).toFloat() +
                            a4 * cos(4.0 * theta).toFloat() +
                            a6 * cos(6.0 * theta).toFloat()
                        val rad = rMorph * mod
                        val x = cx + rad * cos(theta.toDouble()).toFloat()
                        val y = cy + rad * sin(theta.toDouble()).toFloat()
                        if (i == 0) morphPath.moveTo(x, y) else morphPath.lineTo(x, y)
                    }
                    morphPath.close()

                    rotate(degrees = rotation * 0.5f, pivot = Offset(cx, cy)) {
                        drawPath(
                            path = morphPath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF172B42),
                                    Color(0xFF111827)
                                )
                            )
                        )
                        drawPath(
                            path = morphPath,
                            brush = Brush.sweepGradient(
                                colors = listOf(ElectricCyan, AzureBlue, TextPrimary.copy(alpha = 0.7f), ElectricCyan),
                                center = Offset(cx, cy)
                            ),
                            style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.LiveTv,
                    contentDescription = "StreamFlow",
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "StreamFlow",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = TextPrimary
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "LIVE TV  •  EPG  •  CATCH-UP",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                color = TextSecondary
            )

            Spacer(Modifier.height(28.dp))

            // Seamless traveling light bar (wraps smoothly off-screen so loop is invisible)
            Box(
                modifier = Modifier
                    .width(148.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val beamWidth = size.width * 0.48f
                    val travel = size.width + beamWidth
                    val startX = -beamWidth + travel * shimmerFraction
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ElectricCyan,
                                TextPrimary,
                                AzureBlue,
                                Color.Transparent
                            ),
                            startX = startX,
                            endX = startX + beamWidth
                        )
                    )
                }
            }
        }
    }
}
