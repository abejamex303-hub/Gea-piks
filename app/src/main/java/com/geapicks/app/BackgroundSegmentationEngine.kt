package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Separación local de personas con máscara suavizada.
 * Procesa la imagen por filas para reducir el uso de memoria.
 */
object BackgroundSegmentationEngine {
    suspend fun replaceBackgroundWithWhite(
        source: Bitmap,
        backgroundColor: Int = Color.WHITE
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

                        val output = Bitmap.createBitmap(
                            source.width,
                            source.height,
                            Bitmap.Config.ARGB_8888
                        )
                        val sourceRow = IntArray(source.width)
                        val outputRow = IntArray(source.width)
                        val bgRed = Color.red(backgroundColor)
                        val bgGreen = Color.green(backgroundColor)
                        val bgBlue = Color.blue(backgroundColor)

                        for (y in 0 until source.height) {
                            source.getPixels(
                                sourceRow, 0, source.width,
                                0, y, source.width, 1
                            )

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
                                val rawAlpha = (top * (1f - fy) + bottom * fy)
                                    .coerceIn(0f, 1f)

                                // Softens the transition at the subject boundary.
                                val alphaInput = ((rawAlpha - 0.08f) / 0.84f)
                                    .coerceIn(0f, 1f)
                                val alpha = alphaInput * alphaInput * (3f - 2f * alphaInput)

                                val pixel = sourceRow[x]
                                val inverse = 1f - alpha
                                val red = (Color.red(pixel) * alpha + bgRed * inverse)
                                    .toInt().coerceIn(0, 255)
                                val green = (Color.green(pixel) * alpha + bgGreen * inverse)
                                    .toInt().coerceIn(0, 255)
                                val blue = (Color.blue(pixel) * alpha + bgBlue * inverse)
                                    .toInt().coerceIn(0, 255)
                                outputRow[x] = Color.rgb(red, green, blue)
                            }

                            output.setPixels(
                                outputRow, 0, source.width,
                                0, y, source.width, 1
                            )
                        }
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
}
