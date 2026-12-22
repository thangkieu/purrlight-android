package com.thangkieu.purrlight.ui

import androidx.compose.animation.AnimatedContent
import com.thangkieu.purrlight.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thangkieu.purrlight.core.Grade
import com.thangkieu.purrlight.core.Schedule
import com.thangkieu.purrlight.core.Streak
import com.thangkieu.purrlight.data.HighlightEntity
import com.thangkieu.purrlight.data.isRated
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayStyle
import java.util.Locale

private fun saying(grade: Grade, days: Int): String = when (grade) {
    Grade.AGAIN -> "No worries, again tomorrow."
    Grade.GOOD -> "Purrfect. See you ${Schedule.whenLabel(days)}."
    Grade.EASY -> "Too easy! Back ${Schedule.whenLabel(days)}."
}

private fun moodFor(grade: Grade) = when (grade) {
    Grade.AGAIN -> Mood.SQUINT
    Grade.GOOD -> Mood.HAPPY
    Grade.EASY -> Mood.STAR
}

@Composable
fun ReviewScreen(vm: MainViewModel) {
    val p = LocalPalette.current
    val settings by vm.settings.collectAsState()
    val set by vm.set.collectAsState()
    val all by vm.highlights.collectAsState()
    val books by vm.books.collectAsState()
    val focus by vm.focus.collectAsState()
    val s = settings ?: return
    val setDay = s.setDay
    val left = set.filter { !isRated(it, setDay) }
    val cur = focus?.let { f -> left.firstOrNull { it.id == f } } ?: left.firstOrNull()
    val streak = if (setDay >= 0) Streak.count(s.doneDays, setDay) else 0

    var mood by remember { mutableStateOf(Mood.IDLE) }
    var say by remember { mutableStateOf<String?>(null) }
    var stamp by remember { mutableStateOf<Grade?>(null) }
    var lastGrade by remember { mutableStateOf(Grade.GOOD) }
    var busy by remember { mutableStateOf(false) }
    var party by remember { mutableStateOf(false) }
    var hops by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val still = motionOff()
    val wiggle = remember { Animatable(0f) }
    fun pet() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (cur != null) say = "Purrrr…"
        if (!still) scope.launch {
            wiggle.snapTo(0f)
            wiggle.animateTo(1f, tween(500))
            wiggle.snapTo(0f)
        }
    }

    fun rate(h: HighlightEntity, g: Grade) {
        if (busy) return
        busy = true
        lastGrade = g
        stamp = g
        haptics.performHapticFeedback(if (g == Grade.AGAIN) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress)
        scope.launch {
            if (!still) delay(260)
            val days = vm.rate(h.id, g)
            mood = moodFor(g)
            say = saying(g, days)
            hops++
            stamp = null
            if (left.size == 1) party = true
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Header: the day, the streak, the cat and the paw prints.
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Today", style = h2, modifier = Modifier.weight(1f))
                val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
                Small(if (streak > 0) "$date · $streak-day streak" else date)
            }
            if (cur != null) {
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Pet the cat", role = Role.Button) { pet() },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Cat(
                        56.dp, if (wiggle.value > 0f) Mood.HAPPY else mood,
                        modifier = Modifier.hop(hops).graphicsLayer { rotationZ = kotlin.math.sin(wiggle.value * 4 * Math.PI).toFloat() * 8f },
                    )
                    Text(
                        say ?: if (left.size == 1) "Mrrp. One for today." else "Mrrp. ${left.size} for today.",
                        modifier = Modifier
                            .pop(say, .82f)
                            .widthIn(max = 190.dp)
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp))
                            .background(p.card)
                            .border(1.dp, p.line, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = p.ink,
                    )
                }
            }
            if (set.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${set.size - left.size} of ${set.size} rated" },
                ) {
                    for (h in set) {
                        val done = isRated(h, setDay)
                        val now = cur?.id == h.id
                        if (now) {
                            // The one you're on: full colour on a soft round badge, a size up from the rest.
                            Box(Modifier.pulseRing(p.accent).size(32.dp).clip(CircleShape).background(p.accentSoft).border(1.5.dp, p.accent, CircleShape), contentAlignment = Alignment.Center) {
                                Paw(true, p.accent, size = 22.dp)
                            }
                        } else {
                            Paw(true, if (done) p.accent else p.line2, Modifier.pop(done, .5f))
                        }
                    }
                    Spacer(Modifier.size(6.dp))
                    Small("${set.size - left.size} of ${set.size}", Modifier.pop(left.size, .85f))
                }
            }
        }

        when {
            set.isEmpty() -> EmptyToday(all.isEmpty(), onAdd = { vm.go(Screen.Add()) })
            cur == null -> Done(set.size, streak, Streak.week(s.doneDays, setDay), setDay, s.hour, s.reminder, party,
                onAgain = { party = false; mood = Mood.IDLE; say = null; vm.again() })
            else -> Column(Modifier.weight(1f).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    val minH = maxHeight
                    AnimatedContent(
                        targetState = cur,
                        contentKey = { it.id },
                        transitionSpec = {
                            val dir = if (lastGrade == Grade.AGAIN) -1 else 1
                            (fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 40 }) togetherWith
                                (fadeOut(tween(260)) + slideOutHorizontally(tween(280)) { dir * it * 6 / 5 })
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "card",
                    ) { h ->
                        // The card fills the space; a long highlight makes it taller and the page scrolls.
                        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            HighlightCard(h, books.firstOrNull { it.id == h.bookId }?.let { it.title to it.author }, Modifier.heightIn(min = minH), onFav = { vm.setFav(h.id, !h.fav) })
                            val st = stamp
                            if (st != null && h.id == cur.id) {
                                val shown = remember(st) { MutableTransitionState(false).apply { targetState = true } }
                                androidx.compose.animation.AnimatedVisibility(
                                    visibleState = shown,
                                    enter = scaleIn(tween(180), initialScale = 1.8f) + fadeIn(tween(180)),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 18.dp),
                                ) {
                                    Text(
                                        when (st) { Grade.AGAIN -> "Again"; Grade.GOOD -> "Good!"; Grade.EASY -> "Easy!" },
                                        modifier = Modifier.graphicsLayer { rotationZ = -12f }
                                            .background(p.card, RoundedCornerShape(12.dp))
                                            .border(3.dp, p.accent, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        color = p.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = Display,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradeButton(Grade.AGAIN, Schedule.preview(cur.review, Grade.AGAIN), Modifier.weight(1f)) { rate(cur, Grade.AGAIN) }
                    GradeButton(Grade.GOOD, Schedule.preview(cur.review, Grade.GOOD), Modifier.weight(1f)) { rate(cur, Grade.GOOD) }
                    GradeButton(Grade.EASY, Schedule.preview(cur.review, Grade.EASY), Modifier.weight(1f)) { rate(cur, Grade.EASY) }
                }
                Tiny("Saved on this phone. Works offline.", Modifier.fillMaxWidth(), align = TextAlign.Center)
            }
        }
    }
}

/** The quote with a highlighter stroke under the lower part of each line, like a real marker. */
@Composable
fun HighlightedQuote(text: String, fontSize: Int = 22, color: androidx.compose.ui.graphics.Color = LocalPalette.current.ink) {
    val p = LocalPalette.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        style = quoteStyle.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.45f).sp),
        color = color,
        onTextLayout = { layout = it },
        modifier = Modifier.padding(horizontal = 2.dp).drawBehind {
            val l = layout ?: return@drawBehind
            val pad = 2.dp.toPx()
            for (i in 0 until l.lineCount) {
                val top = l.getLineTop(i)
                val h = l.getLineBottom(i) - top
                val left = l.getLineLeft(i)
                val right = l.getLineRight(i)
                if (right <= left) continue
                drawRect(p.mark, topLeft = Offset(left - pad, top + h * .58f), size = Size(right - left + pad * 2, h * .34f))
            }
        },
    )
}

