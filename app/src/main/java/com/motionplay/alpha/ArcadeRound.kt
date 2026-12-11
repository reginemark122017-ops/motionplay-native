package com.motionplay.alpha

import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

internal enum class ArcadeGame(val title: String) {
    PABITIN("Pabitin Fiesta"), PALAYOK("Pukpok Palayok"), ABAKADA("Abakada Pop"), CLASSIC("Balloon Pop")
}

internal enum class Difficulty(val title: String, val filipino: String) {
    STANDARD("Standard", "Karaniwan"), KIDS("Kids", "Bata"), TODDLER("Toddler", "Paslit");

    val easy get() = this != STANDARD
}

internal enum class Performance(val resolution: Int, val effects: Int) {
    ULTRA_FAST(320, 3), BALANCED(384, 8), QUALITY(448, 12)
}

internal enum class Lesson {
    LETTERS, NUMBERS, COLORS, SHAPES, ANIMALS, FRUITS, WORDS, PICTURES;

    fun name(filipino: Boolean) = if (filipino) {
        listOf("Mga letra", "Mga numero", "Mga kulay", "Mga hugis", "Mga hayop", "Mga prutas", "Mga salita", "Mga larawan")[ordinal]
    } else name.lowercase().replaceFirstChar { it.uppercase() }

    fun choices(filipino: Boolean): List<String> = when (this) {
        LETTERS -> if (filipino) ('A'..'Z').map(Char::toString) + listOf("Ñ", "NG") else ('A'..'Z').map(Char::toString)
        NUMBERS -> (1..10).map(Int::toString)
        COLORS, SHAPES, ANIMALS, FRUITS, WORDS, PICTURES -> listOf("0", "1", "2", "3")
    }

    fun word(value: String, filipino: Boolean): String {
        val index = value.toIntOrNull() ?: return value
        return when (this) {
            COLORS -> (if (filipino) listOf("pula", "asul", "dilaw", "berde") else listOf("red", "blue", "yellow", "green"))[index]
            SHAPES -> (if (filipino) listOf("bilog", "parisukat", "tatsulok", "puso") else listOf("circle", "square", "triangle", "heart"))[index]
            ANIMALS -> (if (filipino) listOf("aso", "pusa", "manok", "isda") else listOf("dog", "cat", "chicken", "fish"))[index]
            FRUITS, PICTURES -> (if (filipino) listOf("saging", "mangga", "pakwan", "pinya") else listOf("banana", "mango", "watermelon", "pineapple"))[index]
            WORDS -> (if (filipino) listOf("araw", "buwan", "bahay", "bituin") else listOf("sun", "moon", "house", "star"))[index]
            else -> value
        }
    }

    fun symbol(value: String): String {
        val index = value.toIntOrNull() ?: return value
        return when (this) {
            SHAPES -> listOf("●", "■", "▲", "♥")[index]
            ANIMALS -> listOf("🐶", "🐱", "🐔", "🐟")[index]
            FRUITS, PICTURES -> listOf("🍌", "🥭", "🍉", "🍍")[index]
            WORDS -> listOf("☀", "☾", "⌂", "★")[index]
            COLORS -> "●"
            else -> value
        }
    }
}

internal data class Cursor(val x: Float, val y: Float)
internal data class Prize(val x: Float, val y: Float, val golden: Boolean, val value: String = "")
internal enum class RoundEvent { NONE, HIT, BONUS, MISS }

