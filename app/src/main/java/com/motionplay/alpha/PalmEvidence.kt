package com.motionplay.alpha

internal data class PalmEvidence(val hand: Hand, val visibility: Float, val presence: Float?) {
    fun reliable(minimumVisibility: Float): Boolean =
        visibility >= minimumVisibility && (presence == null || presence >= .55f) &&
            hand.x in 0f..1f && hand.y in 0f..1f
}

internal fun confirmedPalm(
    points: List<PalmEvidence?>,
    shoulder: PalmEvidence?,
    elbow: PalmEvidence?
): Hand? {
    if (shoulder?.reliable(.55f) != true && elbow?.reliable(.55f) != true) return null
    val visible = points.map { it?.takeIf { evidence -> evidence.reliable(.55f) } }
    if (visible.count { it != null } < 2 || visible.none { (it?.visibility ?: 0f) >= .70f }) return null
    return palmCenter(visible[0]?.hand, visible[1]?.hand, visible[2]?.hand, visible[3]?.hand)
}
