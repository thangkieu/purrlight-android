package com.thangkieu.purrlight.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * Small, quick motions that match the prototype. Every one is skipped when the phone's
 * animations are turned off (Settings > Accessibility > Remove animations), via motionOff().
 */

/** The prototype's ease for things that rise into place. */
val RiseEase = CubicBezierEasing(.2f, .85f, .25f, 1f)

/** Shrinks a little while pressed and springs back, like the prototype's buttons. */
@Composable
fun Modifier.pressBounce(src: InteractionSource, to: Float = .95f): Modifier {
    if (motionOff()) return this
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) to else 1f, spring(dampingRatio = .45f, stiffness = 700f), label = "press")
    return graphicsLayer { scaleX = s; scaleY = s }
}

/** Fades in and rises 14dp, one after another by index. Plays once, only when [play] is true. */
@Composable
fun Modifier.rise(index: Int, play: Boolean = true): Modifier {
    if (motionOff() || !play) return this
    val a = remember { Animatable(0f) }
    LaunchedEffect(a) {
        delay(60L + minOf(index, 8) * 35L)
        a.animateTo(1f, tween(340, easing = RiseEase))
    }
    return graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 14.dp.toPx() }
}

/** Grows from [from] and springs to full size each time [key] changes, but not on first show. */
@Composable
fun Modifier.pop(key: Any?, from: Float = .8f): Modifier {
    if (motionOff()) return this
    val a = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(key) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        a.snapTo(from)
        a.animateTo(1f, spring(dampingRatio = .4f, stiffness = 520f))
    }
    return graphicsLayer { scaleX = a.value; scaleY = a.value }
}

/** A quick heartbeat each time [key] changes (not on first show). */
@Composable
fun Modifier.beat(key: Any?): Modifier {
    if (motionOff()) return this
    val a = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(key) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        a.animateTo(1.32f, tween(120, easing = FastOutSlowInEasing))
        a.animateTo(.92f, tween(110))
        a.animateTo(1f, spring(dampingRatio = .4f, stiffness = 600f))
    }
    return graphicsLayer { scaleX = a.value; scaleY = a.value }
}

/** A little hop up and back each time [key] changes (not on first show). */
@Composable
fun Modifier.hop(key: Any?, height: Float = 10f): Modifier {
    if (motionOff()) return this
    val a = remember { Animatable(0f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(key) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        a.snapTo(0f)
        a.animateTo(1f, tween(420, easing = LinearEasing))
        a.snapTo(0f)
    }
    return graphicsLayer {
        val t = a.value
        translationY = -kotlin.math.sin(t * Math.PI).toFloat() * height.dp.toPx()
        val squash = if (t > .85f) 1f - (1f - t) * .3f else 1f
        scaleY = squash.coerceAtLeast(.96f)
    }
}

/** Jumps in from below with a bounce when first shown, like the done screen's cat. */
@Composable
fun Modifier.jumpIn(delayMs: Long = 0, distance: Float = 26f): Modifier {
    if (motionOff()) return this
    val a = remember { Animatable(0f) }
    LaunchedEffect(a) {
        delay(delayMs)
        a.animateTo(1f, spring(dampingRatio = .45f, stiffness = 260f))
    }
    return graphicsLayer {
        alpha = a.value.coerceIn(0f, 1f)
        translationY = (1f - a.value) * distance.dp.toPx()
        val s = .85f + .15f * a.value
        scaleX = s; scaleY = s
    }
}

/** A soft ring that keeps spreading out and fading, to mark the highlight you're on. */
@Composable
fun Modifier.pulseRing(color: Color): Modifier {
    if (motionOff()) return this
    val t = rememberInfiniteTransition(label = "pulse")
    val f by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "ring")
    return drawBehind {
        val r = size.minDimension / 2f
        drawCircle(color.copy(alpha = (1f - f) * .55f), radius = r * (1f + f * .5f), style = Stroke(width = 2.dp.toPx()))
    }
}
