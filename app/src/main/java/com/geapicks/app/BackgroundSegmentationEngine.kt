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
 * Separación local de personas. Genera una vista con fondo blanco,
 * sin enviar la fotografía a servidores.
 */
object BackgroundSegmentationEngine {
    suspend fun replaceBackgroundWithWhite(source: Bitmap): Bitmap =
        suspendCancellableCoroutine { continuation ->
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
                            val buffer = mask.buffer
                                .duplicate()
                                .order(ByteOrder.nativeOrder())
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
                            val sourcePixels = IntArray(source.width * source.height)
                            source.getPixels(
                                sourcePixels, 0, source.width,
                                0, 0, source.width, source.height
                            )
                            val outputPixels = IntArray(sourcePixels.size)

                            for (y in 0 until source.height) {
                                val maskY = (y.toLong() * maskHeight / source.height)
                                    .toInt().coerceIn(0, maskHeight - 1)
                                for (x in 0 until source.width) {
                                    val maskX = (x.toLong() * maskWidth / source.width)
                                        .toInt().coerceIn(0, maskWidth - 1)
                                    val alpha = confidence[maskY * maskWidth + maskX]
                                    val pixel = sourcePixels[y * source.width + x]
                                    val inverse = 1f - alpha
                                    val red = (Color.red(pixel) * alpha + 255f * inverse).toInt()
                                    val green = (Color.green(pixel) * alpha + 255f * inverse).toInt()
                                    val blue = (Color.blue(pixel) * alpha + 255f * inverse).toInt()
                                    outputPixels[y * source.width + x] = Color.rgb(
                                        red.coerceIn(0, 255),
                                        green.coerceIn(0, 255),
                                        blue.coerceIn(0, 255)
                                    )
                                }
                            }
                            output.setPixels(
                                outputPixels, 0, source.width,
                                0, 0, source.width, source.height
                            )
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
