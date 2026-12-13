package com.mirac.zikirmatik.ui

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

data class TickerSlice(
    val text: String,
    val leadOffsetPx: Float
)

sealed interface RingTextPlan {
    data object Empty : RingTextPlan

    data class SingleArc(
        val text: String,
        val textSizePx: Float,
        val radiusPx: Float
    ) : RingTextPlan

    data class DoubleArc(
        val outerText: String,
        val innerText: String,
        val textSizePx: Float,
        val outerRadiusPx: Float,
        val innerRadiusPx: Float
    ) : RingTextPlan

    data class CircularTicker(
        val tokens: List<String>,
        val tokenWidths: FloatArray,
        val textSizePx: Float,
        val radiusPx: Float
    ) : RingTextPlan
}

object CurvedRingTextHelper {

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalizeRingText(raw: String): String {
        return raw.replace(WHITESPACE_REGEX, " ").trim()
    }

    /**
     * Tokenizes [text] into UTF-16 safe character units so surrogate pairs (e.g. emojis)
     * are never split in half.
     */
    fun tokenizeCodePoints(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val result = ArrayList<String>(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (Character.isHighSurrogate(ch) && i + 1 < text.length && Character.isLowSurrogate(text[i + 1])) {
                result.add(text.substring(i, i + 2))
                i += 2
            } else {
                result.add(ch.toString())
                i += 1
            }
        }
        return result
    }

    /**
     * Splits a long text into two balanced halves at the space closest to the middle.
     */
    fun splitIntoTwoRings(text: String): Pair<String, String> {
        val clean = normalizeRingText(text)
        if (clean.length <= 1) return clean to ""
        val mid = clean.length / 2
        val minBound = (clean.length * 0.25f).toInt()
        val maxBound = (clean.length * 0.75f).toInt()

        var bestSpace = -1
        var bestDist = Int.MAX_VALUE
        for (i in minBound..maxBound) {
            if (i in clean.indices && clean[i] == ' ') {
                val dist = kotlin.math.abs(i - mid)
                if (dist < bestDist) {
                    bestDist = dist
                    bestSpace = i
                }
            }
        }

        return if (bestSpace > 0 && bestSpace < clean.length - 1) {
            clean.substring(0, bestSpace).trim() to clean.substring(bestSpace + 1).trim()
        } else {
            val tokens = tokenizeCodePoints(clean)
            val halfTokens = (tokens.size / 2).coerceAtLeast(1)
            val first = tokens.subList(0, halfTokens).joinToString("")
            val second = tokens.subList(halfTokens, tokens.size).joinToString("")
            first to second
        }
    }

    /**
     * Computes a continuous, sub-pixel smooth visible window of [tokens] without ever producing
     * a negative hOffset or overflowing [maxVisiblePx].
     */
    fun computeTickerSlice(
        tokens: List<String>,
        tokenWidths: FloatArray,
        scrollPx: Float,
        maxVisiblePx: Float
    ): TickerSlice {
        if (tokens.isEmpty() || tokenWidths.isEmpty() || maxVisiblePx <= 0f) {
            return TickerSlice("", 0f)
        }
        val n = minOf(tokens.size, tokenWidths.size)
        var cycleWidth = 0f
        for (i in 0 until n) {
            cycleWidth += tokenWidths[i].coerceAtLeast(0f)
        }
        if (cycleWidth <= 0.5f) {
            return TickerSlice("", 0f)
        }

        val pos = ((scrollPx % cycleWidth) + cycleWidth) % cycleWidth

        val startIdx: Int
        val leadOffset: Float
        if (pos <= 0.001f) {
            startIdx = 0
            leadOffset = 0f
        } else {
            var cum = 0f
            var foundIdx = 0
            var foundLead = 0f
            for (k in 0 until n) {
                val nextCum = cum + tokenWidths[k].coerceAtLeast(0f)
                if (pos <= nextCum) {
                    foundIdx = (k + 1) % n
                    foundLead = (nextCum - pos).coerceAtLeast(0f)
                    break
                }
                cum = nextCum
            }
            startIdx = foundIdx
            leadOffset = foundLead
        }

        val sb = StringBuilder()
        var usedWidth = leadOffset
        var count = 0
        // Cap token count to avoid infinite loop if zero-width combining chars exist
        val maxTokens = n * 2
        while (count < maxTokens) {
            val idx = (startIdx + count) % n
            val w = tokenWidths[idx].coerceAtLeast(0f)
            if (usedWidth + w > maxVisiblePx) {
                break
            }
            sb.append(tokens[idx])
            usedWidth += w
            count++
        }

        return TickerSlice(
            text = sb.toString(),
            leadOffsetPx = leadOffset
        )
    }

