package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.pow

/**
 * Professional local finishing controls. Uses three scanline buffers to keep
 * temporary memory bounded on entry-level Android devices.
 */
object ProfessionalAdjustmentEngine {
    fun apply(
        source: Bitmap,
        exposure: Float,
        shadows: Float,
        highlights: Float,
        contrast: Float,
        vibrance: Float,
        temperature: Float,
        vignette: Float,
        clarity: Float
    ): Bitmap {
        val width = source.width
        val height = source.height
        require(width > 0 && height > 0)

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val previous = IntArray(width)
        val current = IntArray(width)
        val next = IntArray(width)
        val out = IntArray(width)

        fun load(row: Int, target: IntArray) {
            source.getPixels(target, 0, width, 0, row.coerceIn(0, height - 1), width, 1)
        }
        fun clamp(value: Float) = value.coerceIn(0f, 1f)
        load(0, current)
        load(if (height > 1) 1 else 0, next)

        val exposureGain = 2.0.pow(exposure.toDouble()).toFloat()
        val centerX = (width - 1) / 2f
        val centerY = (height - 1) / 2f
        val maxDistance = (centerX * centerX + centerY * centerY).coerceAtLeast(1f)

        for (y in 0 until height) {
            if (y > 0) {
                System.arraycopy(current, 0, previous, 0, width)
                System.arraycopy(next, 0, current, 0, width)
                load((y + 1).coerceAtMost(height - 1), next)
            } else {
                System.arraycopy(current, 0, previous, 0, width)
            }

            for (x in 0 until width) {
                val p = current[x]
                val originalR = Color.red(p) / 255f
                val originalG = Color.green(p) / 255f
                val originalB = Color.blue(p) / 255f
                val luma = (0.2126f * originalR + 0.7152f * originalG + 0.0722f * originalB)
                    .coerceIn(0f, 1f)

                val shadowMask = (1f - luma).pow(2)
                val highlightMask = luma.pow(2)
                var target = (luma * exposureGain).coerceIn(0f, 1f)
                target = (target + shadows * shadowMask * (1f - target)).coerceIn(0f, 1f)
                target = (target - highlights * highlightMask * target * 0.72f).coerceIn(0f, 1f)
                target = ((target - 0.5f) * contrast + 0.5f).coerceIn(0f, 1f)

                val scale = if (luma > 0.0005f) target / luma else 1f
                var r = (originalR * scale).coerceIn(0f, 1f)
                var g = (originalG * scale).coerceIn(0f, 1f)
                var b = (originalB * scale).coerceIn(0f, 1f)

                val gray = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val chroma = maxOf(abs(r - gray), abs(g - gray), abs(b - gray))
                val vibranceBoost = 1f + (vibrance - 1f) * (1f - chroma).coerceIn(0f, 1f)
                r = (gray + (r - gray) * vibranceBoost + temperature * 0.12f).coerceIn(0f, 1f)
                g = (gray + (g - gray) * vibranceBoost).coerceIn(0f, 1f)
                b = (gray + (b - gray) * vibranceBoost - temperature * 0.12f).coerceIn(0f, 1f)

                if (clarity > 0f && x > 0 && x < width - 1) {
                    val left = current[x - 1]
                    val right = current[x + 1]
                    val up = previous[x]
                    val down = next[x]
                    fun lum(v: Int) = (0.2126f * Color.red(v) +
                        0.7152f * Color.green(v) + 0.0722f * Color.blue(v)) / 255f
                    val local = (lum(left) + lum(right) + lum(up) + lum(down)) * 0.25f
                    val detail = (luma - local) * clarity * 0.55f
                    r = (r + detail).coerceIn(0f, 1f)
                    g = (g + detail).coerceIn(0f, 1f)
                    b = (b + detail).coerceIn(0f, 1f)
                }

                if (vignette > 0f) {
                    val dx = (x - centerX) / (centerX.coerceAtLeast(1f))
                    val dy = (y - centerY) / (centerY.coerceAtLeast(1f))
                    val distance = ((dx * dx + dy * dy) / 2f).coerceIn(0f, 1f)
                    val factor = (1f - vignette * distance.pow(1.35f)).coerceIn(0f, 1f)
                    r *= factor
                    g *= factor
                    b *= factor
                }

                out[x] = Color.argb(
                    Color.alpha(p),
                    (clamp(r) * 255f).toInt(),
                    (clamp(g) * 255f).toInt(),
                    (clamp(b) * 255f).toInt()
                )
            }
            output.setPixels(out, 0, width, 0, y, width, 1)
        }
        return output
    }
}
