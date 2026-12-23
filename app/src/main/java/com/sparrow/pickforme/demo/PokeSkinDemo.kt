package com.sparrow.pickforme.demo

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

private val Frame = Color(0xFF3A2830)
private val Cream = Color(0xFFE4E7CF)
private val Placeholder = Color(0xFFB98079)

/**
 * The squish. Runs on the GPU for every pixel of the face, every frame.
 *
 *  1. DISPLACE: each pixel looks up its colour from a point nearer the finger, so the
 *     picture appears pushed outward around the finger (and squeezed where it piles up).
 *  2. LIGHT: the dent is a smooth Gaussian bowl. Its slope gives a surface normal, and
 *     comparing that normal with a light direction brightens one wall and darkens the other.
 *  3. OCCLUSION + GRAIN: darken the very bottom of the dent, add a little skin grain.
 */
private const val SQUISH_AGSL = """
uniform shader content;
uniform float2 poke;
uniform float press;
uniform float sigma;

float hash(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }

half4 main(float2 xy) {
    float2 d = xy - poke;
    float r2 = dot(d, d);
    float r = sqrt(r2) + 0.001;
    float g = exp(-r2 / (2.0 * sigma * sigma));

    float k = press * sigma * 0.9 * g * smoothstep(0.0, sigma * 0.25, r);
    half4 c = content.eval(xy - d / r * k);

    float A = press * sigma * 0.35;
    float2 slope = A * g * d / (sigma * sigma);
    float3 n = normalize(float3(-slope * 3.0, 1.0));
    float3 L = normalize(float3(-0.45, -0.6, 0.66));
    float diff = dot(n, L) - L.z;
    c.rgb *= half(1.0 + 1.4 * diff);

    c.rgb *= half(1.0 - 0.38 * press * exp(-r2 / (2.0 * sigma * sigma * 0.12)));
    c.rgb += half3(0.05, 0.0, 0.0) * half(press * g) * c.a;
    c.rgb += half((hash(floor(xy * 0.8)) - 0.5) * 0.025) * c.a;
    return c;
}
"""

// ───────────────────────── characters ─────────────────────────
private enum class Kind { Band, Plain, Beard, Maroon, Curly }

private class Ch(
    val kind: Kind, val bg: Color, val skin: Color, val skinDark: Color,
    val skinLight: Color, val hair: Color, val brow: Color, val iris: Color,
)

private val characters = listOf(
    Ch(Kind.Band, Color(0xFFC9764A), Color(0xFFEBA173), Color(0xFFB86A45), Color(0xFFF6BE92), Color(0xFFE8A54B), Color(0xFF6B4A22), Color(0xFF5B7A8C)),
    Ch(Kind.Plain, Color(0xFF8C3E2C), Color(0xFFF0AA76), Color(0xFFBF744D), Color(0xFFFAC79C), Color(0xFF3A2020), Color(0xFF4A2A1C), Color(0xFF6B4026)),
    Ch(Kind.Beard, Color(0xFF3B1F1F), Color(0xFF7A4636), Color(0xFF4E2A1C), Color(0xFF93604A), Color(0xFF1E1411), Color(0xFF1E1411), Color(0xFF3A2216)),
    Ch(Kind.Maroon, Color(0xFF4A0F2B), Color(0xFFE79A7B), Color(0xFFB8654F), Color(0xFFF3B79A), Color(0xFF5A1030), Color(0xFF6A2238), Color(0xFF4F5A3A)),
    Ch(Kind.Curly, Color(0xFF3A2218), Color(0xFFB9704E), Color(0xFF824329), Color(0xFFCF8A66), Color(0xFF4A2A1C), Color(0xFF2E1810), Color(0xFF2A1810)),
)

private fun hash(i: Int): Float = abs((sin(i * 12.9898f) * 43758.5453f) % 1f)

private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, n: Int = 28) =
    List(n) { val a = it.toFloat() / n * 2f * PI.toFloat(); Offset(cx + rx * cos(a), cy + ry * sin(a)) }

private fun quad(a: Offset, b: Offset, c: Offset, n: Int = 16) = List(n + 1) {
    val t = it.toFloat() / n; val m = 1 - t
    Offset(m * m * a.x + 2 * m * t * b.x + t * t * c.x, m * m * a.y + 2 * m * t * b.y + t * t * c.y)
}

