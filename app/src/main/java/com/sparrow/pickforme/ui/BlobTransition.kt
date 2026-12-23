package com.sparrow.pickforme.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

val BlobBlue = Color(0xFF1F3BFF)
val BlobOrange = Color(0xFFFF6A2B)
val BlobYellow = Color(0xFFFFD22E)
val BlobPink = Color(0xFFF29AC4)
val BlobGreen = Color(0xFF2E9B4A)

enum class Face { Happy, Surprised, Sleepy, Cool }
enum class Entry { Pop, Slide }

data class BlobSpec(
    val color: Color,
    val cx: Float, // fraction of width
    val cy: Float, // fraction of height
    val radius: Float, // fraction of the reference size
    val phase: Float,
    val face: Face,
    val enterDelay: Long = 0,
)

/** Everything that makes one transition / result screen look different from another. */
data class BlobTheme(
    val bg: Color,
    val wipe: Color, // colour the screen wipes to; also the next screen's background
    val title: String,
    val entry: Entry,
    val blobs: List<BlobSpec>,
    val header: List<BlobSpec>,
)

val IntroTheme = BlobTheme(
    bg = BlobBlue, wipe = BlobGreen, title = "PICK\nFOR\nME", entry = Entry.Pop,
    blobs = listOf(
        BlobSpec(BlobGreen, 0.22f, 0.08f, 0.30f, 0.0f, Face.Cool, 0),
        BlobSpec(BlobYellow, 0.85f, 0.16f, 0.36f, 1.3f, Face.Surprised, 90),
        BlobSpec(BlobPink, 0.06f, 0.42f, 0.26f, 2.1f, Face.Sleepy, 180),
        BlobSpec(BlobPink, 0.92f, 0.70f, 0.28f, 0.7f, Face.Happy, 270),
        BlobSpec(BlobOrange, 0.18f, 0.88f, 0.34f, 3.0f, Face.Happy, 360),
        BlobSpec(BlobYellow, 0.78f, 0.95f, 0.26f, 4.2f, Face.Cool, 450),
    ),
    header = listOf(
        BlobSpec(BlobOrange, 0.10f, 0.55f, 0.62f, 0.0f, Face.Happy),
        BlobSpec(BlobYellow, 0.42f, 0.35f, 0.58f, 1.3f, Face.Surprised),
        BlobSpec(BlobPink, 0.72f, 0.60f, 0.60f, 2.1f, Face.Sleepy),
        BlobSpec(BlobBlue, 0.97f, 0.30f, 0.50f, 3.2f, Face.Cool),
    ),
)

/** Option A: warm, blobs pop in with a bounce. */
val ThemeA = BlobTheme(
    bg = BlobOrange, wipe = BlobPink, title = "OPTION\nA", entry = Entry.Pop,
    blobs = listOf(
        BlobSpec(BlobYellow, 0.15f, 0.12f, 0.34f, 0.5f, Face.Happy, 0),
        BlobSpec(BlobBlue, 0.88f, 0.22f, 0.30f, 1.8f, Face.Surprised, 100),
        BlobSpec(BlobPink, 0.10f, 0.60f, 0.30f, 2.6f, Face.Cool, 200),
        BlobSpec(BlobGreen, 0.90f, 0.62f, 0.32f, 3.4f, Face.Sleepy, 300),
        BlobSpec(BlobYellow, 0.30f, 0.92f, 0.34f, 4.1f, Face.Surprised, 400),
        BlobSpec(BlobBlue, 0.80f, 0.95f, 0.28f, 5.0f, Face.Happy, 500),
    ),
    header = listOf(
        BlobSpec(BlobYellow, 0.12f, 0.50f, 0.62f, 0.4f, Face.Happy),
        BlobSpec(BlobBlue, 0.40f, 0.60f, 0.55f, 1.7f, Face.Surprised),
        BlobSpec(BlobGreen, 0.68f, 0.40f, 0.60f, 2.9f, Face.Sleepy),
        BlobSpec(BlobYellow, 0.95f, 0.62f, 0.52f, 3.8f, Face.Cool),
    ),
)

