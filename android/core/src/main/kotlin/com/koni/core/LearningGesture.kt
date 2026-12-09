package com.koni.core

import kotlin.math.abs

object LearningGesture {
    fun rating(dxDp: Float, dyDp: Float, layout: RatingLayout): Rating? {
        if (!dxDp.isFinite() || !dyDp.isFinite() || abs(dxDp) < 72f || abs(dxDp) < 1.4f * abs(dyDp)) return null
        val known = (dxDp > 0) == (layout == RatingLayout.REVIEW_LEFT)
        return if (known) Rating.KNOWN else Rating.REVIEW_AGAIN
    }
}
