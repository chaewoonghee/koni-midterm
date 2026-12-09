package com.koni.core

import kotlin.math.min

data class PhotoPoint(val x: Double, val y: Double)
data class PhotoRect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    init { require(listOf(left, top, right, bottom).all { it.isFinite() } && right >= left && bottom >= top) }
    val width get() = right - left
    val height get() = bottom - top
}

/** Maps pointer coordinates to the displayed (EXIF-normalized, optionally rotated) image. */
data class ImageViewport(val imageWidth: Int, val imageHeight: Int, val viewWidth: Double, val viewHeight: Double, val rotationDegrees: Int = 0) {
    init {
        require(imageWidth > 0 && imageHeight > 0 && viewWidth.isFinite() && viewHeight.isFinite() && viewWidth > 0 && viewHeight > 0)
        require(rotationDegrees in setOf(0, 90, 180, 270))
    }
    private val rotated get() = rotationDegrees == 90 || rotationDegrees == 270
    private val orientedWidth get() = if (rotated) imageHeight else imageWidth
    private val orientedHeight get() = if (rotated) imageWidth else imageHeight
    private val scale get() = min(viewWidth / orientedWidth, viewHeight / orientedHeight)
    val imageBounds: PhotoRect get() {
        val w = orientedWidth * scale
        val h = orientedHeight * scale
        return PhotoRect((viewWidth - w) / 2, (viewHeight - h) / 2, (viewWidth + w) / 2, (viewHeight + h) / 2)
    }

    fun toNormalized(point: PhotoPoint): PhotoPoint? {
        val b = imageBounds
        if (point.x < b.left || point.x > b.right || point.y < b.top || point.y > b.bottom) return null
        val x = ((point.x - b.left) / b.width).coerceIn(0.0, 1.0)
        val y = ((point.y - b.top) / b.height).coerceIn(0.0, 1.0)
        return when (rotationDegrees) {
            90 -> PhotoPoint(y, 1 - x)
            180 -> PhotoPoint(1 - x, 1 - y)
            270 -> PhotoPoint(1 - y, x)
            else -> PhotoPoint(x, y)
        }
    }

    fun toDisplay(region: SignRegion): PhotoRect {
        val points = listOf(
            PhotoPoint(region.x, region.y), PhotoPoint(region.x + region.width, region.y),
            PhotoPoint(region.x, region.y + region.height), PhotoPoint(region.x + region.width, region.y + region.height),
        ).map { p ->
            val (x, y) = when (rotationDegrees) {
                90 -> (1 - p.y) to p.x
                180 -> (1 - p.x) to (1 - p.y)
                270 -> p.y to (1 - p.x)
                else -> p.x to p.y
            }
            PhotoPoint(imageBounds.left + x * imageBounds.width, imageBounds.top + y * imageBounds.height)
        }
        return PhotoRect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    }

    fun select(start: PhotoPoint, end: PhotoPoint): SignRegion? {
        val a = toNormalized(clamp(start))!!
        val b = toNormalized(clamp(end))!!
        val left = min(a.x, b.x); val top = min(a.y, b.y)
        val width = kotlin.math.abs(a.x - b.x); val height = kotlin.math.abs(a.y - b.y)
        if (width < MIN_REGION_EDGE || height < MIN_REGION_EDGE) return null
        return SignRegion(left, top, width, height)
    }

    private fun clamp(p: PhotoPoint): PhotoPoint = PhotoPoint(p.x.coerceIn(imageBounds.left, imageBounds.right), p.y.coerceIn(imageBounds.top, imageBounds.bottom))
    companion object { const val MIN_REGION_EDGE = 0.005 }
}

/** Editing knobs are explicit and bounded, so image filters cannot corrupt the source photo. */
data class PhotoAdjustment(val rotationDegrees: Int = 0, val brightness: Float = 0f, val contrast: Float = 1f) {
    init {
        require(rotationDegrees in setOf(0, 90, 180, 270))
        require(brightness.isFinite() && brightness in -0.5f..0.5f)
        require(contrast.isFinite() && contrast in 0.5f..2f)
    }
    fun rotateClockwise() = copy(rotationDegrees = (rotationDegrees + 90) % 360)
    companion object { val DEFAULT = PhotoAdjustment() }
}

/** User-confirmed text tied to the exact temporary photo and normalized source-image region. */
data class PhotoTextRegistration(
    val id: String, val photoId: PhotoId, val region: SignRegion, val koreanText: String, val meaning: String = "",
) {
    init {
        require(id.matches(Regex("[A-Za-z0-9-]{1,80}")))
        require(koreanText.isNotBlank() && koreanText.length <= 80)
        require(meaning.length <= 300)
    }
}
