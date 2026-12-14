package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
 * La máscara se suaviza y la composición se procesa por filas.
 */
object BackgroundSegmentationEngine {
    suspend fun replaceBackground(
        source: Bitmap,
        backgroundColor: Int?,
        blurBackground: Boolean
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

                        // A low-resolution copy creates a soft background blur
                        // without allocating another full-size pixel array.
                        val background = when {
                            backgroundColor != null -> null
                            blurBackground -> createSoftBackground(source)
                            else -> null
                        }

                        val output = Bitmap.createBitmap(
                            source.width, source.height, Bitmap.Config.ARGB_8888
                        )
                        val sourceRow = IntArray(source.width)
                        val backgroundRow = IntArray(source.width)
                        val outputRow = IntArray(source.width)
                        val bgRed = backgroundColor?.let { Color.red(it) } ?: 0
                        val bgGreen = backgroundColor?.let { Color.green(it) } ?: 0
                        val bgBlue = backgroundColor?.let { Color.blue(it) } ?: 0

                        for (y in 0 until source.height) {
                            source.getPixels(sourceRow, 0, source.width, 0, y, source.width, 1)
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
                                val edge = ((rawAlpha - 0.08f) / 0.84f).coerceIn(0f, 1f)
                                val alpha = edge * edge * (3f - 2f * edge)

                                val original = sourceRow[x]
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
