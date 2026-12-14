package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.abs

/**
 * Conservative face-area skin softening.
 * Face boxes come from on-device ML Kit detection. A broad chroma gate and
 * edge-aware 3x3 smoothing reduce small texture noise without reshaping features.
 */
object SkinRetouchEngine {
    fun apply(source: Bitmap, faces: List<Rect>, strength: Float): Bitmap {
        if (faces.isEmpty() || strength <= 0f) return source.copy(Bitmap.Config.ARGB_8888, true)

        val width = source.width
        val height = source.height
        val input = IntArray(width * height)
        val output = IntArray(width * height)
        source.getPixels(input, 0, width, 0, 0, width, height)
        input.copyInto(output)
        val amount = strength.coerceIn(0f, 0.65f)

        fun channel(pixel: Int, shift: Int) = (pixel ushr shift) and 0xFF
        fun clamp(value: Float) = value.toInt().coerceIn(0, 255)

        for (face in faces) {
            // Leave a small border around the detector box to avoid hair/background.
            val left = (face.left + face.width() * 0.12f).toInt().coerceIn(0, width - 1)
            val right = (face.right - face.width() * 0.12f).toInt().coerceIn(left + 1, width)
            val top = (face.top + face.height() * 0.12f).toInt().coerceIn(0, height - 1)
            val bottom = (face.bottom - face.height() * 0.12f).toInt().coerceIn(top + 1, height)

            for (y in top until bottom) {
                for (x in left until right) {
                    val index = y * width + x
                    val center = input[index]
                    val r = channel(center, 16)
                    val g = channel(center, 8)
                    val b = channel(center, 0)

                    // Broad skin-color gate; intentionally permissive across skin tones.
                    val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
                    val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b
                    if (cb !in 68f..145f || cr !in 112f..190f) continue

                    var sumR = 0f
                    var sumG = 0f
                    var sumB = 0f
                    var total = 0f
                    for (dy in -1..1) {
                        val sy = (y + dy).coerceIn(top, bottom - 1)
                        for (dx in -1..1) {
                            val sx = (x + dx).coerceIn(left, right - 1)
                            val neighbor = input[sy * width + sx]
                            val nr = channel(neighbor, 16)
                            val ng = channel(neighbor, 8)
                            val nb = channel(neighbor, 0)
                            val distance = (abs(nr - r) + abs(ng - g) + abs(nb - b)) / 3f
                            val spatial = if (dx == 0 && dy == 0) 4f else if (dx == 0 || dy == 0) 2f else 1f
                            val weight = spatial / (1f + distance / 22f)
                            sumR += nr * weight
                            sumG += ng * weight
                            sumB += nb * weight
                            total += weight
                        }
                    }

                    // Strong local edges (eyes, lips, nostrils) receive less smoothing.
                    val localDetail = (abs(r - sumR / total) +
                        abs(g - sumG / total) + abs(b - sumB / total)) / 3f
                    val edgeProtection = (1f - localDetail / 38f).coerceIn(0.12f, 1f)
                    val blend = amount * edgeProtection
                    val outR = clamp(r + (sumR / total - r) * blend)
                    val outG = clamp(g + (sumG / total - g) * blend)
                    val outB = clamp(b + (sumB / total - b) * blend)
                    output[index] = (channel(center, 24) shl 24) or
                        (outR shl 16) or (outG shl 8) or outB
                }
            }
        }

        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(output, 0, width, 0, 0, width, height)
        }
    }
}