@Composable
private fun HighlightCard(h: HighlightEntity, book: Pair<String, String>?, modifier: Modifier, onFav: () -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(20.dp))
            .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(book?.first ?: "", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                    val by = listOfNotNull(book?.second?.takeIf { it.isNotBlank() }, h.location.takeIf { it.isNotBlank() }).joinToString(" · ")
                    if (by.isNotEmpty()) Small(by)
                }
                RoundButton(
                    if (h.fav) R.drawable.ic_heart_fill else R.drawable.ic_heart,
                    if (h.fav) "Remove from favourites" else "Add to favourites", onFav, tint = p.heart,
                    iconModifier = Modifier.beat(h.fav),
                )
            }
            Chip(
                when {
                    h.dueDay == null -> "New"
                    h.lastGrade == "a" -> "Again from last time"
                    h.fav -> "Favourite"
                    else -> "Due today"
                },
            )
            HighlightedQuote("“${h.text}”")
        }
        if (h.note.isNotBlank()) {
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.bg).padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Tiny("Your note", color = p.sub)
                Text(h.note, fontSize = 14.sp, lineHeight = 20.sp, color = p.ink)
            }
        }
    }
}

/** Text with no extra space above the first line or below the last. */
private val tight = androidx.compose.ui.text.TextStyle(
    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
        alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
        trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
    ),
)