/** Option B: cool, blobs slide in from the edges. */
val ThemeB = BlobTheme(
    bg = BlobPink, wipe = BlobBlue, title = "OPTION\nB", entry = Entry.Slide,
    blobs = listOf(
        BlobSpec(BlobBlue, 0.20f, 0.10f, 0.32f, 0.9f, Face.Sleepy, 0),
        BlobSpec(BlobOrange, 0.86f, 0.14f, 0.34f, 2.2f, Face.Cool, 80),
        BlobSpec(BlobYellow, 0.06f, 0.50f, 0.30f, 3.1f, Face.Surprised, 160),
        BlobSpec(BlobGreen, 0.94f, 0.55f, 0.30f, 4.4f, Face.Happy, 240),
        BlobSpec(BlobOrange, 0.22f, 0.90f, 0.32f, 5.2f, Face.Happy, 320),
        BlobSpec(BlobBlue, 0.82f, 0.92f, 0.34f, 6.0f, Face.Cool, 400),
    ),
    header = listOf(
        BlobSpec(BlobBlue, 0.10f, 0.45f, 0.60f, 0.9f, Face.Sleepy),
        BlobSpec(BlobOrange, 0.38f, 0.60f, 0.58f, 2.2f, Face.Cool),
        BlobSpec(BlobYellow, 0.66f, 0.40f, 0.58f, 3.3f, Face.Surprised),
        BlobSpec(BlobGreen, 0.94f, 0.60f, 0.55f, 4.5f, Face.Happy),
    ),
)

private const val TAU = (2 * PI).toFloat()

/** Continuous 0..2π clock used for every wobble / blink so loops are seamless. */
@Composable
private fun rememberLoopClock(): State<Float> {
    val transition = rememberInfiniteTransition(label = "clock")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = TAU,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
}

/**
 * Plays: blobs enter -> hold & wobble -> collapse -> themed circle wipes the screen.
 * [onProgress] reports a 0..1 timeline so the ring in the corner can mirror it.
 */
