package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.sqrt

data class PhotoSceneResult(
    val label: String,
    val recommendation: String
)

/**
 * Lightweight scene hints based on sampled color and spatial statistics.
 * This is a heuristic classifier, not a semantic vision model.
 */
object PhotoSceneAnalyzer {
    fun analyze(bitmap: Bitmap, faceCount: Int): PhotoSceneResult {
        if (faceCount > 0) {
            return PhotoSceneResult(
                "Retrato",
                "Conviene priorizar luz suave, tonos de piel naturales y un retoque discreto."
            )
        }

        val stepX = (bitmap.width / 72).coerceAtLeast(1)
        val stepY = (bitmap.height / 72).coerceAtLeast(1)

        var count = 0
        var saturationSum = 0.0
        var luminanceSum = 0.0
        var luminanceSquareSum = 0.0
        var edgeSum = 0.0
        var blueCount = 0
        var greenCount = 0
        var upperBlueCount = 0
        var upperCount = 0
        var centralSaturationSum = 0.0
        var centralCount = 0

        var y = 0
        while (y < bitmap.height) {
            var x = 0
            var previousLuminance = -1.0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel) / 255.0
                val g = Color.green(pixel) / 255.0
                val b = Color.blue(pixel) / 255.0

                val maxChannel = maxOf(r, g, b)
                val minChannel = minOf(r, g, b)
                val saturation = if (maxChannel <= 0.0001) 0.0
                    else (maxChannel - minChannel) / maxChannel
                val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b

                saturationSum += saturation
                luminanceSum += luminance
                luminanceSquareSum += luminance * luminance

                // Broad natural-color cues. These are hints, not proof of a scene.
                val looksBlue = b > 0.28 && b > r * 1.08 && b > g * 1.02
                val looksGreen = g > 0.18 && g > r * 1.08 && g > b * 1.03
                if (looksBlue) {
                    blueCount++
                    if (y < bitmap.height / 3) upperBlueCount++
                }
                if (looksGreen) greenCount++
                if (y < bitmap.height / 3) upperCount++

                if (x in (bitmap.width / 4)..(bitmap.width * 3 / 4) &&
                    y in (bitmap.height / 4)..(bitmap.height * 3 / 4)) {
                    centralSaturationSum += saturation
                    centralCount++
                }

                if (previousLuminance >= 0.0) {
                    edgeSum += abs(luminance - previousLuminance)
                }
                previousLuminance = luminance
                count++
                x += stepX
            }
            y += stepY
        }

        if (count == 0) {
            return PhotoSceneResult(
                "Fotografía general",
                "Podés empezar con una mejora suave y revisar el resultado."
            )
        }

        val averageSaturation = saturationSum / count
        val averageLuminance = luminanceSum / count
        val deviation = sqrt(
            (luminanceSquareSum / count - averageLuminance * averageLuminance)
                .coerceAtLeast(0.0)
        )
        val edgeActivity = edgeSum / count
        val blueRatio = blueCount.toDouble() / count
        val greenRatio = greenCount.toDouble() / count
        val upperBlueRatio = if (upperCount > 0) upperBlueCount.toDouble() / upperCount else 0.0
        val centralSaturation = if (centralCount > 0) {
            centralSaturationSum / centralCount
        } else {
            averageSaturation
        }

        // Detect large areas of sky first: backlit landscapes can have
        // low average saturation because trees and foreground are in shadow.
        val landscapeCue = blueRatio > 0.09 ||
            greenRatio > 0.13 ||
            upperBlueRatio > 0.30 ||
            (upperBlueRatio > 0.18 && greenRatio > 0.045)

        return when {
            landscapeCue ->
                PhotoSceneResult(
                    "Posible paisaje",
                    "Podés equilibrar cielo y sombras, recuperar detalles y mantener naturales los colores."
                )

            averageSaturation < 0.16 && deviation > 0.22 && edgeActivity > 0.035 ->
                PhotoSceneResult(
                    "Posible documento",
                    "Revisá legibilidad, contraste y que el papel quede bien iluminado."
                )

            averageSaturation > 0.24 &&
                centralSaturation > averageSaturation * 1.12 &&
                edgeActivity > 0.055 ->
                PhotoSceneResult(
                    "Posible producto u objeto",
                    "Conviene cuidar los bordes, el fondo y la fidelidad del color."
                )

            else ->
                PhotoSceneResult(
                    "Fotografía general",
                    "No hay señales suficientes para identificar una escena con seguridad. Empezá con luz y contraste suaves."
                )
        }
    }
}
