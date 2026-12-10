package com.motionplay.alpha

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcadeRoundTest {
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
