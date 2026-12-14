package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import kotlin.math.pow

enum class PortraitLook(val title: String) {
    NATURAL("Natural"),
    STUDIO("Estudio"),
    WARM("Cálido")
}

/**
 * Conservative portrait color finish. Works only inside detected face boxes and
 * only on pixels matching a broad skin-tone range. It never reshapes facial features.
 * Row-buffered processing avoids large temporary pixel arrays on low-memory phones.
 */
object PortraitEnhancementEngine {
    fun apply(source: Bitmap, faces: List<Rect>, look: PortraitLook): Bitmap {
        if (faces.isEmpty()) return source.copy(Bitmap.Config.ARGB_8888, true)

        val (lift, contrast, warmth, saturation) = when (look) {
            PortraitLook.NATURAL -> floatArrayOf(0.025f, 1.025f, 0.002f, 1.015f)
            PortraitLook.STUDIO -> floatArrayOf(0.045f, 1.055f, 0.004f, 1.025f)
            PortraitLook.WARM -> floatArrayOf(0.035f, 1.035f, 0.014f, 1.035f)
        }

        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val row = IntArray(width)
        val bounds = faces.map { face ->
            Rect(
                (face.left + face.width() * 0.08f).toInt().coerceIn(0, width),
                (face.top + face.height() * 0.08f).toInt().coerceIn(0, height),
                (face.right - face.width() * 0.08f).toInt().coerceIn(0, width),
                (face.bottom - face.height() * 0.08f).toInt().coerceIn(0, height)
            )
        }

        for (y in 0 until height) {
            source.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                if (!bounds.any { x >= it.left && x < it.right && y >= it.top && y < it.bottom }) continue

                val pixel = row[x]
                val alpha = Color.alpha(pixel)
                var r = Color.red(pixel) / 255f
                var g = Color.green(pixel) / 255f
                var b = Color.blue(pixel) / 255f

                val cb = 128f - 0.168736f * (r * 255f) -
                    0.331264f * (g * 255f) + 0.5f * (b * 255f)
                val cr = 128f + 0.5f * (r * 255f) -
                    0.418688f * (g * 255f) - 0.081312f * (b * 255f)

                // Avoid changing hair, eyes, clothing and most of the background.
                if (cb !in 68f..145f || cr !in 112f..190f) continue

                val luminance = (0.2126f * r + 0.7152f * g + 0.0722f * b)
                    .coerceIn(0f, 1f)
                val lifted = (luminance + lift * (1f - luminance).pow(2))
                    .coerceIn(0f, 1f)
                val contrasted = ((lifted - 0.5f) * contrast + 0.5f)
                    .coerceIn(0f, 1f)
                val scale = if (luminance > 0.01f) contrasted / luminance else 1f

                r = (r * scale + warmth).coerceIn(0f, 1f)
                g = (g * scale + warmth * 0.35f).coerceIn(0f, 1f)
                b = (b * scale - warmth * 0.25f).coerceIn(0f, 1f)

                val newLum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                r = (newLum + (r - newLum) * saturation).coerceIn(0f, 1f)
                g = (newLum + (g - newLum) * saturation).coerceIn(0f, 1f)
                b = (newLum + (b - newLum) * saturation).coerceIn(0f, 1f)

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
