package com.thangkieu.purrlight.core

/** Days in a row you finished your daily set. */
object Streak {
    /**
     * Counts back from [today]. If today's set isn't finished yet the streak still stands from yesterday,
     * so it doesn't drop to zero first thing in the morning.
     */
    fun count(done: Collection<Long>, today: Long): Int {
        val set = done.toHashSet()
        var day = if (today in set) today else today - 1
        var n = 0
        while (day in set) {
            n++
            day--
        }
        return n
    }

    /** The last seven days ending today, oldest first: true where the set was finished. */
    fun week(done: Collection<Long>, today: Long): List<Boolean> {
        val set = done.toHashSet()
        return (6 downTo 0).map { (today - it) in set }
    }
}
