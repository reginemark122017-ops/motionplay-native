package com.motionplay.alpha

import kotlin.math.abs

internal enum class PabitinMode { SOLO, VS, TEAM }

internal fun pabitinLane(screenX: Float): Int = if (screenX < .5f) 0 else 1

internal fun playerLane(shoulders: Shoulders): Int? =
    if (shoulders.x in .46f..0.54f) null else pabitinLane(1f - shoulders.x)

internal fun laneHands(lane: Int, hands: List<Hand>): List<Hand> =
    hands.filter { pabitinLane(1f - it.x) == lane }.map { it.copy(side = lane * 2 + it.side) }

internal class PabitinMatch(val mode: PabitinMode, difficulty: Difficulty) {
    val lanes = List(2) { ArcadeRound(ArcadeGame.PABITIN, difficulty, Lesson.PICTURES, false) }
    private val pending = LongArray(2) { -10_000L }
    private var elapsed = 0L
    var teamBonus = 0
        private set
    val teamScore get() = lanes.sumOf { it.score } + teamBonus
    val winner get() = lanes[0].score.compareTo(lanes[1].score)
    val timeLeft get() = lanes.first().timeLeft
    val finished get() = lanes.first().finished

    fun advance(deltaMs: Long) {
        elapsed += deltaMs
        lanes.forEach { it.advance(deltaMs) }
    }

    fun catch(cursors: Map<Int, Cursor>, aspect: Float): List<Pair<Int, Prize>> {
        val hits = mutableListOf<Pair<Int, Prize>>()
        for ((side, cursor) in cursors) {
            val lane = side / 2
            if (lane !in lanes.indices || cursor.x !in 0f..1f || pabitinLane(cursor.x) != lane) continue
            val round = lanes[lane]
            val local = Cursor(cursor.x * 2 - lane, cursor.y)
            if (round.attempt(local, null, aspect / 2, side) == RoundEvent.NONE) continue
            val at = checkNotNull(round.lastHit)
            hits += lane to at.copy(x = (at.x + lane) / 2)
            if (mode == PabitinMode.TEAM) {
                pending[lane] = elapsed
                if (abs(pending[0] - pending[1]) <= 1_000) {
                    teamBonus += 2
                    pending.fill(-10_000)
                }
            }
        }
        return hits
    }
}
