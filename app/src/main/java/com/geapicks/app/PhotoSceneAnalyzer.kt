package com.geapicks.app

import android.graphics.Bitmap
import kotlin.math.abs

data class PhotoSceneResult(
    val label: String,
    val recommendation: String
)

/**
 * Lightweight scene hints based on sampled image statistics.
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

        val stepX = (bitmap.width / 80).coerceAtLeast(1)
        val stepY = (bitmap.height / 80).coerceAtLeast(1)
        var count = 0
        var saturationSum = 0.0
        var luminanceSum = 0.0
        var luminanceSquareSum = 0.0
        var edgeSum = 0.0
        var previousRow = DoubleArray(0)

        var y = 0
        while (y < bitmap.height) {
            var x = 0
            var previousLuminance = -1.0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val r = android.graphics.Color.red(pixel) / 255.0
                val g = android.graphics.Color.green(pixel) / 255.0
                val b = android.graphics.Color.blue(pixel) / 255.0
                val max = maxOf(r, g, b)
                val min = minOf(r, g, b)
                val saturation = if (max <= 0.0001) 0.0 else (max - min) / max
                val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b

                saturationSum += saturation
                luminanceSum += luminance
                luminanceSquareSum += luminance * luminance
                if (previousLuminance >= 0.0) edgeSum += abs(luminance - previousLuminance)
                previousLuminance = luminance
                count++
                x += stepX
            }
            y += stepY
        }

        if (count == 0) return PhotoSceneResult("Fotografía general", "Podés empezar con una mejora suave.")
        val averageSaturation = saturationSum / count
        val averageLuminance = luminanceSum / count
        val deviation = kotlin.math.sqrt((luminanceSquareSum / count - averageLuminance * averageLuminance).coerceAtLeast(0.0))
        val edgeActivity = edgeSum / count

        return when {
            averageSaturation < 0.16 && deviation > 0.22 && edgeActivity > 0.035 ->
                PhotoSceneResult("Posible documento", "Revisá legibilidad, contraste y que el papel quede bien iluminado.")
            averageSaturation > 0.28 && deviation > 0.16 ->
                PhotoSceneResult("Posible paisaje", "Conviene equilibrar cielo y sombras, y mantener colores naturales.")
            averageSaturation > 0.18 && edgeActivity > 0.045 ->
                PhotoSceneResult("Posible producto u objeto", "Conviene cuidar los bordes, el fondo y la fidelidad del color.")
            else ->
                PhotoSceneResult("Fotografía general", "Empezá con luz y contraste suaves; revisá el resultado antes de guardar.")
        }
    }
}