    /**
     * Precomputes glyph measurements and layout geometry outside the Canvas draw loop so
     * 120Hz frame rendering performs zero Regex, tokenization, or measureText calls.
     */
    fun prepareRingTextPlan(
        rawText: String,
        outerRingInnerRadiusPx: Float,
        preferredTextSizePx: Float,
        minSingleRingTextSizePx: Float,
        minDoubleRingTextSizePx: Float,
        measurePaint: Paint
    ): RingTextPlan {
        val clean = normalizeRingText(rawText)
        if (clean.isEmpty() || outerRingInnerRadiusPx <= 20f) return RingTextPlan.Empty

        measurePaint.isAntiAlias = true
        measurePaint.isSubpixelText = true
        measurePaint.textAlign = Paint.Align.LEFT
        measurePaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val outerGapPx = preferredTextSizePx * 0.45f

        // 1. Check if text fits on a single curved inner ring
        measurePaint.textSize = preferredTextSizePx
        val ascent1Pref = kotlin.math.abs(measurePaint.fontMetrics.ascent)
        val radius1Pref = (outerRingInnerRadiusPx - outerGapPx - ascent1Pref).coerceAtLeast(20f)
        val circum1Pref = (2.0 * Math.PI * radius1Pref).toFloat()
        val maxSingleArcPref = circum1Pref * 0.90f
        val widthAtPref = measurePaint.measureText(clean)

        if (widthAtPref <= maxSingleArcPref) {
            return RingTextPlan.SingleArc(
                text = clean,
                textSizePx = preferredTextSizePx,
                radiusPx = radius1Pref
            )
        }

        // Try scaling down smoothly toward minSingleRingTextSizePx for single ring
        val estScale = (maxSingleArcPref / widthAtPref).coerceIn(0f, 1f)
        val candidateSingleSize = preferredTextSizePx * estScale
        if (candidateSingleSize >= minSingleRingTextSizePx) {
            measurePaint.textSize = candidateSingleSize
            val ascentScaled = kotlin.math.abs(measurePaint.fontMetrics.ascent)
            val radiusScaled = (outerRingInnerRadiusPx - outerGapPx - ascentScaled).coerceAtLeast(20f)
            val circumScaled = (2.0 * Math.PI * radiusScaled).toFloat()
            val maxArcScaled = circumScaled * 0.91f
            val measuredScaled = measurePaint.measureText(clean)
            if (measuredScaled <= maxArcScaled) {
                return RingTextPlan.SingleArc(
                    text = clean,
                    textSizePx = candidateSingleSize,
                    radiusPx = radiusScaled
                )
            }
        }

        // 2. Try 2 concentric curved inner rings before falling back to continuous circular ticker
        val (part1, part2) = splitIntoTwoRings(clean)
        if (part2.isNotEmpty()) {
            measurePaint.textSize = minSingleRingTextSizePx
            val fm = measurePaint.fontMetrics
            val ascent = kotlin.math.abs(fm.ascent)
            val lineStep = ascent + fm.descent + (minSingleRingTextSizePx * 0.22f)
            val rOuter = (outerRingInnerRadiusPx - outerGapPx - ascent).coerceAtLeast(30f)
            val rInner = (rOuter - lineStep).coerceAtLeast(20f)

            val maxInnerArc = (2.0 * Math.PI * rInner).toFloat() * 0.90f
            val maxPartWidth = maxOf(measurePaint.measureText(part1), measurePaint.measureText(part2))

            if (maxPartWidth <= maxInnerArc || (minSingleRingTextSizePx * (maxInnerArc / maxPartWidth)) >= minDoubleRingTextSizePx) {
                val chosenSize = if (maxPartWidth <= maxInnerArc) {
                    minSingleRingTextSizePx
                } else {
                    (minSingleRingTextSizePx * (maxInnerArc / maxPartWidth)).coerceAtLeast(minDoubleRingTextSizePx)
                }
                measurePaint.textSize = chosenSize
                val fm2 = measurePaint.fontMetrics
                val asc2 = kotlin.math.abs(fm2.ascent)
                val step2 = asc2 + fm2.descent + (chosenSize * 0.22f)
                val finalROuter = (outerRingInnerRadiusPx - outerGapPx - asc2).coerceAtLeast(30f)
                val finalRInner = (finalROuter - step2).coerceAtLeast(20f)

                return RingTextPlan.DoubleArc(
                    outerText = part1,
                    innerText = part2,
                    textSizePx = chosenSize,
                    outerRadiusPx = finalROuter,
                    innerRadiusPx = finalRInner
                )
            }
        }

        // 3. Ultra-long text (> ~180 chars): pre-tokenize & pre-measure for smooth continuous circular flow
        measurePaint.textSize = minSingleRingTextSizePx
        val ascTicker = kotlin.math.abs(measurePaint.fontMetrics.ascent)
        val rTicker = (outerRingInnerRadiusPx - outerGapPx - ascTicker).coerceAtLeast(24f)
        val loopString = "$clean   ✦   "
        val tokens = tokenizeCodePoints(loopString)
        val widths = FloatArray(tokens.size) { idx -> measurePaint.measureText(tokens[idx]) }

        return RingTextPlan.CircularTicker(
            tokens = tokens,
            tokenWidths = widths,
            textSizePx = minSingleRingTextSizePx,
            radiusPx = rTicker
        )
    }
}

