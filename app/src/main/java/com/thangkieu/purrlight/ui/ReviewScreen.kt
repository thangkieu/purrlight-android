package com.thangkieu.purrlight.ui

import androidx.compose.animation.AnimatedContent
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
            stamp = null
            if (left.size == 1) party = true
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Header: the day, the streak, the cat and the paw prints.
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Today", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
                Text(if (streak > 0) "$date · $streak-day streak" else date, color = p.sub, style = MaterialTheme.typography.bodyMedium)
            }
            if (cur != null) {
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Pet the cat", role = Role.Button) { pet() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cat(
                        56.dp, if (wiggle.value > 0f) Mood.HAPPY else mood, book = false,
                        modifier = Modifier.graphicsLayer { rotationZ = kotlin.math.sin(wiggle.value * 4 * Math.PI).toFloat() * 8f },
                    )
                    Spacer(Modifier.size(8.dp))
                    Surface(
                        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp),
                        color = p.card, border = BorderStroke(1.dp, p.line),
                    ) {
                        Text(
                            say ?: if (left.size == 1) "Mrrp. One for today." else "Mrrp. ${left.size} for today.",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).widthIn(max = 220.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                        )
                    }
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
                        Paw(done, if (done || now) p.accent else p.sub.copy(alpha = .55f))
                    }
                    Spacer(Modifier.size(6.dp))
                    Text("${set.size - left.size} of ${set.size}", color = p.sub, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        when {
            set.isEmpty() -> EmptyToday(all.isEmpty(), onAdd = { vm.go(Screen.Add()) })
            cur == null -> Done(set.size, streak, Streak.week(s.doneDays, setDay), setDay, s.hour, s.reminder, party,
                onAgain = { party = false; mood = Mood.IDLE; say = null; vm.again() })
            else -> Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedContent(
                    targetState = cur,
                    contentKey = { it.id },
                    transitionSpec = {
                        val dir = if (lastGrade == Grade.AGAIN) -1 else 1
                        (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { -dir * it / 6 }) togetherWith
                            (fadeOut(tween(200)) + slideOutHorizontally(tween(260)) { dir * it })
                    },
                    modifier = Modifier.weight(1f),
                    label = "card",
                ) { h ->
                    Box(Modifier.fillMaxSize()) {
                        HighlightCard(h, books.firstOrNull { it.id == h.bookId }?.let { it.title to it.author }, onFav = { vm.setFav(h.id, !h.fav) })
                        val st = stamp
                        if (st != null && h.id == cur.id) {
                            val shown = remember(st) { MutableTransitionState(false).apply { targetState = true } }
                            androidx.compose.animation.AnimatedVisibility(
                                visibleState = shown,
                                enter = scaleIn(initialScale = 1.8f) + fadeIn(),
                                modifier = Modifier.align(Alignment.TopEnd).padding(top = 64.dp, end = 18.dp),
                            ) {
                                Text(
                                    when (st) { Grade.AGAIN -> "Again"; Grade.GOOD -> "Good!"; Grade.EASY -> "Easy!" },
                                    modifier = Modifier.graphicsLayer { rotationZ = -12f }
                                        .border(3.dp, p.accent, RoundedCornerShape(12.dp))
                                        .background(p.card, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = p.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradeButton(Grade.AGAIN, Schedule.preview(cur.review, Grade.AGAIN), Modifier.weight(1f)) { rate(cur, Grade.AGAIN) }
                    GradeButton(Grade.GOOD, Schedule.preview(cur.review, Grade.GOOD), Modifier.weight(1f)) { rate(cur, Grade.GOOD) }
                    GradeButton(Grade.EASY, Schedule.preview(cur.review, Grade.EASY), Modifier.weight(1f)) { rate(cur, Grade.EASY) }
                }
                Text("Saved on this phone. Works offline.", color = p.sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HighlightCard(h: HighlightEntity, book: Pair<String, String>?, onFav: () -> Unit) {
    val p = LocalPalette.current
    Surface(Modifier.fillMaxSize(), shape = RoundedCornerShape(20.dp), color = p.card, border = BorderStroke(1.dp, p.line)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(book?.first ?: "", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val by = listOfNotNull(book?.second?.takeIf { it.isNotBlank() }, h.location.takeIf { it.isNotBlank() }).joinToString(" · ")
                    if (by.isNotEmpty()) Text(by, color = p.sub, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onFav) {
                    Icon(
                        if (h.fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (h.fav) "Remove from favourites" else "Add to favourites",
                        tint = if (h.fav) Color(0xFFD9466F) else p.sub,
                    )
                }
            }
            Chip(
                when {
                    h.dueDay == null -> "New"
                    h.lastGrade == "a" -> "Again from last time"
                    h.fav -> "Favourite"
                    else -> "Due today"
                },
            )
            Text(
                buildAnnotatedString { withStyle(SpanStyle(background = p.mark)) { append("“${h.text}”") } },
                style = quoteStyle, color = p.ink,
            )
            if (h.note.isNotBlank()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.bg).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Your note", style = MaterialTheme.typography.labelMedium, color = p.sub)
                    Text(h.note, style = MaterialTheme.typography.bodyMedium, color = p.body2)
                }
            }
        }
    }
}

@Composable
private fun GradeButton(g: Grade, days: Int, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val (bg, fg, sub) = when (g) {
        Grade.AGAIN -> Triple(p.card, p.ink, p.sub)
        Grade.GOOD -> Triple(p.accent, p.onAccent, p.onAccentSub)
        Grade.EASY -> Triple(p.accentSoft, p.accentDark, p.accentDark)
    }
    Surface(
        onClick = onClick, modifier = modifier.height(64.dp), shape = RoundedCornerShape(16.dp), color = bg,
        border = if (g == Grade.AGAIN) BorderStroke(1.dp, p.line2) else null,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                when (g) {
                    Grade.AGAIN -> Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp), tint = fg)
                    Grade.GOOD -> Paw(true, fg, size = 18.dp)
                    Grade.EASY -> Icon(Icons.Filled.Star, null, Modifier.size(18.dp), tint = fg)
                }
                Text(g.label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Text(if (days == 1) "tomorrow" else "$days days", color = sub, fontSize = 12.sp)
        }
    }
}

@Composable
private fun EmptyToday(empty: Boolean, onAdd: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Cat(150.dp, Mood.SLEEP, bob = true)
        Spacer(Modifier.height(16.dp))
        Text(if (empty) "No highlights yet" else "Nothing for today", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            if (empty) "The cat is waiting for your first one. Add a highlight or import your notes." else "Your next set comes at the set hour.",
            color = p.sub, textAlign = TextAlign.Center,
        )
        if (empty) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAdd) { Text("Add a highlight") }
        }
    }
}

@Composable
private fun Done(total: Int, streak: Int, week: List<Boolean>, setDay: Long, hour: Int, reminder: Boolean, party: Boolean, onAgain: () -> Unit) {
    val p = LocalPalette.current
    var petted by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        if (party) FallingPaws(listOf(p.accent, Color(0xFFF6A9B8), Color(0xFFFCE7A8), p.accentSoft), Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Pet the cat", role = Role.Button) { petted = !petted }) {
                Cat(150.dp, if (petted) Mood.HAPPY else if (party) Mood.STAR else Mood.SLEEP, bob = true)
            }
            Text(if (party) "Purr-fect! All $total done" else "All $total done", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(
                (if (party && streak > 1) "That’s a $streak-day streak. " else "") + (if (petted) "Purrrr… " else "") +
                    "The cat’s napping until tomorrow at ${hourLabel(hour)}." + if (reminder) " I’ll nudge you then." else "",
                color = p.sub, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Last 7 days: ${week.count { it }} finished" },
            ) {
                week.forEachIndexed { i, on ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Paw(on, if (on) p.accent else p.line2)
                        val day = LocalDate.ofEpochDay(setDay - 6 + i)
                        Text(if (i == 6) "Today" else day.dayOfWeek.getDisplayName(DayStyle.NARROW, Locale.getDefault()), color = p.sub, fontSize = 11.sp)
                    }
                }
            }
            OutlinedButton(onClick = onAgain) { Text("Go through today’s set again") }
        }
    }
}