internal class ArcadeRound(
    val game: ArcadeGame,
    val difficulty: Difficulty,
    val lesson: Lesson,
    val filipino: Boolean,
    private val random: Random = Random.Default
) {
    var score = 0
        private set
    var combo = 0
        private set
    var answer = ""
        private set
    var targets = emptyList<Prize>()
        private set
    var lastHit: Prize? = null
        private set
    private var elapsed = 0L
    private var spawnedAt = 0L
    private var readyAt = 350L
    private var lastCatch = -10_000L
    private var catches = 0
    private data class Contact(val target: Prize, val radius: Float)
    private val consumedContacts = mutableMapOf<Int, Contact>()
    private val level get() = if (difficulty == Difficulty.TODDLER) 0 else (catches / 5).coerceAtMost(3)
    val timeLeft get() = ((30_000L - elapsed + 999) / 1_000).toInt().coerceAtLeast(0)
    val finished get() = elapsed >= 30_000L
    val radius get() = when (difficulty) {
        Difficulty.STANDARD -> .08f - level * .004f
        Difficulty.KIDS -> .105f - level * .003f
        Difficulty.TODDLER -> .13f
    }
    val frameY get() = if (game != ArcadeGame.PABITIN) 0f else {
        val pace = (if (difficulty.easy) 3_000f else 2_000f) - level * 160
        sin(elapsed / pace) * if (difficulty.easy) .045f else .10f
    }

    init { spawn() }

    fun advance(deltaMs: Long) {
        elapsed = (elapsed + deltaMs.coerceAtLeast(0)).coerceAtMost(30_000)
        if (game == ArcadeGame.PABITIN && elapsed - spawnedAt >= if (difficulty.easy) 5_000 else 3_800) spawn()
    }

    fun attempt(current: Cursor, previous: Cursor?, aspect: Float, side: Int = 0): RoundEvent {
        val consumed = consumedContacts[side]
        if (consumed != null) {
            val target = consumed.target
            val margin = if (difficulty == Difficulty.TODDLER) .012f else .022f
            if (hypot((current.x - target.x) * aspect, current.y - target.y) < consumed.radius + margin) {
                return RoundEvent.NONE
            }
            consumedContacts.remove(side)
        }
        if (finished || elapsed < readyAt) return RoundEvent.NONE
        if (game == ArcadeGame.PALAYOK) {
            val from = previous ?: return RoundEvent.NONE
            val movement = hypot((current.x - from.x) * aspect, current.y - from.y)
            val minimum = if (difficulty == Difficulty.STANDARD) .040f else .022f
            if (movement < minimum || movement > .46f) return RoundEvent.NONE
        }
        val from = if (consumed == null) previous ?: current else current
        val hit = targets.firstOrNull {
            // Pabitin uses the live reach position; hits in other games also accept a swipe through a target.
            val start = if (game == ArcadeGame.PABITIN) current else from
            intersects(start, current, Cursor(it.x, it.y + frameY), radius, aspect)
        } ?: return RoundEvent.NONE
        lastHit = hit.copy(y = hit.y + frameY)
        if (game == ArcadeGame.PABITIN || game == ArcadeGame.ABAKADA) {
            consumedContacts[side] = Contact(hit.copy(y = hit.y + frameY), radius)
        }
        if (game == ArcadeGame.ABAKADA && hit.value != answer) {
            combo = 0
            lastCatch = -10_000L
            readyAt = elapsed + 600
            targets = targets.filter { it != hit }
            return RoundEvent.MISS
        }
        val consecutive = elapsed - lastCatch < 3_000
        combo = if (consecutive) combo + 1 else 1
        lastCatch = elapsed
        catches++
        val bonus = hit.golden || (game == ArcadeGame.PABITIN && combo % 3 == 0)
        score += if (bonus) 3 else 1
        readyAt = elapsed + 430
        val remaining = targets.filter { it != hit }
        if (game != ArcadeGame.PABITIN || remaining.isEmpty()) spawn() else targets = remaining
        return if (bonus) RoundEvent.BONUS else RoundEvent.HIT
    }

    private fun spawn() {
        spawnedAt = elapsed
        val lanes = listOf(.23f, .50f, .77f)
        targets = when (game) {
            ArcadeGame.PABITIN -> lanes.mapIndexed { index, x ->
                Prize(x, (if (difficulty.easy) .49f else .32f) + (index % 2) * .09f,
                    golden = catches > 0 && (index + catches) % 5 == 0, value = index.toString())
            }
            ArcadeGame.PALAYOK, ArcadeGame.CLASSIC -> listOf(
                Prize(lanes.filter { it != lastHit?.x }.random(random),
                    if (difficulty.easy) .42f + random.nextFloat() * .20f else .27f + random.nextFloat() * .44f,
                    golden = game == ArcadeGame.PALAYOK && catches % 4 == 3)
            )
            ArcadeGame.ABAKADA -> {
                val available = lesson.choices(filipino).filter { it != answer }.shuffled(random)
                answer = available.first()
                (listOf(answer) + available.drop(1).take(2)).shuffled(random)
                    .mapIndexed { index, value -> Prize(lanes[index], .58f, false, value) }
            }
        }
    }
}

internal fun intersects(start: Cursor, end: Cursor, target: Cursor, radius: Float, aspect: Float): Boolean {
    val dx = (end.x - start.x) * aspect
    val dy = end.y - start.y
    val tx = (target.x - start.x) * aspect
    val ty = target.y - start.y
    val length = dx * dx + dy * dy
    val along = if (length == 0f) 0f else ((tx * dx + ty * dy) / length).coerceIn(0f, 1f)
    return hypot(tx - along * dx, ty - along * dy) <= radius
}
