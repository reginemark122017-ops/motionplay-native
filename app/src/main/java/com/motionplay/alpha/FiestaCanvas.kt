package com.motionplay.alpha

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

internal enum class Shelf { HOME, DETAILS, COUNTDOWN, ROUND, RESULTS, FAMILY, SCORES, SETTINGS, HELP, PARENT_GATE, PARENT }
internal data class ArcadeButton(val id: String, val text: String, val bounds: RectF) {
    fun contains(cursor: Cursor, margin: Float = 0f): Boolean {
        val x = cursor.x * 1000
        val y = cursor.y * 480
        return x >= bounds.left - margin && x < bounds.right + margin &&
            y >= bounds.top - margin && y < bounds.bottom + margin
    }
}

internal class FiestaCanvas {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val navy = 0xff17243d.toInt()
    val cream = 0xfffff4dc.toInt()
    val yellow = 0xffffd54f.toInt()
    val blue = 0xff2474d2.toInt()
    val red = 0xffff595e.toInt()
    val green = 0xff43b581.toInt()
    val colors = intArrayOf(red, blue, yellow, green)

    fun fill(c: Canvas, x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) {
        rect.set(x, y, x + w, y + h)
        paint.color = color
        c.drawRoundRect(rect, radius, radius, paint)
    }

    fun text(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int = cream, center: Boolean = false) {
        paint.color = color
        paint.textSize = size
        paint.typeface = typeface
        paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        c.drawText(text, x, y, paint)
    }

    fun backdrop(c: Canvas) {
        c.drawColor(navy)
        for (i in 0..20) {
            val x = i * 50f
            triangle(c, x, 0f, 44f, 26f + (i % 2) * 9f, colors[i % colors.size])
        }
    }

    private fun triangle(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        path.rewind()
        path.moveTo(x, y)
        path.lineTo(x + w, y)
        path.lineTo(x + w / 2, y + h)
        path.close()
        paint.color = color
        c.drawPath(path, paint)
    }

    fun button(c: Canvas, item: ArcadeButton, progress: Float) {
        val b = item.bounds
        fill(c, b.left, b.top, b.width(), b.height(), 12f, if (progress > 0f) blue else 0xff324560.toInt())
        if (progress > 0f) fill(c, b.left + 5, b.bottom - 8, (b.width() - 10) * progress, 4f, 2f, yellow)
        text(c, item.text, b.centerX(), b.centerY() + 7, 20f, center = true)
    }

    fun card(c: Canvas, b: RectF, game: ArcadeGame, description: String, badge: String, progress: Float) {
        fill(c, b.left, b.top, b.width(), b.height(), 17f, cream)
        fill(c, b.left + 5, b.top + 5, b.width() - 10, 81f, 13f, colors[game.ordinal])
        icon(c, game, b.centerX(), b.top + 44, false, "A", 22f)
        text(c, game.title, b.left + 12, b.top + 116, 21f, navy)
        text(c, badge, b.left + 12, b.top + 147, 16f, navy)
        text(c, description, b.left + 12, b.top + 177, 16f, navy)
        if (progress > 0f) fill(c, b.left + 8, b.bottom - 10, (b.width() - 16) * progress, 5f, 3f, blue)
    }

    fun icon(c: Canvas, game: ArcadeGame, x: Float, y: Float, gold: Boolean, symbol: String, size: Float, tint: Int = red) {
        when (game) {
            ArcadeGame.PABITIN -> {
                fill(c, x - size, y - size * .65f, size * 2, size * 1.5f, size / 4, if (gold) yellow else green)
                fill(c, x - size / 5, y - size * .67f, size * .4f, size * 1.5f, 1f, cream)
                text(c, if (gold) "★" else symbol, x, y - size * .65f, size * .75f, cream, true)
            }
            ArcadeGame.PALAYOK -> {
                fill(c, x - size * .7f, y - size, size * 1.4f, size * .45f, 4f, if (gold) cream else 0xfff0a47f.toInt())
                fill(c, x - size, y - size * .65f, size * 2, size * 1.45f, size * .6f, if (gold) yellow else 0xffa44637.toInt())
                fill(c, x - size * .8f, y - size * .13f, size * 1.6f, size * .16f, 2f, if (gold) red else 0xfff0a47f.toInt())
            }
            ArcadeGame.ABAKADA, ArcadeGame.CLASSIC -> {
                fill(c, x - size, y - size * 1.13f, size * 2, size * 2.16f, size, tint)
                triangle(c, x - size * .15f, y + size * .9f, size * .30f, size * .3f, tint)
                if (game == ArcadeGame.ABAKADA) text(c, symbol, x, y + size * .34f, size * .9f, navy, true)
            }
        }
    }

    fun field(c: Canvas, round: ArcadeRound, lane: Int? = null) {
        val span = if (lane == null) 1000f else 500f
        val start = if (lane == null) 0f else lane * span
        if (round.game == ArcadeGame.PABITIN) {
            val y = (if (round.difficulty.easy) .49f else .32f) * 480 + round.frameY * 480 - 52
            fill(c, start + span * .12f, y, span * .76f, 12f, 6f, 0xffb98545.toInt())
            round.targets.forEach {
                val targetY = (it.y + round.frameY) * 480
                fill(c, start + it.x * span - 2, y + 10, 4f, (targetY - y - 22).coerceAtLeast(1f), 2f, cream)
            }
        }
        for (target in round.targets) {
            val lesson = round.lesson
            val symbol = when (round.game) {
                ArcadeGame.ABAKADA -> if (lesson == Lesson.COLORS) "" else lesson.symbol(target.value)
                ArcadeGame.PABITIN -> if (target.value == "1") "◆" else "✿"
                else -> ""
            }
            val tint = if (lesson == Lesson.COLORS && round.game == ArcadeGame.ABAKADA) colors[target.value.toInt()] else {
                if (round.game == ArcadeGame.ABAKADA) yellow else red
            }
            val x = start + target.x * span
            val y = (target.y + round.frameY) * 480
            if (round.game == ArcadeGame.PALAYOK) fill(c, x - 4, y - 65, 8f, 36f, 4f, 0xffb98545.toInt())
            icon(c, round.game, x, y, target.golden, symbol, round.radius * 410, tint)
        }
    }

    fun burst(c: Canvas, at: Prize, elapsed: Long, count: Int) {
        if (elapsed !in 0..420) return
        val distance = elapsed * .21f
        for (index in 0 until count) {
            val angle = index * 6.283f / count
            fill(c, at.x * 1000 + cos(angle) * distance, at.y * 480 + sin(angle) * distance,
                7f, 7f, 2f, colors[index % colors.size])
        }
    }
}