/** Face-space helper: unit coordinates (-1..1) -> pixels. */
private class FaceSpace(val c: Offset, val h: Float) {
    fun p(x: Float, y: Float) = c + Offset(x, y) * h
    fun path(pts: List<Offset>, close: Boolean = false) = Path().apply {
        pts.forEachIndexed { i, o -> val q = p(o.x, o.y); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }
        if (close) close()
    }
}

// ───────────────────────── the face ─────────────────────────
private fun DrawScope.drawFace(ch: Ch, f: FaceSpace, clock: Float, look: Offset, press: Float) {
    val k = f.h
    val squint = 1f - 0.35f * abs(press).coerceAtMost(1.2f)
    val blink = if (clock % 3.1f < 0.13f) 0.12f else 1f
    val outline = List(96) {
        val a = it / 96f * 2f * PI.toFloat()
        val ca = cos(a); val sa = sin(a)
        Offset(sign(ca) * abs(ca).pow(0.44f), sign(sa) * abs(sa).pow(0.44f))
    }
    val facePath = f.path(outline, close = true)

    when (ch.kind) {
        Kind.Maroon -> drawPath(f.path(listOf(Offset(-1.08f, 0.35f), Offset(-1.12f, -0.6f), Offset(-0.7f, -1.15f),
            Offset(0.7f, -1.15f), Offset(1.12f, -0.6f), Offset(1.08f, 0.35f)), true), ch.hair)
        Kind.Curly -> {
            val pts = List(60) {
                val a = PI.toFloat() + it / 59f * PI.toFloat()
                Offset(1.1f * cos(a), 0.05f + 1.15f * sin(a) + 0.03f * sin(it * 1.3f))
            } + listOf(Offset(1.1f, 0.6f), Offset(-1.1f, 0.6f))
            drawPath(f.path(pts, true), ch.hair)
            for (i in 0..7) drawPath(
                f.path(List(30) { Offset(-1.05f + it / 29f * 2.1f, -1.1f + i * 0.14f + 0.04f * sin(it * 0.9f + i)) }),
                Color(0xFF6B4630), style = Stroke(k * 0.012f, cap = StrokeCap.Round))
        }
        else -> {}
    }

    // skin: lit from the top, darker toward the edges so it reads as a rounded volume
    drawPath(facePath, Brush.radialGradient(
        0f to ch.skinLight, 0.55f to ch.skin, 1f to ch.skinDark,
        center = f.p(-0.15f, -0.3f), radius = k * 1.5f))
    clipPath(facePath) {
        listOf(Offset(-0.62f, 0.2f) to 0.4f, Offset(0.58f, 0.52f) to 0.48f, Offset(-0.3f, -0.6f) to 0.35f).forEach { (o, r) ->
            val c = f.p(o.x, o.y)
            drawCircle(Brush.radialGradient(listOf(ch.skinDark.copy(alpha = 0.30f), Color.Transparent), c, r * k), r * k, c)
        }
        listOf(-0.5f, 0.5f).forEach { x ->
            val c = f.p(x, 0.22f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFE0604F).copy(alpha = 0.22f), Color.Transparent), c, 0.3f * k), 0.3f * k, c)
        }
        if (ch.kind == Kind.Band || ch.kind == Kind.Plain) for (i in 0..2) drawPath(
            f.path(quad(Offset(-0.45f, -0.62f + i * 0.07f), Offset(0f, -0.66f + i * 0.07f), Offset(0.45f, -0.62f + i * 0.07f))),
            ch.skinDark.copy(alpha = 0.18f), style = Stroke(k * 0.008f, cap = StrokeCap.Round))

        when (ch.kind) {
            Kind.Band -> {
                drawPath(f.path(listOf(Offset(-1.2f, -1.2f), Offset(1.2f, -1.2f), Offset(1.2f, -0.62f)) +
                    List(14) { Offset(1.0f - it * (2.0f / 13f), if (it % 2 == 0) -0.62f else -0.82f) } +
                    listOf(Offset(-1.2f, -0.62f)), true), ch.hair)
                listOf(-0.62f to Color(0xFFF3E7D8), -0.54f to Color(0xFF9E1757), -0.44f to Color(0xFFF3E7D8)).forEachIndexed { i, (y, col) ->
                    val h = if (i == 1) 0.10f else 0.08f
                    drawPath(f.path(listOf(Offset(-1.2f, y), Offset(1.2f, y), Offset(1.2f, y + h), Offset(-1.2f, y + h)), true), col)
                }
                for (x in -14..14) drawLine(Color.White.copy(alpha = 0.3f), f.p(x * 0.07f, -0.60f), f.p(x * 0.07f + 0.015f, -0.37f), k * 0.006f)
            }
            Kind.Beard -> {
                drawPath(f.path(listOf(Offset(-1.2f, -1.2f), Offset(1.2f, -1.2f)) +
                    List(40) { Offset(1.1f - it * (2.2f / 39f), -0.74f + 0.05f * sin(it * 1.1f)) }, true), ch.hair)
                drawPath(f.path(List(40) { Offset(-1.1f + it * (2.2f / 39f), 0.30f + 0.04f * sin(it * 0.9f)) } +
                    listOf(Offset(1.2f, 1.2f), Offset(-1.2f, 1.2f)), true), ch.hair)
                for (i in 0 until 160) {
                    val x = -1f + hash(i) * 2f; val y = 0.34f + hash(i + 500) * 0.7f
                    drawCircle(Color.White.copy(alpha = 0.07f), k * 0.006f, f.p(x, y))
                }
            }
            Kind.Maroon -> drawPath(f.path(listOf(Offset(-1.2f, -1.2f), Offset(1.2f, -1.2f), Offset(1.2f, -0.3f), Offset(0.75f, -0.72f),
                Offset(0.4f, -0.36f), Offset(0.0f, -0.74f), Offset(-0.38f, -0.42f), Offset(-0.75f, -0.78f), Offset(-1.2f, -0.3f)), true), ch.hair)
            else -> {}
        }
    }

    // eyes
    val eyeY = if (ch.kind == Kind.Band) -0.2f else -0.14f
    listOf(-0.36f, 0.36f).forEachIndexed { side, ex ->
        val ry = (0.078f * blink * squint).coerceAtLeast(0.008f)
        val socket = f.p(ex, eyeY - 0.03f)
        drawCircle(Brush.radialGradient(listOf(ch.skinDark.copy(alpha = 0.40f), Color.Transparent), socket, 0.27f * k), 0.27f * k, socket)
        val eye = f.path(ellipse(ex, eyeY, 0.15f, ry), true)
        drawPath(eye, Brush.verticalGradient(listOf(Color(0xFFD9CFC2), Color(0xFFFBF4E8)), f.p(0f, eyeY - ry).y, f.p(0f, eyeY + ry).y))
        clipPath(eye) {
            val ic = f.p(ex + look.x * 0.06f, eyeY + look.y * 0.03f)
            val ir = 0.075f * k * blink.coerceAtLeast(0.5f)
            drawCircle(Brush.radialGradient(listOf(ch.iris.copy(alpha = 0.75f), ch.iris, Color(0xFF120A08)), ic, ir), ir, ic)
            drawCircle(Color(0xFF080506), ir * 0.45f, ic)
            drawCircle(Color.White.copy(alpha = 0.85f), ir * 0.2f, ic + Offset(-ir * 0.35f, -ir * 0.35f))
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.40f), Color.Transparent),
                f.p(0f, eyeY - ry).y, f.p(0f, eyeY - ry * 0.1f).y), f.p(ex - 0.2f, eyeY - ry), Size(0.4f * k, ry * k * 1.1f))
        }
        val lidCol = if (ch.kind == Kind.Maroon) Color(0xFFB04A78) else Color(0xFF2A1612)
        drawPath(f.path(quad(Offset(ex - 0.16f, eyeY + 0.005f), Offset(ex, eyeY - ry * 2.1f - 0.01f), Offset(ex + 0.16f, eyeY + 0.005f))),
            lidCol, style = Stroke(k * 0.02f, cap = StrokeCap.Round))
        drawPath(f.path(quad(Offset(ex - 0.15f, eyeY - 0.045f), Offset(ex, eyeY - ry * 2.6f - 0.06f), Offset(ex + 0.15f, eyeY - 0.045f))),
            ch.skinDark.copy(alpha = 0.55f), style = Stroke(k * 0.01f, cap = StrokeCap.Round))
        drawPath(f.path(quad(Offset(ex - 0.13f, eyeY + 0.01f), Offset(ex, eyeY + ry * 1.6f + 0.02f), Offset(ex + 0.13f, eyeY + 0.01f))),
            ch.skinDark.copy(alpha = 0.45f), style = Stroke(k * 0.008f, cap = StrokeCap.Round))

        // brow = many fine hairs, not one fat line
        val by = eyeY - 0.17f + 0.06f * press.coerceIn(-0.3f, 1f)
        val thick = ch.kind == Kind.Beard || ch.kind == Kind.Band
        val tilt = (if (ch.kind == Kind.Band) 0.07f else 0.02f) * (if (side == 0) 1f else -1f)
        val a0 = Offset(ex - 0.18f, by + tilt); val b0 = Offset(ex, by - 0.05f); val c0 = Offset(ex + 0.18f, by - tilt)
        val n = if (thick) 34 else 22
        for (i in 0 until n) {
            val t = i / (n - 1f); val m = 1 - t
            val bx = m * m * a0.x + 2 * m * t * b0.x + t * t * c0.x
            val byy = m * m * a0.y + 2 * m * t * b0.y + t * t * c0.y + (hash(i + side * 99) - 0.5f) * (if (thick) 0.05f else 0.025f)
            val dx = 0.045f * (if (side == 0) 1f else -1f) * (if (t < 0.5f) 1f else 0.8f)
            drawLine(ch.brow.copy(alpha = 0.8f), f.p(bx, byy + 0.008f), f.p(bx + dx, byy - 0.012f - hash(i) * 0.01f),
                k * (if (thick) 0.012f else 0.007f), StrokeCap.Round)
        }
    }

    // nose: shading instead of outlines
    val nc = f.p(0.1f, 0.12f)
    drawCircle(Brush.radialGradient(listOf(ch.skinDark.copy(alpha = 0.30f), Color.Transparent), nc, 0.22f * k), 0.22f * k, nc)
    val tip = f.p(-0.01f, 0.18f)
    drawCircle(Brush.radialGradient(listOf(ch.skinLight.copy(alpha = 0.55f), Color.Transparent), tip, 0.1f * k), 0.1f * k, tip)
    listOf(-0.065f, 0.085f).forEach { x ->
        val o = f.p(x, 0.235f)
        drawOval(Brush.radialGradient(listOf(Color(0xFF2A1210).copy(alpha = 0.75f), Color.Transparent), o, 0.045f * k),
            o - Offset(0.045f * k, 0.028f * k), Size(0.09f * k, 0.056f * k))
    }

    // mouth
    val my = 0.47f
    val talk = 0.5f + 0.5f * sin(clock * 2.4f)
    val p01 = press.coerceIn(0f, 1f)
    when (ch.kind) {
        Kind.Beard -> {
            drawPath(f.path(quad(Offset(-0.25f, my - 0.02f), Offset(0f, my + 0.2f + 0.03f * talk), Offset(0.25f, my - 0.02f)), true), Color(0xFFF1E6D6))
            drawPath(f.path(quad(Offset(-0.25f, my - 0.02f), Offset(0f, my + 0.1f), Offset(0.25f, my - 0.02f))),
                Color(0xFF3A1E1A), style = Stroke(k * 0.02f, cap = StrokeCap.Round))
            drawPath(f.path(ellipse(-0.13f, 0.34f, 0.16f, 0.045f, 14), true), ch.hair)
            drawPath(f.path(ellipse(0.13f, 0.34f, 0.16f, 0.045f, 14), true), ch.hair)
        }
        Kind.Maroon, Kind.Curly -> {
            val lip = if (ch.kind == Kind.Maroon) Color(0xFFA24560) else Color(0xFF8A3E3A)
            val open = 0.035f + 0.04f * p01
            val lc = f.p(0.02f, my)
            drawPath(f.path(ellipse(0.02f, my, 0.12f - 0.03f * p01, open, 24), true),
                Brush.verticalGradient(listOf(lip.copy(alpha = 0.95f), lip), lc.y - open * k, lc.y + open * k))
            drawLine(Color.White.copy(alpha = 0.25f), f.p(-0.04f, my + open * 0.45f), f.p(0.08f, my + open * 0.45f), k * 0.008f, StrokeCap.Round)
        }
        else -> drawPath(f.path(quad(Offset(-0.11f, my), Offset(0f, my + 0.03f + 0.02f * talk), Offset(0.11f, my))),
            Color(0xFF3A1A16), style = Stroke(k * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The post header from the reference (not part of the squishy face, so the shader leaves it alone). */
private fun DrawScope.drawHeader() {
    val bar = size.height * 0.07f
    val top = size.height * 0.018f
    drawRoundRect(Cream, Offset(size.width * 0.03f, top), Size(size.width * 0.94f, bar), CornerRadius(6.dp.toPx()))
    val ay = top + bar / 2f
    drawCircle(Brush.sweepGradient(listOf(Color(0xFFE0587A), Color(0xFF3A6FE0), Color(0xFFF2B33A), Color(0xFFE0587A)),
        Offset(size.width * 0.09f, ay)), bar * 0.34f, Offset(size.width * 0.09f, ay))
    drawRoundRect(Placeholder, Offset(size.width * 0.16f, ay - bar * 0.22f), Size(size.width * 0.12f, bar * 0.14f), CornerRadius(3f))
    drawRoundRect(Placeholder, Offset(size.width * 0.29f, ay - bar * 0.22f), Size(size.width * 0.08f, bar * 0.14f), CornerRadius(3f))
    drawRoundRect(Placeholder.copy(alpha = 0.5f), Offset(size.width * 0.16f, ay + bar * 0.08f), Size(size.width * 0.18f, bar * 0.09f), CornerRadius(3f))
    repeat(3) { drawCircle(Color(0xFF8A4B45), 2.2.dp.toPx(), Offset(size.width * 0.93f, ay + (it - 1) * 6.dp.toPx())) }
}

// ───────────────────────── screen ─────────────────────────
@Composable
fun PokeFeedScreen() {
    var index by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(1) }
    var poke by remember { mutableStateOf(Offset.Zero) }
    var touched by remember { mutableStateOf(false) }
    val press = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val clock by rememberInfiniteTransition(label = "idle").animateFloat(
        0f, 100000f, infiniteRepeatable(tween(100_000_000, easing = LinearEasing), RepeatMode.Restart), label = "clock")

    Box(
        Modifier.fillMaxSize().background(Frame).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    touched = true
                    poke = down.position
                    scope.launch { press.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f)) }
                    val tracker = VelocityTracker()
                    while (true) {
                        val change = awaitPointerEvent().changes.first()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        poke = change.position
                        if (!change.pressed) break
                        change.consume()
                    }
                    // low damping = jelly wobble when the finger lifts
                    scope.launch { press.animateTo(0f, spring(dampingRatio = 0.22f, stiffness = 170f)) }
                    val vy = tracker.calculateVelocity().y
                    if (abs(vy) > 2200f) {
                        direction = if (vy < 0) 1 else -1
                        index = (index + direction + characters.size) % characters.size
                    }
                }
            },
    ) {
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                val d = direction
                (slideInVertically(tween(450)) { it * d } togetherWith slideOutVertically(tween(450)) { -it * d })
            },
            label = "card",
        ) { i ->
            val ch = characters[i]
            val shader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(SQUISH_AGSL) else null }
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        if (shader != null) {
                            shader.setFloatUniform("poke", poke.x, poke.y)
                            shader.setFloatUniform("press", press.value)
                            shader.setFloatUniform("sigma", size.width * 0.17f)
                            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
                        }
                    },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(ch.bg)
                        val f = FaceSpace(Offset(size.width / 2f, size.height * 0.52f), size.width * 0.5f)
                        val dir = if (touched) (poke - f.c).let { it / it.getDistance().coerceAtLeast(1f) } else
                            Offset(sin(clock * 0.7f) * 0.6f, cos(clock * 0.5f) * 0.3f)
                        drawFace(ch, f, clock, dir, press.value)
                    }
                }
                Canvas(Modifier.fillMaxSize()) { drawHeader() }
            }
        }
        if (!touched) Text(
            "touch the face  ·  swipe up for next",
            color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
        )
    }
}
