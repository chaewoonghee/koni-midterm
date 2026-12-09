package com.koni.core

import org.junit.Assert.*
import org.junit.Test

class PhotoRegionTest {
    @Test fun fitLetterboxMapsOnlyImageContentAndRoundTripsNormalizedRegion() {
        val viewport = ImageViewport(400, 200, 300.0, 300.0)
        assertEquals(PhotoRect(0.0, 75.0, 300.0, 225.0), viewport.imageBounds)
        assertNull(viewport.toNormalized(PhotoPoint(120.0, 30.0)))
        assertEquals(PhotoPoint(.2, .4), viewport.toNormalized(PhotoPoint(60.0, 135.0)))
        val region = viewport.select(PhotoPoint(60.0, 120.0), PhotoPoint(240.0, 180.0))!!
        assertEquals(.2, region.x, 1e-9)
        assertEquals(.3, region.y, 1e-9)
        assertEquals(.6, region.width, 1e-9)
        assertEquals(.4, region.height, 1e-9)
    }

    @Test fun selectionClampsToImageEdgesAndRejectsAccidentalTap() {
        val viewport = ImageViewport(100, 100, 200.0, 100.0)
        assertEquals(SignRegion(0.0, 0.0, .5, 1.0), viewport.select(PhotoPoint(-40.0, -10.0), PhotoPoint(100.0, 110.0)))
        assertNull(viewport.select(PhotoPoint(20.0, 20.0), PhotoPoint(20.2, 20.2)))
    }

    @Test fun allQuarterTurnsMapPointerBackToOriginalNormalizedCoordinates() {
        val expected = PhotoPoint(.2, .7)
        val cases = listOf(
            0 to PhotoPoint(.2, .7),
            90 to PhotoPoint(.3, .2),
            180 to PhotoPoint(.8, .3),
            270 to PhotoPoint(.7, .8),
        )
        for ((rotation, orientedPoint) in cases) {
            val width = if (rotation % 180 == 0) 100 else 50
            val height = if (rotation % 180 == 0) 50 else 100
            val viewport = ImageViewport(100, 50, width.toDouble(), height.toDouble(), rotation)
            val mapped = viewport.toNormalized(PhotoPoint(orientedPoint.x * width, orientedPoint.y * height))!!
            assertEquals("rotation $rotation x", expected.x, mapped.x, 1e-9)
            assertEquals("rotation $rotation y", expected.y, mapped.y, 1e-9)
        }
    }

    @Test fun selectedSourceRegionRendersAtCorrectLetterboxedLocationAfterEveryRotation() {
        val source = SignRegion(.2, .3, .4, .2)
        for (rotation in listOf(0, 90, 180, 270)) {
            val width = if (rotation % 180 == 0) 100 else 50
            val height = if (rotation % 180 == 0) 50 else 100
            val viewport = ImageViewport(100, 50, width.toDouble(), height.toDouble(), rotation)
            val display = viewport.toDisplay(source)
            val first = viewport.toNormalized(PhotoPoint(display.left, display.top))!!
            val last = viewport.toNormalized(PhotoPoint(display.right, display.bottom))!!
            assertTrue("rotation $rotation", first.x in source.x - 1e-9..source.x + source.width + 1e-9)
            assertTrue("rotation $rotation", last.x in source.x - 1e-9..source.x + source.width + 1e-9)
            assertTrue("rotation $rotation", first.y in source.y - 1e-9..source.y + source.height + 1e-9)
            assertTrue("rotation $rotation", last.y in source.y - 1e-9..source.y + source.height + 1e-9)
        }
    }

    @Test fun adjustmentsStayBoundedAndRotateWithoutChangingRegionCoordinates() {
        val adjustment = PhotoAdjustment.DEFAULT.rotateClockwise()
            .copy(brightness = .25f, contrast = 1.5f)
        assertEquals(90, adjustment.rotationDegrees)
        assertEquals(.25f, adjustment.brightness)
        assertEquals(1.5f, adjustment.contrast)
        assertThrows(IllegalArgumentException::class.java) { PhotoAdjustment(brightness = 2f) }
        assertThrows(IllegalArgumentException::class.java) { PhotoAdjustment(rotationDegrees = 45) }
    }
}
