package com.motionplay.alpha

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PabitinMatchTest {
    @Test
    fun mapsMirroredShouldersAndRejectsHandsCrossingTheCenter() {
        assertEquals(0, playerLane(Shoulders(.72f, .5f, .2f)))
        assertEquals(1, playerLane(Shoulders(.28f, .5f, .2f)))
        assertNull(playerLane(Shoulders(.5f, .5f, .2f)))
        assertEquals(listOf(Hand(.25f, .5f, 3)), laneHands(1,
            listOf(Hand(.7f, .5f, 0), Hand(.25f, .5f, 1))))
    }

    @Test
    fun vsRejectsCrossLaneScoreAndUpdatesBothInOneFrame() {
        val match = PabitinMatch(PabitinMode.VS, Difficulty.KIDS)
        match.advance(500)
        val left = prize(match, 0)
        val right = prize(match, 1)
        assertTrue(match.catch(mapOf(0 to right, 2 to left), 2f).isEmpty())
        assertEquals(listOf(0, 1), match.catch(mapOf(0 to left, 2 to right), 2f).map { it.first })
        assertEquals(listOf(1, 1), match.lanes.map { it.score })
        assertEquals(0, match.winner)
        match.advance(30_000)
        assertTrue(match.finished)
        assertTrue(match.catch(mapOf(0 to prize(match, 0)), 2f).isEmpty())
    }

    @Test
    fun teamAwardsOneBonusPerPairedCatch() {
        val match = PabitinMatch(PabitinMode.TEAM, Difficulty.KIDS)
        match.advance(500)
        match.catch(mapOf(0 to prize(match, 0)), 2f)
        assertEquals(1, match.teamScore)
        match.advance(600)
        match.catch(mapOf(2 to prize(match, 1)), 2f)
        assertEquals(4, match.teamScore)
        match.advance(600)
        match.catch(mapOf(1 to prize(match, 0)), 2f)
        assertEquals(5, match.teamScore)
        assertEquals(2, match.teamBonus)
    }

    private fun prize(match: PabitinMatch, side: Int): Cursor {
        val round = match.lanes[side]
        val target = round.targets.first()
        return Cursor((target.x + side) / 2, target.y + round.frameY)
    }
}