@Composable
private fun GradeButton(g: Grade, days: Int, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val bg: androidx.compose.ui.graphics.Color
    val fg: androidx.compose.ui.graphics.Color
    val sub: androidx.compose.ui.graphics.Color
    val border: androidx.compose.ui.graphics.Color
    when (g) {
        Grade.AGAIN -> { bg = p.card; fg = p.ink; sub = p.sub; border = p.line2 }
        Grade.GOOD -> { bg = p.accent; fg = p.onAccent; sub = p.onAccentSub; border = p.accent }
        Grade.EASY -> { bg = p.accentSoft; fg = p.accentDark; sub = p.accentDark; border = androidx.compose.ui.graphics.lerp(p.accentSoft, p.accent, .3f) }
    }
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(onClick = onClick, modifier = modifier.pressBounce(src, .94f).height(66.dp), shape = RoundedCornerShape(16.dp), color = bg, border = BorderStroke(1.dp, border), interactionSource = src) {
        // Tight line heights, so the two lines sit together in the middle with even space above and below.
        Column(
            Modifier.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (g) {
                    Grade.AGAIN -> Icon(painterResource(R.drawable.ic_again), null, Modifier.size(16.dp), tint = fg)
                    Grade.GOOD -> Paw(true, fg, size = 17.dp)
                    Grade.EASY -> Icon(painterResource(R.drawable.ic_star), null, Modifier.size(16.dp), tint = fg)
                }
                Text(g.label, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp, style = tight)
            }
            Text(if (days == 1) "tomorrow" else "$days days", color = sub, fontSize = 12.sp, lineHeight = 14.sp, style = tight)
        }
    }
}

@Composable
private fun EmptyToday(empty: Boolean, onAdd: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Cat(150.dp, Mood.SLEEP, bob = true)
        Text(if (empty) "No highlights yet" else "Nothing for today", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text(
            if (empty) "The cat is waiting for your first one. Add a highlight or import your notes." else "Your next set comes at the set hour.",
            color = p.sub, textAlign = TextAlign.Center, fontSize = 15.sp, modifier = Modifier.widthIn(max = 280.dp),
        )
        if (empty) Btn("Add a highlight", onAdd)
    }
}

@Composable
private fun Done(total: Int, streak: Int, week: List<Boolean>, setDay: Long, hour: Int, reminder: Boolean, party: Boolean, onAgain: () -> Unit) {
    val p = LocalPalette.current
    var petted by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        if (party) FallingPaws(listOf(p.accent, Color(0xFFF6A9B8), Color(0xFFFCE7A8), p.accentSoft), Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.jumpIn().clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Pet the cat", role = Role.Button) { petted = !petted }) {
                Cat(150.dp, if (petted) Mood.HAPPY else if (party) Mood.STAR else Mood.SLEEP, bob = true)
            }
            Text(if (party) "Purr-fect! All $total done" else "All $total done", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp, textAlign = TextAlign.Center, modifier = Modifier.jumpIn(140, 12f))
            Text(
                (if (party && streak > 1) "That’s a $streak-day streak. " else "") + (if (petted) "Purrrr… " else "") +
                    "The cat’s napping until tomorrow at ${hourLabel(hour)}." + if (reminder) " I’ll nudge you then." else "",
                color = p.sub, textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.widthIn(max = 280.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Last 7 days: ${week.count { it }} finished" },
            ) {
                week.forEachIndexed { i, on ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Paw(on, if (on) p.accent else p.line2, Modifier.jumpIn(220L + i * 50L, 10f))
                        val day = LocalDate.ofEpochDay(setDay - 6 + i)
                        Tiny(if (i == 6) "Today" else day.dayOfWeek.getDisplayName(DayStyle.NARROW, Locale.getDefault()))
                    }
                }
            }
            Btn("Go through today’s set again", onAgain, style = BtnStyle.PLAIN)
        }
    }
}
