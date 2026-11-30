package com.basira.assistant

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy

object ImageUtil {
    /** Rotates upright and shrinks to at most maxSide px. Always closes the image. */
    fun toBitmap(image: ImageProxy, maxSide: Int): Bitmap {
        try {
            val raw = image.toBitmap()
            val matrix = Matrix()
            matrix.postRotate(image.imageInfo.rotationDegrees.toFloat())
            val scale = maxSide.toFloat() / maxOf(raw.width, raw.height)
            if (scale < 1f) matrix.postScale(scale, scale)
            return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        } finally {
            image.close()
        }
    }
}