@Composable
fun BlobTransition(
    theme: BlobTheme,
    modifier: Modifier = Modifier,
    onProgress: (Float) -> Unit = {},
    onFinished: () -> Unit,
) {
    val enter = remember { theme.blobs.map { Animatable(0f) } }
    val collapse = remember { Animatable(0f) }
    val wipe = remember { Animatable(0f) }
    val t by rememberLoopClock()

    LaunchedEffect(Unit) {
        coroutineScope {
            enter.forEachIndexed { i, a ->
                launch {
                    delay(theme.blobs[i].enterDelay)
                    a.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
                }
            }
            launch {
                Animatable(0f).animateTo(1f, tween(TOTAL_MS, easing = LinearEasing)) { onProgress(value) }
            }
            delay(HOLD_UNTIL_MS)
            collapse.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            wipe.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
        onFinished()
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(theme.bg)
            val base = minOf(size.width, size.height)
            val screenCenter = Offset(size.width / 2, size.height / 2)
            theme.blobs.forEachIndexed { i, b ->
                val e = enter[i].value
                val s = (if (theme.entry == Entry.Pop) e else e.coerceAtMost(1f)) * (1f - collapse.value)
                if (s <= 0.001f) return@forEachIndexed
                val home = Offset(size.width * b.cx, size.height * b.cy)
                val center = if (theme.entry == Entry.Slide) {
                    // start off-screen, away from the middle, and spring home
                    val dir = home - screenCenter
                    val len = hypot(dir.x, dir.y).coerceAtLeast(1f)
                    home + (dir / len) * (1f - e) * max(size.width, size.height)
                } else home
                val wob = 1f + 0.04f * sin(t + b.phase)
                val grow = if (theme.entry == Entry.Pop) s * wob else (1f - collapse.value) * wob
                rotate(degrees = 6f * sin(t + b.phase), pivot = center) {
                    scale(grow, pivot = center) { drawBlob(center, base * b.radius, b, t) }
                }
            }
            if (wipe.value > 0f) {
                drawCircle(theme.wipe, radius = hypot(size.width, size.height) * wipe.value, center = screenCenter)
            }
        }
        val titleAlpha = (enter[0].value * (1f - collapse.value)).coerceIn(0f, 1f)
        Text(
            text = theme.title,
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

/** Banner of blobs that keeps wobbling, blinking and talking for as long as it is on screen. */
@Composable
fun LoopingHeader(theme: BlobTheme, modifier: Modifier = Modifier) {
    val t by rememberLoopClock()
    Canvas(modifier) {
        theme.header.forEach { b ->
            val center = Offset(size.width * b.cx, size.height * b.cy + 6f * sin(t + b.phase))
            val wob = 1f + 0.05f * sin(t + b.phase)
            rotate(degrees = 7f * sin(t + b.phase), pivot = center) {
                scale(wob, pivot = center) { drawBlob(center, size.height * b.radius, b, t) }
            }
        }
    }
}

private const val HOLD_UNTIL_MS = 1900L
private const val TOTAL_MS = 3000

private fun DrawScope.drawBlob(c: Offset, r: Float, b: BlobSpec, t: Float) {
    val path = Path()
    val steps = 72
    // shape morphs slowly with t (whole-number multiples keep the loop seamless)
    for (i in 0..steps) {
        val a = (i.toFloat() / steps) * TAU
        val rr = r * (1f + 0.10f * sin(3f * a + b.phase + t) + 0.06f * sin(5f * a + b.phase * 2f - t))
        val x = c.x + rr * cos(a)
        val y = c.y + rr * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, b.color)
    drawFace(c, r, b, t)
}

private fun DrawScope.drawFace(c: Offset, r: Float, b: BlobSpec, t: Float) {
    val ink = if (b.color == BlobBlue) Color.White else BlobBlue
    val look = sin(t + b.phase) * r * 0.03f // pupils drift side to side
    // blink: eyes squash shut briefly once per loop, offset per blob
    val blinkPhase = (sin(t + b.phase * 1.7f) - 0.93f).coerceAtLeast(0f) / 0.07f
    val open = 1f - 0.9f * blinkPhase
    val talk = 0.5f + 0.5f * sin(2f * t + b.phase) // 0..1, two cycles per loop

    val eyeDx = r * 0.28f
    val eyeY = c.y - r * 0.08f
    val stroke = Stroke(width = r * 0.045f, cap = StrokeCap.Round)

    fun eye(dx: Float, radius: Float, fill: Color) {
        val rx = radius
        val ry = radius * open
        drawOval(fill, Offset(c.x + dx - rx, eyeY - ry), Size(rx * 2, ry * 2))
    }

    when (b.face) {
        Face.Happy -> {
            listOf(-eyeDx, eyeDx).forEach { eye(it + look, r * 0.07f, ink) }
            drawArc(
                ink, 10f, 160f, false,
                topLeft = Offset(c.x - r * 0.22f, c.y + r * 0.02f),
                size = Size(r * 0.44f, r * (0.18f + 0.16f * talk)), style = stroke,
            )
        }
        Face.Surprised -> {
            listOf(-eyeDx, eyeDx).forEach { dx ->
                eye(dx, r * 0.12f, Color.White)
                eye(dx + look * 2f, r * 0.06f, ink)
            }
            val mh = r * (0.12f + 0.14f * talk)
            drawOval(ink, Offset(c.x - r * 0.08f, c.y + r * 0.18f), Size(r * 0.16f, mh))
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
                topLeft = Offset(c.x - r * 0.15f, c.y + r * (0.08f + 0.04f * talk)),
                size = Size(r * 0.3f, r * 0.18f), style = stroke,
            )
        }
        Face.Cool -> {
            listOf(-eyeDx, eyeDx).forEach { dx ->
                drawCircle(ink, r * 0.11f, Offset(c.x + dx + look, eyeY), style = stroke)
            }
            drawLine(ink, Offset(c.x - eyeDx, eyeY), Offset(c.x + eyeDx, eyeY), r * 0.04f)
            val half = r * (0.09f + 0.05f * talk)
            drawLine(
                ink, Offset(c.x - half, c.y + r * 0.22f),
                Offset(c.x + half, c.y + r * 0.22f), r * 0.045f, StrokeCap.Round,
            )
        }
    }
}
