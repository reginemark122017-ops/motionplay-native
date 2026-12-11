package com.motionplay.alpha

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PalmEvidenceTest {
    private fun point(visibility: Float, x: Float = .5f, presence: Float? = .95f) =
        PalmEvidence(Hand(x, .5f), visibility, presence)

    @Test
    fun rejectsLowConfidenceAndIsolatedLandmarks() {
        assertNull(confirmedPalm(List(4) { point(.42f) }, point(.95f), null))
        assertNull(confirmedPalm(listOf(point(.95f), null, null, null), point(.95f), null))
        assertNull(confirmedPalm(List(4) { point(.95f) }, null, null))
        assertNull(confirmedPalm(List(4) { point(.95f, presence = .1f) }, point(.95f), null))
    }

    @Test
    fun keepsAVisibleHandWithPartiallyOccludedLandmarks() {
        assertNotNull(confirmedPalm(listOf(null, point(.86f), point(.74f, .53f), null), null, point(.85f)))
    }
}
