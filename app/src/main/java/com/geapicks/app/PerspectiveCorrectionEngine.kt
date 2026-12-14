package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint

/**
 * Gentle four-corner keystone correction for architecture and document photos.
 * Keeps the original canvas size and fills uncovered edges with a neutral border.
 */
object PerspectiveCorrectionEngine {
    fun apply(source: Bitmap, horizontal: Float, vertical: Float): Bitmap {
        val h = horizontal.coerceIn(-1f, 1f) * source.width * 0.16f
        val v = vertical.coerceIn(-1f, 1f) * source.height * 0.16f
        if (kotlin.math.abs(h) < 0.5f && kotlin.math.abs(v) < 0.5f) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
        }

        val w = source.width.toFloat()
        val height = source.height.toFloat()
        val from = floatArrayOf(
            0f, 0f,
            w, 0f,
            w, height,
            0f, height
        )
        val to = floatArrayOf(
            (h.coerceAtLeast(0f)), (v.coerceAtLeast(0f)),
            (w - (-h).coerceAtLeast(0f)), (v.coerceAtLeast(0f)),
            (w - (-h).coerceAtLeast(0f)), (height - (-v).coerceAtLeast(0f)),
            (h.coerceAtLeast(0f)), (height - (-v).coerceAtLeast(0f))
        )
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(from, 0, to, 0, 4)) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
        }

        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(android.graphics.Color.rgb(24, 26, 28))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }
}
