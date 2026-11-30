package com.basira.assistant

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imageclassifier.ImageClassifier

/**
 * Second classifier (EfficientNet-Lite0, 1000 everyday things: dog breeds, tools, instruments, vehicles...).
 * The model file is downloaded when the APK is built and bundled in the app, so it works offline.
 * If the model is missing, [classify] returns null and the app simply uses the other models.
 */
object ImageNetClassifier {
    private const val MODEL = "efficientnet_lite0.tflite"

    private var classifier: ImageClassifier? = null
    private var failed = false

    @Synchronized
    private fun get(ctx: Context): ImageClassifier? {
        classifier?.let { return it }
        if (failed) return null
        return try {
            val options = ImageClassifier.ImageClassifierOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).build())
                .setRunningMode(RunningMode.IMAGE)
                .setMaxResults(5)
                .setScoreThreshold(0.15f)
                .build()
            val created = ImageClassifier.createFromOptions(ctx.applicationContext, options)
            classifier = created
            created
        } catch (e: Throwable) {
            failed = true
            null
        }
    }

    /** Blocking. Best guesses first as (English name, score), or null when the model is not available. */
    @Synchronized
    fun classify(ctx: Context, bmp: Bitmap): List<Pair<String, Float>>? {
        val c = get(ctx) ?: return null
        return try {
            val result = c.classify(BitmapImageBuilder(bmp).build())
            val out = ArrayList<Pair<String, Float>>()
            for (group in result.classificationResult().classifications()) {
                for (cat in group.categories()) {
                    val raw = cat.categoryName() ?: continue
                    val name = raw.substringBefore(',').trim().lowercase()
                    if (name.isEmpty() || name == "background") continue
                    out.add(Pair(name, cat.score()))
                }
            }
            out.sortByDescending { it.second }
            out
        } catch (e: Throwable) {
            null
        }
    }
}
