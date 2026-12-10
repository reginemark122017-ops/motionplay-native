package com.motionplay.alpha

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandLockTest {
    @Test
    fun pausesForAMissingShiftedOrMuchCloserPose() {
        val lock = HandLock(0, Shoulders(.5f, .45f, .2f))
        assertTrue(lock.accepts(Shoulders(.55f, .5f, .22f)))
        assertFalse(lock.accepts(null))
        assertFalse(lock.accepts(Shoulders(.75f, .45f, .2f)))
        assertFalse(lock.accepts(Shoulders(.5f, .45f, .34f)))
    }
}
