package com.thangkieu.purrlight.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How the cat looks: it reacts to each rating. */
enum class Mood { IDLE, HAPPY, SQUINT, STAR, SLEEP }

private val Ink = Color(0xFF3A2E2A)
private val Cream = Color(0xFFFFF7EC)
private val Pink = Color(0xFFF6A9B8)
private val Nose = Color(0xFFF08AA0)
private val Blush = Color(0xCCF9C9D2)
private val Mark = Color(0xFFFCE7A8)
private val Gold = Color(0xFFF2B705)

/** True when the phone's animations are turned off, so nothing should move. */
@Composable
fun motionOff(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Purrlight's cat peeking over a page with a highlighted line, drawn in the app's own 120 by 104 box.
 * Without the book it's only the head (120 by 84).
 */
@Composable
fun Cat(width: Dp, mood: Mood, modifier: Modifier = Modifier, book: Boolean = true, bob: Boolean = false) {
    val still = motionOff()
    val lift = if (bob && !still) {
        val t = rememberInfiniteTransition(label = "catBob")
        val f by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
        f
    } else 0f
    Canvas(
        modifier
            .width(width)
            .aspectRatio(120f / if (book) 104f else 84f)
            .graphicsLayer {
                translationY = lift * 4.dp.toPx()
                rotationZ = lift * 1f
            },
    ) {
        val s = size.width / 120f
        withTransform({ scale(s, s, Offset.Zero) }) { drawCat(mood, book) }
    }
}

private fun path(vararg pts: Float, close: Boolean = true) = Path().apply {
    moveTo(pts[0], pts[1])
    var i = 2
    while (i < pts.size) {
        lineTo(pts[i], pts[i + 1]); i += 2
    }
    if (close) close()
}

private fun DrawScope.oval(cx: Float, cy: Float, rx: Float, ry: Float, fill: Color, stroke: Float = 0f) {
    drawOval(fill, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
    if (stroke > 0f) drawOval(Ink, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = Stroke(stroke))
}

private val line3 = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val line2 = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawCat(mood: Mood, book: Boolean) {
    // Ears.
    val left = path(27f, 44f, 32f, 10f, 53f, 28f)
    val right = path(93f, 44f, 88f, 10f, 67f, 28f)
    drawPath(left, Cream); drawPath(left, Ink, style = line3)
    drawPath(right, Cream); drawPath(right, Ink, style = line3)
    drawPath(path(34f, 34f, 36f, 19f, 46f, 28f), Pink)
    drawPath(path(86f, 34f, 84f, 19f, 74f, 28f), Pink)
    // Face.
    oval(60f, 52f, 35f, 27f, Cream, 3f)
    // Eyes.
    when (mood) {
        Mood.SLEEP -> {
            drawPath(Path().apply { moveTo(44f, 49f); quadraticTo(48f, 53f, 52f, 49f) }, Ink, style = line3)
            drawPath(Path().apply { moveTo(68f, 49f); quadraticTo(72f, 53f, 76f, 49f) }, Ink, style = line3)
        }
        Mood.HAPPY -> {
            drawPath(Path().apply { moveTo(44f, 51f); quadraticTo(48f, 45f, 52f, 51f) }, Ink, style = line3)
            drawPath(Path().apply { moveTo(68f, 51f); quadraticTo(72f, 45f, 76f, 51f) }, Ink, style = line3)
        }
        Mood.SQUINT -> {
            drawPath(path(44f, 45f, 51f, 48.5f, 44f, 52f, close = false), Ink, style = line3)
            drawPath(path(76f, 45f, 69f, 48.5f, 76f, 52f, close = false), Ink, style = line3)
        }
        Mood.STAR -> for (cx in listOf(48f, 72f)) {
            val star = path(cx, 42f, cx + 1.8f, 46.2f, cx + 6f, 48f, cx + 1.8f, 49.8f, cx, 54f, cx - 1.8f, 49.8f, cx - 6f, 48f, cx - 1.8f, 46.2f)
            drawPath(star, Gold)
            drawPath(star, Ink, style = Stroke(1.4f, join = StrokeJoin.Round))
        }
        Mood.IDLE -> {
            drawCircle(Ink, 3.6f, Offset(48f, 48f)); drawCircle(Ink, 3.6f, Offset(72f, 48f))
            drawCircle(Color.White, 1.1f, Offset(49.3f, 46.6f)); drawCircle(Color.White, 1.1f, Offset(73.3f, 46.6f))
        }
    }
    // Nose and mouth.
    drawPath(path(57.5f, 55f, 62.5f, 55f, 60f, 58f), Nose)
    if (mood == Mood.HAPPY || mood == Mood.STAR) {
        val m = Path().apply { moveTo(55.5f, 59.5f); quadraticTo(60f, 66f, 64.5f, 59.5f); close() }
        drawPath(m, Nose); drawPath(m, Ink, style = line2)
    } else {
        drawPath(Path().apply { moveTo(55f, 60f); quadraticTo(57.5f, 63f, 60f, 60f); quadraticTo(62.5f, 63f, 65f, 60f) }, Ink, style = line2)
    }
    // Whiskers and cheeks.
    for ((a, b) in listOf(Offset(36f, 55f) to Offset(24f, 55f), Offset(37f, 60f) to Offset(26f, 63f), Offset(84f, 55f) to Offset(96f, 55f), Offset(83f, 60f) to Offset(94f, 63f))) {
        drawLine(Ink, a, b, 2f, StrokeCap.Round)
    }
    oval(40f, 61f, 5f, 3f, Blush)
    oval(80f, 61f, 5f, 3f, Blush)
    if (book) {
        drawRoundRect(Color.White, Offset(16f, 70f), Size(88f, 31f), CornerRadius(8f))
        drawRoundRect(Ink, Offset(16f, 70f), Size(88f, 31f), CornerRadius(8f), style = Stroke(3f))
        drawRoundRect(Mark, Offset(26f, 80f), Size(54f, 7f), CornerRadius(3.5f))
        drawLine(Color(0xFFB9B0A6), Offset(26f, 83.5f), Offset(80f, 83.5f), 2.4f, StrokeCap.Round)
        drawLine(Color(0xFFB9B0A6), Offset(26f, 93.5f), Offset(92f, 93.5f), 2.4f, StrokeCap.Round)
        oval(42f, 72f, 9f, 6f, Cream, 3f)
        oval(78f, 72f, 9f, 6f, Cream, 3f)
    }
}

/** A paw print, filled or as an outline. */
@Composable
fun Paw(filled: Boolean, color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.width(size).aspectRatio(1f)) { drawPaw(filled, color, this.size.width / 24f) }
}

fun DrawScope.drawPaw(filled: Boolean, color: Color, s: Float, at: Offset = Offset.Zero) {
    val style = if (filled) null else Stroke(1.6f * s)
    fun o(cx: Float, cy: Float, rx: Float, ry: Float) {
        val tl = Offset(at.x + (cx - rx) * s, at.y + (cy - ry) * s)
        val sz = Size(rx * 2 * s, ry * 2 * s)
        if (style == null) drawOval(color, tl, sz) else drawOval(color, tl, sz, style = style)
    }
    o(12f, 15.5f, 4.6f, 3.8f)
    o(6f, 10f, 1.9f, 2.4f)
    o(9.6f, 6.4f, 1.9f, 2.5f)
    o(14.4f, 6.4f, 1.9f, 2.5f)
    o(18f, 10f, 1.9f, 2.4f)
}

/** Paws and stars falling once over the done screen. Nothing falls when animations are off. */
@Composable
fun FallingPaws(colors: List<Color>, modifier: Modifier = Modifier) {
    if (motionOff()) return
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(4200, easing = LinearEasing)) }
    val f = anim.value
    if (f >= 1f) return
    Canvas(modifier) {
        val n = 18
        for (i in 0 until n) {
            val start = (i % 6) * 0.08f + (i % 5) * 0.03f
            val p = ((f - start) / (1f - start)).coerceIn(0f, 1f)
            val x = size.width * (((i * 37) % 100) / 100f)
            val y = -30f + p * (size.height + 60f)
            val c = colors[i % colors.size]
            withTransform({ rotate(p * 360f, Offset(x + 12f, y + 12f)) }) {
                if (i % 3 == 0) {
                    val st = path(x + 12f, y, x + 15f, y + 9f, x + 24f, y + 12f, x + 15f, y + 15f, x + 12f, y + 24f, x + 9f, y + 15f, x, y + 12f, x + 9f, y + 9f)
                    drawPath(st, Gold)
                } else {
                    drawPaw(true, c, 1f, Offset(x, y))
                }
            }
        }
    }
}
