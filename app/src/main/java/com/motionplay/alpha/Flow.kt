package com.motionplay.alpha
import kotlin.math.*

data class Hand(val x: Float, val y: Float, val side: Int = 0, val linkedFrom: Long? = null)

internal fun distinctSwipeHands(hands: List<Hand>, seeds: List<Hand>, aspect: Float): List<Hand> {
    if (hands.size != 2 || seeds.size != 2) return hands
    fun distance(a: Hand, b: Hand) = hypot((a.x - b.x) * aspect, a.y - b.y)
    if (distance(hands[0], hands[1]) >= .12f || distance(seeds[0], seeds[1]) < .24f) return hands
    return listOf(hands.minBy { hand -> distance(hand, seeds.first { it.side == hand.side }) })
}

internal fun palmCenter(wrist: Hand?, pinky: Hand?, index: Hand?, thumb: Hand?): Hand? {
    if (pinky != null && index != null) {
        val center = Hand((pinky.x + index.x) / 2, (pinky.y + index.y) / 2, index.side)
        return if (wrist == null) center else center.copy(
            x = center.x * .8f + wrist.x * .2f,
            y = center.y * .8f + wrist.y * .2f
        )
    }
    val visible = listOfNotNull(wrist, pinky, index, thumb)
    val first = visible.firstOrNull() ?: return null
    return first.copy(
        x = visible.map { it.x }.average().toFloat(),
        y = visible.map { it.y }.average().toFloat()
    )
}
data class Gray(val w: Int, val h: Int, val pixels: ByteArray) {
    fun at(x: Int,y: Int) = pixels[y*w+x].toInt() and 255
}
// Sparse local patch optical flow: zero-mean SAD, texture and reverse consistency checks.
object Flow {
    private val grid = intArrayOf(-4, 0, 4)

    private fun match(a: Gray, b: Gray, x: Int, y: Int, s: Int): Pair<Int, Int>? {
        val r = 4
        if (x < r || y < r || x >= a.w - r || y >= a.h - r) return null
        // Keep the reference patch intact and clip candidate centers at the image edges.
        val minDx = max(-s, r - x)
        val maxDx = min(s, b.w - 1 - r - x)
        val minDy = max(-s, r - y)
        val maxDy = min(s, b.h - 1 - r - y)
        var sum=0; var sq=0
        for(j in -r..r) for(i in -r..r){ val v=a.at(x+i,y+j); sum+=v; sq+=v*v }
        val n=81
        if(sq.toFloat()/n-(sum.toFloat()/n).pow(2)<35) return null
        val reference = IntArray(25)
        val differences = IntArray(25)
        var sample = 0
        for (j in -r..r step 2) for (i in -r..r step 2) {
            reference[sample++] = a.at(x + i, y + j)
        }
        var best = Int.MAX_VALUE
        var bx = 0
        var by = 0
        for (dy in minDy..maxDy) for (dx in minDx..maxDx) {
            var delta=0
            sample = 0
            for (j in -r..r step 2) for (i in -r..r step 2) {
                val difference = b.at(x + i + dx, y + j + dy) - reference[sample]
                differences[sample++] = difference
                delta += difference
            }
            // Scale zero-mean SAD and the displacement penalty by 100 to avoid fractions.
            var cost = 0
            for (difference in differences) cost += abs(25 * difference - delta)
            cost = cost * 4 + 15 * (abs(dx) + abs(dy))
            if(cost<best){best=cost;bx=dx;by=dy}
        }
        return if (best > 20 * reference.size * 100 || abs(bx) == s || abs(by) == s) null else Pair(bx, by)
    }
    fun move(a: Gray, b: Gray, h: Hand, allowFast: Boolean = true): Hand? {
        if(a.w!=b.w || a.h!=b.h) return null
        return move(a, b, h, 10) ?: if (allowFast) move(a, b, h, 18) else null
    }

    private fun move(a: Gray, b: Gray, h: Hand, radius: Int): Hand? {
        val x=(h.x*a.w).roundToInt(); val y=(h.y*a.h).roundToInt()
        val moves=mutableListOf<Pair<Int,Int>>()
        for(oy in grid) for(ox in grid){
            // Use only the center and axial patches for the expensive recovery search.
            if (radius > 10 && ox != 0 && oy != 0) continue
            val p=match(a,b,x+ox,y+oy,radius)?:continue
            val q=match(b,a,x+ox+p.first,y+oy+p.second,radius)?:continue
            if(abs(p.first+q.first)+abs(p.second+q.second)<=3) moves.add(p)
        }
        if(moves.size<3)return null
        val dx=moves.map{it.first}.sorted()[moves.size/2]
        val dy=moves.map{it.second}.sorted()[moves.size/2]
        if (moves.count { abs(it.first - dx) + abs(it.second - dy) <= 3 } < 3) {
            return null
        }
        return h.copy(x = (h.x + dx.toFloat() / a.w).coerceIn(0f, 1f),
            y = (h.y + dy.toFloat() / a.h).coerceIn(0f, 1f))
    }
}
