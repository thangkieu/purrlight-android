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
import androidx.compose.ui.graphics.vector.PathParser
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


/** A paw print: a soft main pad and four toe beans. Unfilled paws are the same shape in a lighter colour. */
@Composable
fun Paw(filled: Boolean, color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.width(size).aspectRatio(1f)) { drawPaw(filled, color, this.size.width / 24f) }
}

private val PawPad = PathParser().parsePathString(
    "M12 11.3c2.7 0 5.7 3.1 5.7 5.7 0 2.1-1.5 3.3-3.2 3.3-1.1 0-1.7-.6-2.5-.6s-1.4.6-2.5.6c-1.7 0-3.2-1.2-3.2-3.3 0-2.6 3-5.7 5.7-5.7z",
).toPath()

/** The toes: centre x, centre y, half width, half height and tilt, in a 24 by 24 box. */
private val Toes = listOf(
    floatArrayOf(5.3f, 10.6f, 1.85f, 2.35f, -22f),
    floatArrayOf(8.9f, 6.6f, 2f, 2.6f, -8f),
    floatArrayOf(15.1f, 6.6f, 2f, 2.6f, 8f),
    floatArrayOf(18.7f, 10.6f, 1.85f, 2.35f, 22f),
)

@Suppress("UNUSED_PARAMETER")
fun DrawScope.drawPaw(filled: Boolean, color: Color, s: Float, at: Offset = Offset.Zero) {
    withTransform({
        translate(at.x, at.y)
        scale(s, s, Offset.Zero)
    }) {
        drawPath(PawPad, color)
        for (t in Toes) {
            withTransform({ rotate(t[4], Offset(t[0], t[1])) }) {
                drawOval(color, Offset(t[0] - t[2], t[1] - t[3]), Size(t[2] * 2, t[3] * 2))
            }
        }
    }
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
