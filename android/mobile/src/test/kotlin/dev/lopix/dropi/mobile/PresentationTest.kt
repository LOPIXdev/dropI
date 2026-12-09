package dev.lopix.dropi.mobile

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class PresentationTest {
    private val now = Instant.parse("2026-12-09T10:00:00Z")

    @Test
    fun `days follow Istanbul rather than UTC`() {
        // 22:30 UTC on the 8th is 01:30 on the 9th in Istanbul.
        val heading = dayHeading(Instant.parse("2026-12-08T22:30:00Z"), now)
        assertEquals("Today", heading.title)
        assertEquals("9 December 2026", heading.detail)
        assertEquals("01:30", clockTime(Instant.parse("2026-12-08T22:30:00Z")))
    }

    @Test
    fun `earlier days are named`() {
        assertEquals("Yesterday", dayHeading(Instant.parse("2026-12-08T08:00:00Z"), now).title)
        assertEquals("Monday", dayHeading(Instant.parse("2026-12-07T08:00:00Z"), now).title)
    }
}
