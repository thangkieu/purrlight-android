package com.thangkieu.purrlight.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.random.Random

enum class Grade(val code: String, val label: String) {
    AGAIN("a", "Again"), GOOD("g", "Good"), EASY("e", "Easy");

    companion object {
        fun of(code: String?): Grade? = entries.firstOrNull { it.code == code }
    }
}

/** One highlight's place in the spaced repetition schedule. Days are epoch days. */
data class ReviewState(
    val interval: Int = 0,
    val ease: Double = 2.5,
    val reps: Int = 0,
    val dueDay: Long? = null,
    val fav: Boolean = false,
)

/**
 * The bot's schedule (src/highlights/reviews.js and daily.js), unchanged:
 * Again comes back tomorrow, Good after 3 days then a growing gap, Easy after 7 days then faster.
 * Gaps stop at 180 days, or 30 for favourites.
 */
object Schedule {
    const val MAX_INTERVAL = 180
    const val FAV_MAX = 30
    const val NEW_GAP = 7

    fun cap(fav: Boolean) = if (fav) FAV_MAX else MAX_INTERVAL

    fun rate(s: ReviewState, grade: Grade, today: Long): ReviewState {
        var interval: Int
        var ease = s.ease
        var reps = s.reps
        when (grade) {
            Grade.AGAIN -> {
                reps = 0
                interval = 1
                ease = max(1.3, ease - 0.2)
            }
            Grade.GOOD -> {
                interval = if (reps == 0) 3 else jsRound(max(s.interval, 1) * ease)
                reps += 1
            }
            Grade.EASY -> {
                interval = if (reps == 0) 7 else jsRound(max(s.interval, 1) * ease * 1.3)
                ease += 0.15
                reps += 1
            }
        }
        interval = min(interval, cap(s.fav))
        return s.copy(interval = interval, ease = ease, reps = reps, dueDay = today + interval)
    }

    /** What the interval would become, without saving: for the "back in 8 days" labels. */
    fun preview(s: ReviewState, grade: Grade): Int = rate(s, grade, 0).interval

    /** When a highlight comes back if you don't tap anything: after its current gap, or a week if new. */
    fun untapped(s: ReviewState, day: Long): ReviewState =
        s.copy(dueDay = day + min(max(s.interval, NEW_GAP), cap(s.fav)))

    fun setFav(s: ReviewState, fav: Boolean, today: Long): ReviewState {
        if (!fav) return s.copy(fav = false)
        val interval = min(s.interval, FAV_MAX)
        val due = s.dueDay?.let { if (it > today + FAV_MAX) today + FAV_MAX else it }
        return s.copy(fav = true, interval = interval, dueDay = due)
    }

    /**
     * Today's set: due ones first (most overdue first), keeping a slot for one you haven't seen,
     * then ones you haven't seen, then favourites, then whichever comes due soonest.
     */
    fun <T> pick(all: List<T>, state: (T) -> ReviewState, today: Long, n: Int, random: Random = Random.Default): List<T> {
        data class E<T>(val item: T, val d: Long, val fav: Boolean, val r: Double)
        val due = mutableListOf<E<T>>()
        val fresh = mutableListOf<T>()
        val later = mutableListOf<E<T>>()
        for (h in all) {
            val s = state(h)
            val d = s.dueDay
            when {
                d == null -> fresh += h
                d <= today -> due += E(h, d, s.fav, random.nextDouble())
                else -> later += E(h, d, s.fav, random.nextDouble())
            }
        }
        val dueList = due.sortedWith(compareBy<E<T>> { it.d }.thenBy { it.r }).map { it.item }
        val freshList = fresh.shuffled(random)
        val dueTake = min(dueList.size, if (freshList.isNotEmpty()) n - 1 else n).coerceAtLeast(0)
        val picks = (dueList.take(dueTake) + freshList).take(n).toMutableList()
        val laterList = later.sortedWith(compareBy<E<T>>({ if (it.fav) 0 else 1 }, { it.d }, { it.r })).map { it.item }
        for (h in dueList.drop(dueTake) + laterList) {
            if (picks.size >= n) break
            picks += h
        }
        return picks
    }

    /** "tomorrow", "in 8 days". */
    fun whenLabel(days: Int): String = if (days == 1) "tomorrow" else "in $days days"

    private fun jsRound(x: Double): Int = kotlin.math.floor(x + 0.5).toInt()
}
