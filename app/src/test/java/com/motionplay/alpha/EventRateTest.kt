package com.motionplay.alpha

import org.junit.Assert.assertEquals
import org.junit.Test

class EventRateTest {
    @Test
    fun countsOnlyTrackedFramesInEachWindow() {
        val rate = EventRate()
        rate.update(0, false)
        for (i in 1..20) rate.update(i * 50L, i % 2 == 0)
        assertEquals(10, rate.fps)
        for (i in 21..40) rate.update(i * 50L, false)
        assertEquals(0, rate.fps)
    }

    @Test
    fun discardsThePreviousRateAfterAStall() {
        val rate = EventRate()
        rate.update(0, true)
        assertEquals(1, rate.update(1_000, true))
        assertEquals(0, rate.update(3_000, true))
    }
}
