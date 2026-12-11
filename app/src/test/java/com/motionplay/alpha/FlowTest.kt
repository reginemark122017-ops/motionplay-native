package com.motionplay.alpha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class FlowTest {
    @Test
    fun hidesASwipeCursorThatDriftsOntoTheOtherHand() {
        val separated = listOf(Hand(.2f, .5f, 0), Hand(.8f, .5f, 1))
        val merged = listOf(Hand(.77f, .5f, 0), Hand(.79f, .5f, 1))
        assertEquals(listOf(merged[1]), distinctSwipeHands(merged, separated, 2f))
        assertEquals(merged, distinctSwipeHands(merged, merged, 2f))
    }

    @Test
    fun liveTrackerCanSkipABlurredFrameWithoutPublishingAStaleHand() {
        val size = 80
        val pixels = Random(31).nextBytes(size * size)
        val original = Gray(size, size, pixels)
        val blurred = Gray(size, size, ByteArray(pixels.size))
        val shifted = ByteArray(pixels.size)
        for (y in 0 until size) {
            for (x in 0 until size - 5) shifted[y * size + x + 5] = pixels[y * size + x]
        }
        val clean = Gray(size, size, shifted)
        val hand = Hand(.5f, .5f)
        val tracker = LiveHandFlow()
        tracker.remember(listOf(hand), listOf(hand), original, 100)
        assertNull(tracker.follow(hand.side, blurred, 140))
        tracker.remember(emptyList(), listOf(hand), blurred, 140)
        val recovered = checkNotNull(tracker.follow(hand.side, clean, 180))
        assertEquals(.5f + 5f / size, recovered.x, .001f)
        assertNull(tracker.follow(hand.side, clean, 200))
    }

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

    @Test
    fun fastSearchRecoversALargeTranslation() {
        val size = 96
        val source = Random(21).nextBytes(size * size)
        val shifted = ByteArray(source.size)
        val dx = 14
        val dy = 12
        for (y in 0 until size - dy) {
            for (x in 0 until size - dx) {
                shifted[(y + dy) * size + x + dx] = source[y * size + x]
            }
        }
        val before = Gray(size, size, source)
        val after = Gray(size, size, shifted)
        val hand = Hand(.5f, .5f)
        assertNull(Flow.move(before, after, hand, allowFast = false))
        val result = checkNotNull(Flow.move(before, after, hand))
        assertEquals(.5f + dx.toFloat() / size, result.x, .001f)
        assertEquals(.5f + dy.toFloat() / size, result.y, .001f)
    }
}
