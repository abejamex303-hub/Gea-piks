package com.geapicks.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.abs

/**
 * Gentle four-corner keystone correction for architecture and document photos.
 * Keeps the original canvas size; uncovered edges use a neutral dark fill.
 */
object PerspectiveCorrectionEngine {
    fun apply(source: Bitmap, horizontal: Float, vertical: Float): Bitmap {
        val h = horizontal.coerceIn(-1f, 1f) * source.width * 0.16f
        val v = vertical.coerceIn(-1f, 1f) * source.height * 0.16f
        if (abs(h) < 0.5f && abs(v) < 0.5f) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
        }

        val w = source.width.toFloat()
        val height = source.height.toFloat()
        val ah = abs(h)
        val av = abs(v)
        val topLeftX = if (h >= 0f) ah else 0f
        val topRightX = if (h >= 0f) w - ah else w
        val bottomRightX = if (h < 0f) w - ah else w
        val bottomLeftX = if (h < 0f) ah else 0f
        val topY = if (v >= 0f) av else 0f
        val bottomY = if (v < 0f) height - av else height

        val from = floatArrayOf(0f, 0f, w, 0f, w, height, 0f, height)
        val to = floatArrayOf(
            topLeftX, topY,
            topRightX, topY,
            bottomRightX, bottomY,
            bottomLeftX, bottomY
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
