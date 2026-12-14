package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.pow

enum class NightLook(val title: String) {
    NATURAL("Natural"),
    NIGHT("Nocturna"),
    CITY("Urbana")
}

/**
 * Lightweight single-image low-light enhancement.
 * Uses sampled exposure analysis and row-based processing to limit memory use.
 * It does not invent detail or alter faces and runs fully on-device.
 */
object NightEnhancementEngine {
    fun apply(source: Bitmap, look: NightLook = NightLook.NATURAL): Bitmap {
        require(source.width > 0 && source.height > 0)

        val width = source.width
        val height = source.height
        val stepX = (width / 96).coerceAtLeast(1)
        val stepY = (height / 96).coerceAtLeast(1)
        var luminanceSum = 0.0
        var samples = 0

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = source.getPixel(x, y)
                val luminance = (0.2126 * Color.red(pixel) +
                    0.7152 * Color.green(pixel) +
                    0.0722 * Color.blue(pixel)) / 255.0
                luminanceSum += luminance
                samples++
                x += stepX
            }
            y += stepY
        }

        val average = if (samples == 0) 0.5 else luminanceSum / samples
        val exposureLift = when (look) {
            NightLook.NATURAL -> 0.72
            NightLook.NIGHT -> 0.92
            NightLook.CITY -> 0.78
        }
        val gamma = (1.0 - (0.48 - average).coerceAtLeast(0.0) * exposureLift)
            .coerceIn(0.58, 0.96)
        val shadowStrength = when (look) {
            NightLook.NATURAL -> 0.16
            NightLook.NIGHT -> 0.25
            NightLook.CITY -> 0.12
        }
        val saturation = when (look) {
            NightLook.NATURAL -> 1.02
            NightLook.NIGHT -> 0.96
            NightLook.CITY -> 1.08
        }

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val inputRow = IntArray(width)
        val outputRow = IntArray(width)

        for (row in 0 until height) {
            source.getPixels(inputRow, 0, width, 0, row, width, 1)
            for (column in 0 until width) {
                val pixel = inputRow[column]
                val r = Color.red(pixel) / 255.0
                val g = Color.green(pixel) / 255.0
                val b = Color.blue(pixel) / 255.0
                val luma = 0.2126 * r + 0.7152 * g + 0.0722 * b

                val gammaMapped = luma.pow(gamma)
                val shadowMask = ((0.62 - luma) / 0.62).coerceIn(0.0, 1.0)
                val lifted = (gammaMapped + shadowMask * shadowStrength *
                    (1.0 - gammaMapped)).coerceIn(0.0, 1.0)
                val scale = if (luma > 0.0001) lifted / luma else 1.0
                val saturationFactor = 1.0 + (saturation - 1.0) * shadowMask
                val nr = (lifted + (r * scale - lifted) * saturationFactor)
                    .coerceIn(0.0, 1.0)
                val ng = (lifted + (g * scale - lifted) * saturationFactor)
                    .coerceIn(0.0, 1.0)
                val nb = (lifted + (b * scale - lifted) * saturationFactor)
                    .coerceIn(0.0, 1.0)

                outputRow[column] = Color.argb(
                    Color.alpha(pixel),
                    (nr * 255.0).toInt().coerceIn(0, 255),
                    (ng * 255.0).toInt().coerceIn(0, 255),
                    (nb * 255.0).toInt().coerceIn(0, 255)
                )
            }
            output.setPixels(outputRow, 0, width, 0, row, width, 1)
        }
        return output
    }
}
