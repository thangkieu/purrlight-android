package com.thangkieu.purrlight

import com.thangkieu.purrlight.core.Grade
import com.thangkieu.purrlight.core.ReviewState
import com.thangkieu.purrlight.core.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The schedule must match the Telegram bot's exactly. */
class ScheduleTest {
    private val new = ReviewState()

    @Test fun newHighlight() {
        assertEquals(1, Schedule.rate(new, Grade.AGAIN, 100).interval)
        assertEquals(3, Schedule.rate(new, Grade.GOOD, 100).interval)
        val easy = Schedule.rate(new, Grade.EASY, 100)
        assertEquals(7, easy.interval)
        assertEquals(2.65, easy.ease, 1e-9)
        assertEquals(107L, easy.dueDay)
    }

    @Test fun seenBefore() {
        val s = ReviewState(interval = 8, ease = 2.5, reps = 2, dueDay = 100)
        assertEquals(20, Schedule.rate(s, Grade.GOOD, 100).interval)
        assertEquals(26, Schedule.rate(s, Grade.EASY, 100).interval)
        val again = Schedule.rate(s, Grade.AGAIN, 100)
        assertEquals(1, again.interval)
        assertEquals(0, again.reps)
        assertEquals(2.3, again.ease, 1e-9)
    }

    @Test fun easeNeverBelowFloor() {
        assertEquals(1.3, Schedule.rate(ReviewState(ease = 1.35, reps = 3, interval = 4), Grade.AGAIN, 0).ease, 1e-9)
    }

    @Test fun caps() {
        assertEquals(180, Schedule.rate(ReviewState(interval = 150, ease = 3.0, reps = 5), Grade.GOOD, 0).interval)
        assertEquals(30, Schedule.rate(ReviewState(interval = 20, ease = 2.5, reps = 3, fav = true), Grade.EASY, 0).interval)
    }

    @Test fun roundsLikeJavaScript() {
        // 3 * 2.5 = 7.5, which JavaScript's Math.round makes 8.
        assertEquals(8, Schedule.rate(ReviewState(interval = 3, ease = 2.5, reps = 1), Grade.GOOD, 0).interval)
    }

    @Test fun untappedComesBackAfterAWeekOrItsGap() {
        assertEquals(17L, Schedule.untapped(ReviewState(), 10).dueDay)
        assertEquals(30L, Schedule.untapped(ReviewState(interval = 20), 10).dueDay)
        assertEquals(40L, Schedule.untapped(ReviewState(interval = 90, fav = true), 10).dueDay)
    }

    @Test fun favouriteBringsFarDatesCloser() {
        val s = Schedule.setFav(ReviewState(interval = 90, dueDay = 200), true, 100)
        assertEquals(30, s.interval)
        assertEquals(130L, s.dueDay)
    }

    @Test fun pickDueFirstButKeepsASlotForNew() {
        data class H(val name: String, val s: ReviewState)
        val all = listOf(
            H("due1", ReviewState(dueDay = 5, reps = 1, interval = 3)),
            H("due2", ReviewState(dueDay = 8, reps = 1, interval = 3)),
            H("due3", ReviewState(dueDay = 9, reps = 1, interval = 3)),
            H("new", ReviewState()),
            H("later", ReviewState(dueDay = 30, reps = 1, interval = 3)),
        )
        val picks = Schedule.pick(all, { it.s }, today = 10, n = 3, random = Random(1)).map { it.name }
        assertEquals(listOf("due1", "due2", "new"), picks)
    }

    @Test fun pickFillsWithFavouritesThenSoonest() {
        data class H(val name: String, val s: ReviewState)
        val all = listOf(
            H("soon", ReviewState(dueDay = 12, reps = 1, interval = 3)),
            H("fav", ReviewState(dueDay = 40, reps = 1, interval = 3, fav = true)),
            H("far", ReviewState(dueDay = 90, reps = 1, interval = 3)),
        )
        val picks = Schedule.pick(all, { it.s }, today = 10, n = 2, random = Random(1)).map { it.name }
        assertEquals(listOf("fav", "soon"), picks)
        assertTrue(Schedule.pick(emptyList<H>(), { it.s }, 10, 5).isEmpty())
    }
}