/**
 * Draws a precomputed [RingTextPlan] inside the counter ring with zero per-frame
 * regex/tokenization/state-mutation overhead.
 */
fun DrawScope.drawPreparedRingTextPlan(
    plan: RingTextPlan,
    textColor: Color,
    scrollOffsetPx: Float,
    paint: Paint,
    path: Path,
    oval: RectF
) {
    if (plan is RingTextPlan.Empty) return

    val cx = size.width / 2f
    val cy = size.height / 2f

    paint.isAntiAlias = true
    paint.isSubpixelText = true
    paint.color = textColor.toArgb()
    paint.textAlign = Paint.Align.LEFT
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

    when (plan) {
        RingTextPlan.Empty -> Unit
        is RingTextPlan.SingleArc -> {
            paint.textSize = plan.textSizePx
            drawCenteredArcText(
                text = plan.text,
                cx = cx,
                cy = cy,
                radiusPx = plan.radiusPx,
                paint = paint,
                path = path,
                oval = oval
            )
        }
        is RingTextPlan.DoubleArc -> {
            paint.textSize = plan.textSizePx
            drawCenteredArcText(
                text = plan.outerText,
                cx = cx,
                cy = cy,
                radiusPx = plan.outerRadiusPx,
                paint = paint,
                path = path,
                oval = oval
            )
            drawCenteredArcText(
                text = plan.innerText,
                cx = cx,
                cy = cy,
                radiusPx = plan.innerRadiusPx,
                paint = paint,
                path = path,
                oval = oval
            )
        }
        is RingTextPlan.CircularTicker -> {
            paint.textSize = plan.textSizePx
            val circumTicker = (2.0 * Math.PI * plan.radiusPx).toFloat()
            val sweepDeg = 338f
            val arcLenPx = circumTicker * (sweepDeg / 360f)
            val padPx = 4f
            val maxVisiblePx = (arcLenPx - padPx * 2f).coerceAtLeast(10f)

            val slice = CurvedRingTextHelper.computeTickerSlice(
                tokens = plan.tokens,
                tokenWidths = plan.tokenWidths,
                scrollPx = scrollOffsetPx,
                maxVisiblePx = maxVisiblePx
            )
            if (slice.text.isNotEmpty()) {
                oval.set(cx - plan.radiusPx, cy - plan.radiusPx, cx + plan.radiusPx, cy + plan.radiusPx)
                path.reset()
                path.addArc(oval, 101f, sweepDeg)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawTextOnPath(
                        slice.text,
                        path,
                        padPx + slice.leadOffsetPx,
                        0f,
                        paint
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCenteredArcText(
    text: String,
    cx: Float,
    cy: Float,
    radiusPx: Float,
    paint: Paint,
    path: Path,
    oval: RectF
) {
    val circumference = (2.0 * Math.PI * radiusPx).toFloat()
    if (circumference <= 1f) return
    val textWidth = paint.measureText(text).coerceAtMost(circumference * 0.96f)
    val textSweepDeg = (textWidth / circumference) * 360f

    // Start the path 3 degrees earlier and offset by 3 degrees in pixels so glyph edges never hit contour start
    val guardDeg = 3f
    val guardPx = circumference * (guardDeg / 360f)
    val startAngle = 270f - (textSweepDeg / 2f) - guardDeg
    val pathSweep = (textSweepDeg + guardDeg * 3f).coerceAtMost(359.5f)

    oval.set(cx - radiusPx, cy - radiusPx, cx + radiusPx, cy + radiusPx)
    path.reset()
    path.addArc(oval, startAngle, pathSweep)

    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawTextOnPath(text, path, guardPx, 0f, paint)
    }
}
