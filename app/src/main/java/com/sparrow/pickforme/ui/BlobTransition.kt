package com.sparrow.pickforme.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

val BlobBlue = Color(0xFF1F3BFF)
val BlobOrange = Color(0xFFFF6A2B)
val BlobYellow = Color(0xFFFFD22E)
val BlobPink = Color(0xFFF29AC4)
val BlobGreen = Color(0xFF2E9B4A)

private enum class Face { Happy, Surprised, Sleepy, Cool }

private data class BlobSpec(
    val color: Color,
    val cx: Float, // fraction of width
    val cy: Float, // fraction of height
    val radius: Float, // fraction of min(width, height)
    val phase: Float,
    val face: Face,
    val enterDelay: Long,
)

private val blobs = listOf(
    BlobSpec(BlobGreen, 0.22f, 0.08f, 0.30f, 0.0f, Face.Cool, 0),
    BlobSpec(BlobYellow, 0.85f, 0.16f, 0.36f, 1.3f, Face.Surprised, 90),
    BlobSpec(BlobPink, 0.06f, 0.42f, 0.26f, 2.1f, Face.Sleepy, 180),
    BlobSpec(BlobPink, 0.92f, 0.70f, 0.28f, 0.7f, Face.Happy, 270),
    BlobSpec(BlobOrange, 0.18f, 0.88f, 0.34f, 3.0f, Face.Happy, 360),
    BlobSpec(BlobYellow, 0.78f, 0.95f, 0.26f, 4.2f, Face.Cool, 450),
)

/**
 * Plays: blobs spring in -> hold & wobble -> collapse -> green circle wipes the screen.
 * [progress] is exposed so a ring indicator can mirror the same timeline.
 * Calls [onFinished] once the wipe has covered the screen.
 */
@Composable
fun BlobTransition(
    modifier: Modifier = Modifier,
    title: String = "PICK\nFOR\nME",
    onProgress: (Float) -> Unit = {},
    onFinished: () -> Unit,
) {
    val enter = remember { blobs.map { Animatable(0f) } }
    val collapse = remember { Animatable(0f) }
    val wipe = remember { Animatable(0f) }

    val wobble = rememberInfiniteTransition(label = "wobble")
    val t by wobble.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )

    LaunchedEffect(Unit) {
        coroutineScope {
            enter.forEachIndexed { i, a ->
                launch {
                    delay(blobs[i].enterDelay)
                    a.animateTo(
                        1f,
                        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow),
                    )
                }
            }
            launch {
                // overall 0..1 timeline for the ring
                val total = Animatable(0f)
                total.animateTo(1f, tween(TOTAL_MS, easing = LinearEasing)) { onProgress(value) }
            }
            delay(HOLD_UNTIL_MS)
            collapse.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            wipe.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
        onFinished()
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(BlobBlue)
            val base = minOf(size.width, size.height)
            blobs.forEachIndexed { i, b ->
                val s = enter[i].value * (1f - collapse.value)
                if (s <= 0.001f) return@forEachIndexed
                val wob = 1f + 0.04f * sin(t + b.phase)
                val center = Offset(size.width * b.cx, size.height * b.cy)
                rotate(degrees = 6f * sin(t + b.phase), pivot = center) {
                    scale(s * wob, pivot = center) {
                        drawBlob(center, base * b.radius, b)
                    }
                }
            }
            if (wipe.value > 0f) {
                val maxR = hypot(size.width, size.height)
                drawCircle(BlobGreen, radius = maxR * wipe.value, center = center)
            }
        }
        val titleAlpha = (enter[0].value * (1f - collapse.value)).coerceIn(0f, 1f)
        Text(
            text = title,
            color = Color.White.copy(alpha = titleAlpha),
            style = TextStyle(
                fontSize = 72.sp,
                lineHeight = 66.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp,
            ),
        )
    }
}

private const val HOLD_UNTIL_MS = 1900L
private const val TOTAL_MS = 3000

private fun DrawScope.drawBlob(c: Offset, r: Float, b: BlobSpec) {
    val path = Path()
    val steps = 72
    for (i in 0..steps) {
        val a = (i.toFloat() / steps) * 2f * PI.toFloat()
        val rr = r * (1f + 0.10f * sin(3f * a + b.phase) + 0.06f * sin(5f * a + b.phase * 2f))
        val x = c.x + rr * kotlin.math.cos(a)
        val y = c.y + rr * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, b.color)
    drawFace(c, r, b.face)
}

private fun DrawScope.drawFace(c: Offset, r: Float, face: Face) {
    val ink = BlobBlue
    val eyeDx = r * 0.28f
    val eyeY = c.y - r * 0.08f
    val stroke = Stroke(width = r * 0.045f, cap = StrokeCap.Round)
    when (face) {
        Face.Happy -> {
            listOf(-eyeDx, eyeDx).forEach { dx ->
                drawCircle(ink, r * 0.07f, Offset(c.x + dx, eyeY))
            }
            drawArc(
                ink, 10f, 160f, false,
                topLeft = Offset(c.x - r * 0.22f, c.y + r * 0.02f),
                size = Size(r * 0.44f, r * 0.3f), style = stroke,
            )
        }
        Face.Surprised -> {
            listOf(-eyeDx, eyeDx).forEach { dx ->
                drawCircle(Color.White, r * 0.12f, Offset(c.x + dx, eyeY))
                drawCircle(ink, r * 0.06f, Offset(c.x + dx, eyeY + r * 0.02f))
            }
            drawOval(ink, Offset(c.x - r * 0.08f, c.y + r * 0.18f), Size(r * 0.16f, r * 0.22f))
        }
        Face.Sleepy -> {
            listOf(-eyeDx, eyeDx).forEach { dx ->
                drawArc(
                    ink, 0f, 180f, false,
                    topLeft = Offset(c.x + dx - r * 0.1f, eyeY - r * 0.04f),
                    size = Size(r * 0.2f, r * 0.12f), style = stroke,
                )
            }
            drawArc(
                ink, 20f, 140f, false,
                topLeft = Offset(c.x - r * 0.15f, c.y + r * 0.1f),
                size = Size(r * 0.3f, r * 0.18f), style = stroke,
            )
        }
        Face.Cool -> {
            listOf(-eyeDx, eyeDx).forEach { dx ->
                drawCircle(ink, r * 0.11f, Offset(c.x + dx, eyeY), style = stroke)
            }
            drawLine(ink, Offset(c.x - eyeDx, eyeY), Offset(c.x + eyeDx, eyeY), r * 0.04f)
            drawLine(
                ink, Offset(c.x - r * 0.12f, c.y + r * 0.22f),
                Offset(c.x + r * 0.12f, c.y + r * 0.22f), r * 0.045f, StrokeCap.Round,
            )
        }
    }
}
