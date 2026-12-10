package com.motionplay.alpha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class FlowTest {
    @Test
    fun palmAnchorPrefersIndexAndPinkyOverThumb() {
        val center = checkNotNull(palmCenter(
            Hand(.5f, .8f, 1), Hand(.4f, .4f, 1), Hand(.6f, .4f, 1), Hand(.1f, .5f, 1)
        ))
        assertEquals(.5f, center.x, .001f)
        assertEquals(.48f, center.y, .001f)
        assertEquals(1, center.side)
        assertNull(palmCenter(null, null, null, null))
    }

    @Test
    fun tracksTranslationAndKeepsHandIdentity() {
        val size = 80
        val random = Random(7)
        val source = random.nextBytes(size * size)
        val shifted = ByteArray(source.size)
        for (y in 2 until size) {
            for (x in 0 until size - 3) {
                shifted[(y - 2) * size + x + 3] = source[y * size + x]
            }
        }
        val result = Flow.move(Gray(size, size, source), Gray(size, size, shifted), Hand(.5f, .5f, 1))
        assertNotNull(result)
        checkNotNull(result)
        assertEquals(.5f + 3f / size, result.x, .001f)
        assertEquals(.5f - 2f / size, result.y, .001f)
        assertEquals(1, result.side)
    }

    @Test
    fun rejectsTexturelessFrames() {
        val frame = Gray(80, 80, ByteArray(80 * 80))
        assertNull(Flow.move(frame, frame, Hand(.5f, .5f)))
    }

    @Test
    fun tracksWhenTheHandMovesIntoTheEdgeSearchMargin() {
        val size = 80
        val source = Random(11).nextBytes(size * size)
        val shifted = ByteArray(source.size)
        for (y in 0 until size) {
            for (x in 3 until size) {
                shifted[y * size + x - 3] = source[y * size + x]
            }
        }
        val start = Hand(9f / size, .5f, 1)
        val result = checkNotNull(Flow.move(Gray(size, size, source), Gray(size, size, shifted), start))
        assertEquals(6f / size, result.x, .001f)
        assertEquals(start.y, result.y, .001f)
        assertEquals(start.side, result.side)
    }
}
