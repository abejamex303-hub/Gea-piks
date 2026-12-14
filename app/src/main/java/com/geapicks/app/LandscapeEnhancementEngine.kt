package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.pow

enum class LandscapeLook(val title: String) {
    NATURAL("Natural"),
    CANON("Canon"),
    SUNSET("Atardecer")
}

/**
 * Lightweight landscape looks. All processing is local and row-buffered.
 */
object LandscapeEnhancementEngine {
    fun apply(source: Bitmap, look: LandscapeLook = LandscapeLook.CANON): Bitmap {
        val (shadowLift, highlightProtect, contrast, saturation, warmth) = when (look) {
            LandscapeLook.NATURAL -> listOf(0.045f, 0.045f, 0.07f, 1.035f, 0.002f)
            LandscapeLook.CANON -> listOf(0.075f, 0.085f, 0.12f, 1.075f, 0.012f)
            LandscapeLook.SUNSET -> listOf(0.065f, 0.10f, 0.10f, 1.09f, 0.026f)
        }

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

                val shadow = (1f - luminance).pow(3)
                val highlight = ((luminance - 0.62f) / 0.38f).coerceIn(0f, 1f).pow(2)
                var target = luminance + shadowLift * shadow - highlightProtect * highlight

                // Gentle S-curve restores depth without washing out the frame.
                target = (target + (target - 0.5f) * contrast *
                    (1f - abs(2f * target - 1f))).coerceIn(0f, 1f)

                val scale = if (luminance > 0.012f) target / luminance else 1f
                var r = (originalR * scale).coerceIn(0f, 1f)
                var g = (originalG * scale).coerceIn(0f, 1f)
                var b = (originalB * scale).coerceIn(0f, 1f)

                val newLum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                r = (newLum + (r - newLum) * saturation).coerceIn(0f, 1f)
                g = (newLum + (g - newLum) * saturation).coerceIn(0f, 1f)
                b = (newLum + (b - newLum) * saturation).coerceIn(0f, 1f)

                val warm = highlight * warmth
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
