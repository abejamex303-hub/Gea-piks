package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.pow

/**
 * Canon-inspired landscape color grade.
 * Uses a restrained S-curve, highlight roll-off, shadow recovery and subtle
 * warm-highlight/cool-shadow grading without inventing image detail.
 * Fully offline and row-buffered for low-memory devices.
 */
object LandscapeEnhancementEngine {
    fun apply(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val row = IntArray(width)

        for (y in 0 until height) {
            source.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                val pixel = row[x]
                val alpha = Color.alpha(pixel)
                val originalR = Color.red(pixel) / 255f
                val originalG = Color.green(pixel) / 255f
                val originalB = Color.blue(pixel) / 255f

                val luminance = (0.2126f * originalR +
                    0.7152f * originalG + 0.0722f * originalB).coerceIn(0f, 1f)

                // Recover only deep shadows; roll off bright sky and sunset highlights.
                val shadow = (1f - luminance).pow(3)
                val highlight = ((luminance - 0.62f) / 0.38f).coerceIn(0f, 1f).pow(2)
                var target = luminance + 0.075f * shadow - 0.085f * highlight

                // A gentle S-curve restores depth instead of flattening the image.
                target = (target + (target - 0.5f) * 0.12f *
                    (1f - kotlin.math.abs(2f * target - 1f))).coerceIn(0f, 1f)

                val scale = if (luminance > 0.012f) target / luminance else 1f
                var r = (originalR * scale).coerceIn(0f, 1f)
                var g = (originalG * scale).coerceIn(0f, 1f)
                var b = (originalB * scale).coerceIn(0f, 1f)

                val newLum = (0.2126f * r + 0.7152f * g + 0.0722f * b)
                // Mild color richness, avoiding the artificial oversaturated look.
                val saturation = 1.075f
                r = (newLum + (r - newLum) * saturation).coerceIn(0f, 1f)
                g = (newLum + (g - newLum) * saturation).coerceIn(0f, 1f)
                b = (newLum + (b - newLum) * saturation).coerceIn(0f, 1f)

                // Very subtle cinematic color separation: warm highlights, neutral shadows.
                val warm = highlight * 0.012f
                val cool = shadow * 0.006f
                r = (r + warm - cool * 0.35f).coerceIn(0f, 1f)
                g = (g + warm * 0.18f).coerceIn(0f, 1f)
                b = (b - warm * 0.65f + cool).coerceIn(0f, 1f)

                row[x] = Color.argb(
                    alpha,
                    (r * 255f).toInt().coerceIn(0, 255),
                    (g * 255f).toInt().coerceIn(0, 255),
                    (b * 255f).toInt().coerceIn(0, 255)
                )
            }
            output.setPixels(row, 0, width, 0, y, width, 1)
        }
        return output
    }
}
