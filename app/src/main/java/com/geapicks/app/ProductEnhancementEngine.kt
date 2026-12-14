package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.pow

enum class ProductLook(val title: String) {
    CATALOG("Catálogo"),
    ECOMMERCE("Tienda"),
    WARM("Cálido")
}

/**
 * Product-photo finishing that prioritizes color accuracy and restrained contrast.
 * It does not reshape objects or synthesize missing detail.
 */
object ProductEnhancementEngine {
    fun apply(source: Bitmap, look: ProductLook): Bitmap {
        val (contrast, saturation, brightness, warmth) = when (look) {
            ProductLook.CATALOG -> floatArrayOf(1.045f, 1.025f, 0.008f, 0.0f)
            ProductLook.ECOMMERCE -> floatArrayOf(1.065f, 1.015f, 0.012f, 0.0f)
            ProductLook.WARM -> floatArrayOf(1.035f, 1.045f, 0.006f, 0.009f)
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
                var r = Color.red(pixel) / 255f
                var g = Color.green(pixel) / 255f
                var b = Color.blue(pixel) / 255f
                val luminance = (0.2126f * r + 0.7152f * g + 0.0722f * b)
                    .coerceIn(0f, 1f)

                // Mild S-curve, preserving midtone product colors.
                val curved = (luminance - 0.5f) * contrast + 0.5f
                val target = (curved + brightness).coerceIn(0f, 1f)
                val scale = if (luminance > 0.012f) target / luminance else 1f
                r = (r * scale).coerceIn(0f, 1f)
                g = (g * scale).coerceIn(0f, 1f)
                b = (b * scale).coerceIn(0f, 1f)

                val newLum = 0.2126f * r + 0.7152f * g + 0.0722f * b
                r = (newLum + (r - newLum) * saturation + warmth).coerceIn(0f, 1f)
                g = (newLum + (g - newLum) * saturation + warmth * 0.35f).coerceIn(0f, 1f)
                b = (newLum + (b - newLum) * saturation - warmth * 0.25f).coerceIn(0f, 1f)

                // Tiny local edge emphasis, applied conservatively to avoid halos.
                if (x > 0 && x < width - 1) {
                    val left = row[x - 1]
                    val right = row[x + 1]
                    val neighborLum = (
                        0.2126f * Color.red(left) / 255f +
                        0.7152f * Color.green(left) / 255f +
                        0.0722f * Color.blue(left) / 255f +
                        0.2126f * Color.red(right) / 255f +
                        0.7152f * Color.green(right) / 255f +
                        0.0722f * Color.blue(right) / 255f
                    ) * 0.5f
                    val detail = (luminance - neighborLum) * 0.10f
                    r = (r + detail).coerceIn(0f, 1f)
                    g = (g + detail).coerceIn(0f, 1f)
                    b = (b + detail).coerceIn(0f, 1f)
                }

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
