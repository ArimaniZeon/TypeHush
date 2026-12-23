package com.typehush.writer.domain

import kotlin.math.roundToInt

data class FocusBandMetrics(
    val activeLineIndex: Int,
    val clearStartLineIndex: Int,
    val clearEndLineIndex: Int,
    val activeLineTopPx: Float,
    val activeLineBottomPx: Float,
    val activeLineCenterYPx: Float,
    val clearBandTopPx: Float,
    val clearBandBottomPx: Float,
    val targetScrollYPx: Int
) {
    fun viewportActiveTop(topSpacerPx: Float, scrollYPx: Float): Float =
        topSpacerPx + activeLineTopPx - scrollYPx

    fun viewportActiveBottom(topSpacerPx: Float, scrollYPx: Float): Float =
        topSpacerPx + activeLineBottomPx - scrollYPx

    fun viewportClearTop(topSpacerPx: Float, scrollYPx: Float): Float =
        topSpacerPx + clearBandTopPx - scrollYPx

    fun viewportClearBottom(topSpacerPx: Float, scrollYPx: Float): Float =
        topSpacerPx + clearBandBottomPx - scrollYPx
}

/**
 * Computes scroll target and spotlight band geometry for Focus Mode:
 * - Forces the active typing line to sit at the vertical center of the editor viewport.
 * - Keeps the active line plus 1 line above and 1 line below crisp and readable.
 * - Marks all lines further above/below for progressive blur and dimming.
 */
object FocusModeCalculator {

    const val DEFAULT_SURROUNDING_CLEAR_LINES = 1

    fun computeFocusBand(
        lineTops: List<Float>,
        lineBottoms: List<Float>,
        activeLine: Int,
        topSpacerPx: Float,
        viewportHeightPx: Float,
        maxScrollPx: Int,
        surroundingClearLines: Int = DEFAULT_SURROUNDING_CLEAR_LINES
    ): FocusBandMetrics? {
        val lineCount = minOf(lineTops.size, lineBottoms.size)
        if (lineCount <= 0 || viewportHeightPx <= 0f) return null

        val clampedActive = activeLine.coerceIn(0, lineCount - 1)
        val radius = surroundingClearLines.coerceAtLeast(0)
        val clearStart = (clampedActive - radius).coerceAtLeast(0)
        val clearEnd = (clampedActive + radius).coerceAtMost(lineCount - 1)

        val activeTop = lineTops[clampedActive]
        val activeBottom = lineBottoms[clampedActive]
        val activeCenter = (activeTop + activeBottom) / 2f

        val clearTop = lineTops[clearStart]
        val clearBottom = lineBottoms[clearEnd]

        val rawTargetScroll = topSpacerPx + activeCenter - (viewportHeightPx / 2f)
        val clampedTargetScroll = rawTargetScroll
            .roundToInt()
            .coerceIn(0, maxScrollPx.coerceAtLeast(0))

        return FocusBandMetrics(
            activeLineIndex = clampedActive,
            clearStartLineIndex = clearStart,
            clearEndLineIndex = clearEnd,
            activeLineTopPx = activeTop,
            activeLineBottomPx = activeBottom,
            activeLineCenterYPx = activeCenter,
            clearBandTopPx = clearTop,
            clearBandBottomPx = clearBottom,
            targetScrollYPx = clampedTargetScroll
        )
    }

    /**
     * Computes normalized [0f..1f] vertical gradient stops for an offscreen DstIn mask
     * that keeps [clearTopInViewport..clearBottomInViewport] at full opacity (1f)
     * and smoothly feathers into [outerAlpha] outside the clear focus band.
     */
    fun computeMaskStops(
        viewportHeightPx: Float,
        clearTopInViewport: Float,
        clearBottomInViewport: Float,
        featherPx: Float,
        outerAlpha: Float
    ): List<Pair<Float, Float>> {
        if (viewportHeightPx <= 0f) return listOf(0f to 1f, 1f to 1f)
        val safeOuter = outerAlpha.coerceIn(0f, 1f)
        val safeFeather = featherPx.coerceAtLeast(1f)

        val topFadeStart = ((clearTopInViewport - safeFeather) / viewportHeightPx).coerceIn(0f, 1f)
        val topClearStart = (clearTopInViewport / viewportHeightPx).coerceIn(topFadeStart, 1f)
        val bottomClearEnd = (clearBottomInViewport / viewportHeightPx).coerceIn(topClearStart, 1f)
        val bottomFadeEnd = ((clearBottomInViewport + safeFeather) / viewportHeightPx).coerceIn(bottomClearEnd, 1f)

        return listOf(
            0f to safeOuter,
            topFadeStart to safeOuter,
            topClearStart to 1f,
            bottomClearEnd to 1f,
            bottomFadeEnd to safeOuter,
            1f to safeOuter
        )
    }
}
