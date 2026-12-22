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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thangkieu.purrlight.R

/** How the cat looks: it reacts to each rating. */
enum class Mood { IDLE, HAPPY, SQUINT, STAR, SLEEP }

private val Gold = Color(0xFFF2B705)

/** True when the phone's animations are turned off, so nothing should move. */
@Composable
fun motionOff(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Purrlight's cat: Jay's own Purr suite cat, one of its poses for each mood. */
fun catImage(mood: Mood): Int = when (mood) {
    Mood.IDLE -> R.drawable.cat_idle
    Mood.HAPPY -> R.drawable.cat_happy
    Mood.STAR -> R.drawable.cat_star
    Mood.SQUINT -> R.drawable.cat_squint
    Mood.SLEEP -> R.drawable.cat_sleep
}

@Composable
fun Cat(width: Dp, mood: Mood, modifier: Modifier = Modifier, book: Boolean = true, bob: Boolean = false) {
    val still = motionOff()
    val lift = if (bob && !still) {
        val t = rememberInfiniteTransition(label = "catBob")
        val f by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
        f
    } else 0f
    Image(
        painter = BitmapPainter(ImageBitmap.imageResource(catImage(mood)), filterQuality = FilterQuality.High),
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = modifier
            .width(width)
            .graphicsLayer {
                translationY = lift * 4.dp.toPx()
                rotationZ = lift * 1f
            },
    )
}

private fun path(vararg pts: Float, close: Boolean = true) = Path().apply {
    moveTo(pts[0], pts[1])
    var i = 2
    while (i < pts.size) {
        lineTo(pts[i], pts[i + 1]); i += 2
    }
    if (close) close()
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
