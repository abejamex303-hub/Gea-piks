package com.geapicks.app

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * Lightweight edge-preserving retouch for entry-level devices.
 * Uses a 3x3 bilateral-style neighborhood to reduce small noise while
 * protecting strong color boundaries, followed by restrained detail recovery.
 * No network, model download, or face reshaping is involved.
 */
object PhotoRetouchEngine {
    fun apply(source: Bitmap, noiseReduction: Float, sharpness: Float): Bitmap {
        val width = source.width
        val height = source.height
        require(width > 0 && height > 0)

        val input = IntArray(width * height)
        val output = IntArray(width * height)
        source.getPixels(input, 0, width, 0, 0, width, height)

        val denoise = noiseReduction.coerceIn(0f, 0.6f)
        val sharpen = sharpness.coerceIn(0f, 1.2f)
        val spatial = intArrayOf(1, 2, 1, 2, 4, 2, 1, 2, 1)

        fun channel(pixel: Int, shift: Int): Int = (pixel ushr shift) and 0xFF
        fun clamp(value: Float): Int = value.toInt().coerceIn(0, 255)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val center = input[index]
                val centerR = channel(center, 16)
                val centerG = channel(center, 8)
                val centerB = channel(center, 0)

                var weightedR = 0f
                var weightedG = 0f
                var weightedB = 0f
                var totalWeight = 0f
                var kernelIndex = 0

                for (dy in -1..1) {
                    val sy = (y + dy).coerceIn(0, height - 1)
                    for (dx in -1..1) {
                        val sx = (x + dx).coerceIn(0, width - 1)
                        val neighbor = input[sy * width + sx]
                        val nr = channel(neighbor, 16)
                        val ng = channel(neighbor, 8)
                        val nb = channel(neighbor, 0)

                        val colorDistance = (
                            abs(nr - centerR) +
                            abs(ng - centerG) +
                            abs(nb - centerB)
                        ) / 3f

                        // Smooth similar pixels more than pixels across an edge.
                        val colorWeight = 1f / (1f + colorDistance / 24f)
                        val weight = spatial[kernelIndex++] * colorWeight
                        weightedR += nr * weight
                        weightedG += ng * weight
                        weightedB += nb * weight
                        totalWeight += weight
                    }
                }

                val smoothR = weightedR / totalWeight
                val smoothG = weightedG / totalWeight
                val smoothB = weightedB / totalWeight

                fun process(original: Int, smooth: Float): Int {
                    val detail = original - smooth
                    // Keep denoising restrained and recover only real local detail.
                    val softened = original + (smooth - original) * (denoise * 0.55f)
                    val edge = (abs(detail) / 32f).coerceIn(0f, 1f)
                    return clamp(softened + detail * sharpen * edge * 0.55f)
                }

                val alpha = channel(center, 24)
                output[index] = (alpha shl 24) or
                    (process(centerR, smoothR) shl 16) or
                    (process(centerG, smoothG) shl 8) or
                    process(centerB, smoothB)
            }
        }

        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(output, 0, width, 0, 0, width, height)
        }
    }
}
