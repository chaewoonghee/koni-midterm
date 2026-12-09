package com.koni.core

import org.junit.Assert.*
import org.junit.Test

class LearningGestureTest {
    @Test fun horizontalThresholdAndDominanceExcludeScrollingAndSmallMotion() {
        assertNull(LearningGesture.rating(71f, 0f, RatingLayout.REVIEW_LEFT))
        assertNull(LearningGesture.rating(80f, 70f, RatingLayout.REVIEW_LEFT))
        assertNull(LearningGesture.rating(0f, 300f, RatingLayout.REVIEW_LEFT))
        assertEquals(Rating.KNOWN, LearningGesture.rating(72f, 0f, RatingLayout.REVIEW_LEFT))
        assertEquals(Rating.REVIEW_AGAIN, LearningGesture.rating(-72f, 0f, RatingLayout.REVIEW_LEFT))
    }
    @Test fun reversedLayoutChangesOnlyDirectionMapping() {
        assertEquals(Rating.REVIEW_AGAIN, LearningGesture.rating(90f, 20f, RatingLayout.KNOWN_LEFT))
        assertEquals(Rating.KNOWN, LearningGesture.rating(-90f, 20f, RatingLayout.KNOWN_LEFT))
        assertNull(LearningGesture.rating(Float.NaN, 0f, RatingLayout.REVIEW_LEFT))
        assertNull(LearningGesture.rating(Float.POSITIVE_INFINITY, 0f, RatingLayout.REVIEW_LEFT))
    }
}
