package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Separación local de personas. Permite fondos lisos o desenfoque.
 * La máscara se refina según los bordes de color para proteger el cabello y limpiar restos del fondo.
 * La composición se procesa por filas para limitar el uso de memoria.
 */
object BackgroundSegmentationEngine {
    suspend fun replaceBackground(
        source: Bitmap,
        backgroundColor: Int?,
        blurBackground: Boolean,
        customBackground: Bitmap? = null
    ): Bitmap = suspendCancellableCoroutine { continuation ->
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        val segmenter: Segmenter = Segmentation.getClient(options)

        segmenter.process(InputImage.fromBitmap(source, 0))
            .addOnSuccessListener { mask ->
                try {
                    if (continuation.isActive) {
                        val maskWidth = mask.width
                        val maskHeight = mask.height
                        val buffer = mask.buffer.duplicate().order(ByteOrder.nativeOrder())
                        buffer.rewind()
                        val confidence = FloatArray(maskWidth * maskHeight)
                        for (i in confidence.indices) {
                            confidence[i] = buffer.float.coerceIn(0f, 1f)
                        }

                        // Build a small protection zone around confident dark foreground.
                        // This helps recover low-confidence ponytail/hair pixels connected to the head.
                        val hairSeeds = ByteArray(maskWidth * maskHeight)
                        val seedRow = IntArray(source.width)
                        for (my in 0 until maskHeight) {
                            val sy = ((my + 0.5f) * source.height / maskHeight).toInt()
                                .coerceIn(0, source.height - 1)
                            source.getPixels(seedRow, 0, source.width, 0, sy, source.width, 1)
                            for (mx in 0 until maskWidth) {
                                val sx = ((mx + 0.5f) * source.width / maskWidth).toInt()
                                    .coerceIn(0, source.width - 1)
                                val pixel = seedRow[sx]
                                val luminance = (Color.red(pixel) * 0.299f +
                                    Color.green(pixel) * 0.587f + Color.blue(pixel) * 0.114f)
                                if (confidence[my * maskWidth + mx] >= 0.35f && luminance < 115f) {
                                    hairSeeds[my * maskWidth + mx] = 1
                                }
                            }
                        }
                        val protectedHair = dilateMask(hairSeeds, maskWidth, maskHeight, 18)

                        // A low-resolution copy creates a soft background blur
                        // without allocating another full-size pixel array.
                        val background = when {
                            customBackground != null -> createImageBackground(customBackground, source.width, source.height)
                            backgroundColor != null -> null
                            blurBackground -> createSoftBackground(source)
                            else -> null
                        }

                        val output = Bitmap.createBitmap(
                            source.width, source.height, Bitmap.Config.ARGB_8888
                        )
                        val sourceRow = IntArray(source.width)
                        val aboveRow = IntArray(source.width)
                        val belowRow = IntArray(source.width)
                        val backgroundRow = IntArray(source.width)
                        val outputRow = IntArray(source.width)
                        val bgRed = backgroundColor?.let { Color.red(it) } ?: 0
                        val bgGreen = backgroundColor?.let { Color.green(it) } ?: 0
                        val bgBlue = backgroundColor?.let { Color.blue(it) } ?: 0

                        for (y in 0 until source.height) {
                            source.getPixels(sourceRow, 0, source.width, 0, y, source.width, 1)
                            source.getPixels(aboveRow, 0, source.width, 0, (y - 1).coerceAtLeast(0), source.width, 1)
                            source.getPixels(belowRow, 0, source.width, 0, (y + 1).coerceAtMost(source.height - 1), source.width, 1)
                            if (background != null) {
                                background.getPixels(backgroundRow, 0, source.width, 0, y, source.width, 1)
                            }

                            val maskY = ((y + 0.5f) * maskHeight / source.height - 0.5f)
                                .coerceIn(0f, (maskHeight - 1).toFloat())
                            val y0 = maskY.toInt()
                            val y1 = (y0 + 1).coerceAtMost(maskHeight - 1)
                            val fy = maskY - y0

                            for (x in 0 until source.width) {
                                val maskX = ((x + 0.5f) * maskWidth / source.width - 0.5f)
                                    .coerceIn(0f, (maskWidth - 1).toFloat())
                                val x0 = maskX.toInt()
                                val x1 = (x0 + 1).coerceAtMost(maskWidth - 1)
                                val fx = maskX - x0
                                val top = confidence[y0 * maskWidth + x0] * (1f - fx) +
                                    confidence[y0 * maskWidth + x1] * fx
                                val bottom = confidence[y1 * maskWidth + x0] * (1f - fx) +
                                    confidence[y1 * maskWidth + x1] * fx
                                val rawAlpha = (top * (1f - fy) + bottom * fy).coerceIn(0f, 1f)
                                val original = sourceRow[x]

                                // Refine the matte adaptively: low-confidence areas in flat regions
                                // are usually background spill, while fine hair creates real color edges.
                                // This lets us reject grey background fragments without hard-cutting strands.
                                val left = sourceRow[(x - 1).coerceAtLeast(0)]
                                val right = sourceRow[(x + 1).coerceAtMost(source.width - 1)]
                                val up = aboveRow[x]
                                val down = belowRow[x]
                                fun colorDistance(a: Int, b: Int): Int {
                                    return kotlin.math.abs(Color.red(a) - Color.red(b)) +
                                        kotlin.math.abs(Color.green(a) - Color.green(b)) +
                                        kotlin.math.abs(Color.blue(a) - Color.blue(b))
                                }
                                val localEdge = maxOf(
                                    colorDistance(original, left),
                                    colorDistance(original, right),
                                    colorDistance(original, up),
                                    colorDistance(original, down)
                                )
                                val maskIndex = y0 * maskWidth + x0
                                val isNearDarkHair = protectedHair[maskIndex].toInt() != 0 &&
                                    (Color.red(original) * 0.299f +
                                        Color.green(original) * 0.587f +
                                        Color.blue(original) * 0.114f) < 115f
                                val threshold = when {
                                    isNearDarkHair -> 0.055f
                                    localEdge >= 42 -> 0.13f
                                    else -> 0.29f
                                }
                                val featherEnd = if (isNearDarkHair) 0.62f else 0.78f
                                val edge = ((rawAlpha - threshold) / (featherEnd - threshold)).coerceIn(0f, 1f)
                                val alpha = edge * edge * (3f - 2f * edge)


                                val bg = backgroundRow[x]
                                val rBg = if (background != null) Color.red(bg) else bgRed
                                val gBg = if (background != null) Color.green(bg) else bgGreen
                                val bBg = if (background != null) Color.blue(bg) else bgBlue
                                val inverse = 1f - alpha
                                outputRow[x] = Color.rgb(
                                    (Color.red(original) * alpha + rBg * inverse).toInt().coerceIn(0, 255),
                                    (Color.green(original) * alpha + gBg * inverse).toInt().coerceIn(0, 255),
                                    (Color.blue(original) * alpha + bBg * inverse).toInt().coerceIn(0, 255)
                                )
                            }
                            output.setPixels(outputRow, 0, source.width, 0, y, source.width, 1)
                        }
                        background?.recycle()
                        continuation.resume(output)
                    }
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                } finally {
                    segmenter.close()
                }
            }
            .addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
                segmenter.close()
            }
        continuation.invokeOnCancellation { segmenter.close() }
    }

    suspend fun replaceBackgroundWithWhite(source: Bitmap): Bitmap =
        replaceBackground(source, Color.WHITE, false)

    private fun dilateMask(input: ByteArray, width: Int, height: Int, radius: Int): ByteArray {
        val horizontal = ByteArray(input.size)
        val output = ByteArray(input.size)

        for (y in 0 until height) {
            var count = 0
            for (x in 0 until minOf(width, radius + 1)) {
                if (input[y * width + x].toInt() != 0) count++
            }
            for (x in 0 until width) {
                horizontal[y * width + x] = if (count > 0) 1 else 0
                val removeX = x - radius
                val addX = x + radius + 1
                if (removeX >= 0 && input[y * width + removeX].toInt() != 0) count--
                if (addX < width && input[y * width + addX].toInt() != 0) count++
            }
        }

        for (x in 0 until width) {
            var count = 0
            for (y in 0 until minOf(height, radius + 1)) {
                if (horizontal[y * width + x].toInt() != 0) count++
            }
            for (y in 0 until height) {
                output[y * width + x] = if (count > 0) 1 else 0
                val removeY = y - radius
                val addY = y + radius + 1
                if (removeY >= 0 && horizontal[removeY * width + x].toInt() != 0) count--
                if (addY < height && horizontal[addY * width + x].toInt() != 0) count++
            }
        }
        return output
    }

    private fun createImageBackground(image: Bitmap, width: Int, height: Int): Bitmap {
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val scale = maxOf(width.toFloat() / image.width, height.toFloat() / image.height)
        val scaledWidth = image.width * scale
        val scaledHeight = image.height * scale
        val destination = RectF(
            (width - scaledWidth) / 2f,
            (height - scaledHeight) / 2f,
            (width + scaledWidth) / 2f,
            (height + scaledHeight) / 2f
        )
        Canvas(result).drawBitmap(
            image,
            null,
            destination,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return result
    }

    private fun createSoftBackground(source: Bitmap): Bitmap {
        val smallWidth = (source.width / 12).coerceAtLeast(1)
        val smallHeight = (source.height / 12).coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val blurred = Bitmap.createBitmap(smallWidth, smallHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(blurred)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(small, 0f, 0f, paint)
        val result = Bitmap.createScaledBitmap(blurred, source.width, source.height, true)
        if (small !== source) small.recycle()
        if (blurred !== result) blurred.recycle()
        return result
    }
}
