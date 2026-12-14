package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Subtle scene-aware enhancement for outdoor landscapes.
 * Lifts shadow detail while gently protecting bright skies and sunset highlights.
 * Runs entirely on the device and does not use a generative model.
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
                var r = Color.red(pixel) / 255f
                var g = Color.green(pixel) / 255f
                var b = Color.blue(pixel) / 255f

                val luminance = (0.2126f * r + 0.7152f * g + 0.0722f * b)
                    .coerceIn(0f, 1f)

                // Lift dark foliage and foreground more than already bright sky.
                val shadowWeight = (1f - luminance).pow(2)
                val highlightWeight = ((luminance - 0.72f) / 0.28f).coerceIn(0f, 1f).pow(2)
                var targetLuminance = luminance +
                    0.19f * shadowWeight -
                    0.045f * highlightWeight

                // Gentle contrast and restrained color enhancement.
                targetLuminance = ((targetLuminance - 0.46f) * 1.045f + 0.46f)
                    .coerceIn(0f, 1f)
                val scale = if (luminance > 0.015f) {
                    targetLuminance / luminance
                } else {
                    1f
                }

                r = (r * scale).coerceIn(0f, 1f)
                g = (g * scale).coerceIn(0f, 1f)
                b = (b * scale).coerceIn(0f, 1f)

                val newLuminance = (0.2126f * r + 0.7152f * g + 0.0722f * b)
                val saturationBoost = 1.10f
                r = (newLuminance + (r - newLuminance) * saturationBoost).coerceIn(0f, 1f)
                g = (newLuminance + (g - newLuminance) * saturationBoost).coerceIn(0f, 1f)
                b = (newLuminance + (b - newLuminance) * saturationBoost).coerceIn(0f, 1f)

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
