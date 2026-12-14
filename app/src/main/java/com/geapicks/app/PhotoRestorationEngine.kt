package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

enum class RestorationLook(val title: String) {
    CLEAN("Reducir ruido"),
    DETAIL("Recuperar detalle"),
    ARCHIVE("Foto antigua")
}

/**
 * Lightweight, non-generative restoration for entry-level Android devices.
 * Uses three scan lines to limit temporary memory. It reduces fine noise,
 * applies restrained local detail recovery, and gently corrects faded contrast.
 * It does not reconstruct missing pixels, remove scratches, or alter faces.
 */
object PhotoRestorationEngine {
    fun apply(source: Bitmap, look: RestorationLook): Bitmap {
        val width = source.width
        val height = source.height
        require(width > 0 && height > 0)

        val previous = IntArray(width)
        val current = IntArray(width)
        val next = IntArray(width)
        val outputRow = IntArray(width)
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        fun loadRow(target: IntArray, y: Int) {
            source.getPixels(target, 0, width, 0, y.coerceIn(0, height - 1), width, 1)
        }
        fun channel(pixel: Int, shift: Int) = (pixel ushr shift) and 0xFF
        fun clamp(value: Float) = value.toInt().coerceIn(0, 255)

        loadRow(current, 0)
        loadRow(next, minOf(1, height - 1))

        val denoise = when (look) {
            RestorationLook.CLEAN -> 0.48f
            RestorationLook.DETAIL -> 0.18f
            RestorationLook.ARCHIVE -> 0.32f
        }
        val detailStrength = when (look) {
            RestorationLook.CLEAN -> 0.10f
            RestorationLook.DETAIL -> 0.42f
            RestorationLook.ARCHIVE -> 0.18f
        }
        val contrast = if (look == RestorationLook.ARCHIVE) 1.10f else 1.035f
        val saturation = if (look == RestorationLook.ARCHIVE) 1.08f else 1.015f

        for (y in 0 until height) {
            if (y > 0) {
                System.arraycopy(current, 0, previous, 0, width)
                System.arraycopy(next, 0, current, 0, width)
                loadRow(next, minOf(y + 1, height - 1))
            } else {
                System.arraycopy(current, 0, previous, 0, width)
            }

            for (x in 0 until width) {
                val center = current[x]
                val cr = channel(center, 16)
                val cg = channel(center, 8)
                val cb = channel(center, 0)
                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var weights = 0f

                for (dy in -1..1) {
                    val row = when (dy) {
                        -1 -> previous
                        0 -> current
                        else -> next
                    }
                    for (dx in -1..1) {
                        val p = row[(x + dx).coerceIn(0, width - 1)]
                        val distance = (abs(channel(p, 16) - cr) +
                            abs(channel(p, 8) - cg) +
                            abs(channel(p, 0) - cb)) / 3f
                        val spatial = if (dx == 0 && dy == 0) 4f else if (dx == 0 || dy == 0) 2f else 1f
                        val weight = spatial / (1f + distance / 22f)
                        sumR += channel(p, 16) * weight
                        sumG += channel(p, 8) * weight
                        sumB += channel(p, 0) * weight
                        weights += weight
                    }
                }

                val smoothR = sumR / weights
                val smoothG = sumG / weights
                val smoothB = sumB / weights

                fun restore(original: Int, smooth: Float): Int {
                    val filtered = original + (smooth - original) * denoise
                    val detail = (original - smooth) * detailStrength
                    return clamp(((filtered + detail - 127.5f) * contrast) + 127.5f)
                }

                var r = restore(cr, smoothR)
                var g = restore(cg, smoothG)
                var b = restore(cb, smoothB)

                if (look == RestorationLook.ARCHIVE) {
                    val gray = (0.299f * r + 0.587f * g + 0.114f * b)
                    r = clamp(gray + (r - gray) * saturation + 2f)
                    g = clamp(gray + (g - gray) * saturation + 1f)
                    b = clamp(gray + (b - gray) * saturation - 2f)
                } else {
                    val gray = (0.299f * r + 0.587f * g + 0.114f * b)
                    r = clamp(gray + (r - gray) * saturation)
                    g = clamp(gray + (g - gray) * saturation)
                    b = clamp(gray + (b - gray) * saturation)
                }

                outputRow[x] = Color.argb(Color.alpha(center), r, g, b)
            }
            output.setPixels(outputRow, 0, width, 0, y, width, 1)
        }
        return output
    }
}
