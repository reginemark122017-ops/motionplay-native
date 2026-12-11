package com.motionplay.alpha

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcadeRoundTest {
    @Test
    fun vsCountdownPausesForBriefLossAndResetsAfterSustainedLoss() {
        val countdown = ReadyCountdown()
        countdown.update(1_000, true)
        countdown.update(1_000, true)
        assertEquals(2_000L, countdown.remaining)
        countdown.update(120, false)
        assertFalse(countdown.waiting)
        countdown.update(40, true)
        assertEquals(2_000L, countdown.remaining)
        countdown.update(1_000, true)
        assertEquals(1_000L, countdown.remaining)
        countdown.update(450, false)
        assertTrue(countdown.waiting)
        assertEquals(3_000L, countdown.remaining)
    }

    @Test
    fun palayokBridgesOneMissingSampleOnlyWithMatchingFlowEvidence() {
        val history = SwipeHistory()
        val cursor = Cursor(.25f, .5f)
        history.record(100, mapOf(0 to cursor))
        history.record(140, emptyMap())
        assertEquals(null, history.origin(0, 180, extended = false))
        assertEquals(null, history.origin(0, 180, extended = false, linkedFrom = 90))
        assertEquals(cursor, history.origin(0, 180, extended = false, linkedFrom = 100))
        assertEquals(null, history.origin(0, 200, extended = false, linkedFrom = 100))
    }

    @Test
    fun stationaryHandCannotCollectRespawnedPabitinPrize() {
        val round = ArcadeRound(ArcadeGame.PABITIN, Difficulty.TODDLER, Lesson.PICTURES, false)
        round.advance(500)
        val prize = round.targets.first()
        val held = Cursor(prize.x - .055f, prize.y + round.frameY)
        assertEquals(RoundEvent.HIT, round.attempt(held, null, 2f))
        round.advance(5_000)
        val replacement = round.targets.first()
        val contact = Cursor(replacement.x + .055f, replacement.y + round.frameY)
        assertEquals(RoundEvent.NONE, round.attempt(contact, null, 2f))
        assertEquals(RoundEvent.NONE, round.attempt(Cursor(.5f, .9f), null, 2f))
        assertEquals(RoundEvent.HIT, round.attempt(contact, null, 2f))
    }

    @Test
    fun dwellRequiresReleaseAndSuppressesButtonsUnderTheHandAtArrival() {
        val dwell = MenuDwell()
        val hovering = mapOf(0 to "lesson")
        dwell.requireExit(hovering, 0)
        assertEquals(null, dwell.update(hovering, 900, 800))
        dwell.update(emptyMap(), 1_100, 800)
        dwell.update(hovering, 1_150, 800)
        assertEquals("lesson", dwell.update(hovering, 1_950, 800))
        dwell.update(emptyMap(), 2_015, 800)
        assertEquals(null, dwell.update(hovering, 2_080, 800))
        assertEquals(null, dwell.update(hovering, 3_000, 800))
        assertEquals(null, dwell.update(mapOf(1 to "lesson"), 4_000, 800))
    }

    @Test
    fun swipeHistoryExtendsThroughAcceptedSamplesButNeverAcrossAMissingHand() {
        val history = SwipeHistory()
        val first = Cursor(.2f, .5f)
        val second = Cursor(.21f, .5f)
        history.record(100, mapOf(0 to first))
        history.record(140, mapOf(0 to second))
        assertEquals(first, history.origin(0, 180, extended = true))
        assertEquals(second, history.origin(0, 180, extended = false))
        history.record(180, emptyMap())
        assertEquals(null, history.origin(0, 220, extended = true))
    }

    @Test
    fun pabitinKeepsRemainingPrizesAndRewardsACombo() {
        val round = ArcadeRound(ArcadeGame.PABITIN, Difficulty.TODDLER, Lesson.PICTURES, true, Random(10))
        repeat(3) { index ->
            round.advance(500)
            val prize = round.targets.first()
            val result = round.attempt(Cursor(prize.x, prize.y + round.frameY), null, 2f)
            assertEquals(if (index == 2) RoundEvent.BONUS else RoundEvent.HIT, result)
            if (index < 2) assertEquals(2 - index, round.targets.size)
        }
        assertEquals(5, round.score)
    }

    @Test
    fun palayokRequiresAControlledSwipe() {
        val round = ArcadeRound(ArcadeGame.PALAYOK, Difficulty.KIDS, Lesson.PICTURES, false, Random(5))
        round.advance(400)
        val pot = round.targets.single()
        val end = Cursor(pot.x + .07f, pot.y)
        assertEquals(RoundEvent.NONE, round.attempt(Cursor(pot.x, pot.y), null, 2f))
        assertEquals(RoundEvent.NONE, round.attempt(end, Cursor(pot.x - .3f, pot.y), 2f))
        assertEquals(RoundEvent.HIT, round.attempt(end, Cursor(pot.x - .07f, pot.y), 2f))
    }

    @Test
    fun abakadaWrongAnswerKeepsScoreAndCorrectAnswerChangesPrompt() {
        val round = ArcadeRound(ArcadeGame.ABAKADA, Difficulty.KIDS, Lesson.LETTERS, true, Random(2))
        val answer = round.answer
        val wrong = round.targets.first { it.value != answer }
        val correct = round.targets.first { it.value == answer }
        round.advance(400)
        assertEquals(RoundEvent.MISS, round.attempt(Cursor(wrong.x, wrong.y), null, 2f))
        assertEquals(0, round.score)
        assertEquals(answer, round.answer)
        round.advance(601)
        assertEquals(RoundEvent.HIT, round.attempt(Cursor(correct.x, correct.y), null, 2f))
        assertEquals(1, round.score)
        assertFalse(answer == round.answer)
        assertTrue("NG" in Lesson.LETTERS.choices(true))
    }

    @Test
    fun roundEndsAfterThirtySecondsWithoutTracking() {
        val round = ArcadeRound(ArcadeGame.ABAKADA, Difficulty.TODDLER, Lesson.PICTURES, true)
        round.advance(30_000)
        assertTrue(round.finished)
        assertEquals(0, round.timeLeft)
        assertEquals(RoundEvent.NONE, round.attempt(Cursor(.5f, .58f), null, 2f))
    }

    @Test
    fun visualPredictionIsCappedAndClearsOnDropout() {
        val motion = CursorMotion()
        motion.update(mapOf(0 to Cursor(.2f, .3f)), 100, 100)
        val moved = motion.update(mapOf(0 to Cursor(.28f, .3f)), 140, 175).getValue(0)
        assertEquals(.292f, moved.x, .001f)
        assertTrue(motion.update(emptyMap(), 180, 180).isEmpty())
        assertEquals(.5f, motion.update(mapOf(0 to Cursor(.5f, .3f)), 200, 200).getValue(0).x, .001f)
    }
}
