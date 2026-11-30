package com.basira.assistant

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector

/** One object found by the detector. Coordinates are pixels of the analysed bitmap. */
class Det(
    val label: String,
    val score: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

/**
 * Real object detector (EfficientDet-Lite0, 80 everyday classes: person, car, bus, bicycle, chair, dog...).
 * The model file is downloaded when the APK is built and bundled in the app, so it works offline.
 * If the model is missing or fails to load, [detect] returns null and the older ML Kit pipeline is used.
 */
object CocoDetector {
    private const val MODEL = "efficientdet_lite0.tflite"

    private var detector: ObjectDetector? = null
    private var failed = false

    @Synchronized
    private fun get(ctx: Context): ObjectDetector? {
        detector?.let { return it }
        if (failed) return null
        return try {
            val options = ObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).build())
                .setRunningMode(RunningMode.IMAGE)
                .setMaxResults(12)
                .setScoreThreshold(0.35f)
                .build()
            val created = ObjectDetector.createFromOptions(ctx.applicationContext, options)
            detector = created
            created
        } catch (e: Throwable) {
            failed = true
            null
        }
    }

    /** Blocking. Returns null when the detector is not available. */
    @Synchronized
    fun detect(ctx: Context, bmp: Bitmap): List<Det>? {
        val d = get(ctx) ?: return null
        return try {
            val result = d.detect(BitmapImageBuilder(bmp).build())
            val out = ArrayList<Det>()
            for (det in result.detections()) {
                val cat = det.categories().firstOrNull() ?: continue
                val name = cat.categoryName() ?: continue
                val b = det.boundingBox()
                out.add(Det(name, cat.score(), b.left, b.top, b.right, b.bottom))
            }
            out
        } catch (e: Throwable) {
            null
        }
    }
}
