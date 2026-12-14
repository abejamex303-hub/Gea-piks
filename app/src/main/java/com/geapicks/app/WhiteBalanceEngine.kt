package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color

enum class WhiteBalanceLook(val title: String) {
    AUTO("Automático"),
    WARM("Cálido"),
    COOL("Frío")
}

/**
 * Lightweight white-balance correction. AUTO estimates a restrained
 * gray-world correction from a small sample; WARM and COOL apply subtle
 * temperature shifts. Processing uses scanlines and preserves alpha.
 */
object WhiteBalanceEngine {
    fun apply(source: Bitmap, look: WhiteBalanceLook): Bitmap {
        val width = source.width
        val height = source.height
        require(width > 0 && height > 0)

        var redSum = 0.0
        var greenSum = 0.0
        var blueSum = 0.0
        var count = 0
        if (look == WhiteBalanceLook.AUTO) {
            val stepX = (width / 64).coerceAtLeast(1)
            val stepY = (height / 64).coerceAtLeast(1)
            var y = 0
            while (y < height) {
                var x = 0
                while (x < width) {
                    val p = source.getPixel(x, y)
                    redSum += Color.red(p)
                    greenSum += Color.green(p)
                    blueSum += Color.blue(p)
                    count++
                    x += stepX
                }
                y += stepY
            }
        }

        val gains = when (look) {
            WhiteBalanceLook.AUTO -> {
                val r = (redSum / count.coerceAtLeast(1)).coerceAtLeast(1.0)
                val g = (greenSum / count.coerceAtLeast(1)).coerceAtLeast(1.0)
                val b = (blueSum / count.coerceAtLeast(1)).coerceAtLeast(1.0)
                val gray = (r + g + b) / 3.0
                // Deliberately restrained to avoid aggressive color casts.
                Triple(
                    (1.0 + ((gray / r).coerceIn(0.88, 1.12) - 1.0) * 0.55).toFloat(),
                    (1.0 + ((gray / g).coerceIn(0.88, 1.12) - 1.0) * 0.55).toFloat(),
                    (1.0 + ((gray / b).coerceIn(0.88, 1.12) - 1.0) * 0.55).toFloat()
                )
            }
            WhiteBalanceLook.WARM -> Triple(1.045f, 1.005f, 0.955f)
            WhiteBalanceLook.COOL -> Triple(0.955f, 1.005f, 1.045f)
        }

        fun clamp(v: Float) = v.toInt().coerceIn(0, 255)
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val inputRow = IntArray(width)
        val outputRow = IntArray(width)
        for (y in 0 until height) {
            source.getPixels(inputRow, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                val p = inputRow[x]
                outputRow[x] = Color.argb(
                    Color.alpha(p),
                    clamp(Color.red(p) * gains.first),
                    clamp(Color.green(p) * gains.second),
                    clamp(Color.blue(p) * gains.third)
                )
            }
            output.setPixels(outputRow, 0, width, 0, y, width, 1)
        }
        return output
    }
}
