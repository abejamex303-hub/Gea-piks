package com.geapicks.app

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.min

/**
 * Lightweight local retouching: mild denoising plus edge-aware sharpening.
 * Uses a single pixel buffer and a bounded 3x3 neighborhood; no model download
 * or network access is required.
 */
object PhotoRetouchEngine {
    fun apply(source: Bitmap, noiseReduction: Float, sharpness: Float): Bitmap {
        val width = source.width
        val height = source.height
        val input = IntArray(width * height)
        val output = IntArray(width * height)
        source.getPixels(input, 0, width, 0, 0, width, height)

        val denoise = noiseReduction.coerceIn(0f, 0.6f)
        val sharpen = sharpness.coerceIn(0f, 1.2f)

        fun channel(pixel: Int, shift: Int): Int = (pixel shr shift) and 0xFF
        fun clamp(value: Float): Int = value.toInt().coerceIn(0, 255)

        for (y in 0 until height) {
            for (x in 0 until width) {
                var sumR = 0
                var sumG = 0
                var sumB = 0
                var samples = 0
                for (dy in -1..1) {
                    val sy = (y + dy).coerceIn(0, height - 1)
                    for (dx in -1..1) {
                        val sx = (x + dx).coerceIn(0, width - 1)
                        val neighbor = input[sy * width + sx]
                        sumR += channel(neighbor, 16)
                        sumG += channel(neighbor, 8)
                        sumB += channel(neighbor, 0)
                        samples++
                    }
                }

                val index = y * width + x
                val original = input[index]
                val r = channel(original, 16)
                val g = channel(original, 8)
                val b = channel(original, 0)
                val blurR = sumR.toFloat() / samples
                val blurG = sumG.toFloat() / samples
                val blurB = sumB.toFloat() / samples

                fun adjust(value: Int, average: Float): Int {
                    val detail = value - average
                    val edgeFactor = min(1f, abs(detail) / 12f)
                    val softened = value + (average - value) * denoise
                    return clamp(softened + detail * sharpen * edgeFactor)
                }

                val alpha = channel(original, 24)
                output[index] = (alpha shl 24) or
                    (adjust(r, blurR) shl 16) or
                    (adjust(g, blurG) shl 8) or
                    adjust(b, blurB)
            }
        }

        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(output, 0, width, 0, 0, width, height)
        }
    }
}
