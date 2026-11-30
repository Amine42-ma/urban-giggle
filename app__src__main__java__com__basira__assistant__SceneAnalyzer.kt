package com.basira.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * One thing seen by the camera.
 * dir: -1 left, 0 ahead, 1 right. dist: 0 very close, 1 close, 2 farther. area: share of the frame (0..1).
 */
class Item(val label: String?, val dir: Int, val dist: Int, val area: Float)

/** Everything found in one photo. Labels are English keys, see [Vocab]. */
class Analysis(val scene: List<String>, val items: List<Item>, val text: String, val dark: Boolean)

/**
 * Looks at a photo entirely on the phone. No internet, no account and no API key are needed.
 * Objects come from a real detector ([CocoDetector]); the whole-picture labels and the text reader
 * come from Google ML Kit. If the detector model is missing, ML Kit finds the objects instead.
 */
object SceneAnalyzer {
    // Marker: this region is only sky/ground, not something to report or avoid.
    private const val SKIP = "#skip"

    private val labeler by lazy {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.65f).build())
    }

    private val detector by lazy {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                .enableMultipleObjects()
                .build()
        )
    }

    // Reads Latin letters only (French, English, numbers). ML Kit has no Arabic text reader.
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** Blocking. Call from a background thread only. Throws if the model itself fails. */
    fun analyze(ctx: Context, bmp: Bitmap, readText: Boolean, maxItems: Int): Analysis {
        val dark = averageLuma(bmp) < 35f

        val scene = Tasks.await(labeler.process(InputImage.fromBitmap(bmp, 0)))
            .filter { it.confidence >= 0.65f }
            .sortedByDescending { it.confidence }
            .map { it.text }

        // Whole-picture guesses of the second classifier (1000 more things), when it is confident.
        val extra = ImageNetClassifier.classify(ctx, bmp)
            ?.filter { it.second >= 0.30f }
            ?.take(3)
            ?.map { it.first }
            ?: emptyList()
        val sceneAll = (scene + extra).distinct()

        // Two detectors, merged: COCO (80 classes, precise) and Open Images (601 classes, more things).
        val coco = CocoDetector.detect(ctx, bmp)
        val openImages = OpenImagesDetector.detect(ctx, bmp)
        val detections = mergeDetections(coco, openImages)
        val items = if (detections != null) {
            fromDetector(detections, bmp, maxItems)
        } else {
            fromMlKit(ctx, bmp, maxItems)
        }

        val text = if (readText) readText(bmp) else ""
        return Analysis(sceneAll, items, text, dark)
    }

    /** Both lists together, without the same object twice. Null only when neither detector is available. */
    private fun mergeDetections(a: List<Det>?, b: List<Det>?): List<Det>? {
        if (a == null && b == null) return null
        val all = ((a ?: emptyList()) + (b ?: emptyList())).sortedByDescending { it.score }
        val kept = ArrayList<Det>()
        for (d in all) {
            if (kept.none { OpenImagesDetector.iou(it, d) > 0.5f }) kept.add(d)
        }
        return kept
    }

    private fun dirOf(cx: Float): Int = when {
        cx < 0.35f -> -1
        cx > 0.65f -> 1
        else -> 0
    }

    private fun fromDetector(dets: List<Det>, bmp: Bitmap, maxItems: Int): List<Item> {
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val items = ArrayList<Item>()
        val sorted = dets.sortedByDescending { (it.right - it.left) * (it.bottom - it.top) }
        for (d in sorted) {
            if (items.size >= maxItems) break
            if (d.label.isBlank() || Vocab.isBackground(d.label)) continue
            val left = maxOf(d.left, 0f)
            val right = minOf(d.right, w)
            val top = maxOf(d.top, 0f)
            val bottom = minOf(d.bottom, h)
            val bw = right - left
            val bh = bottom - top
            if (bw <= 0f || bh <= 0f) continue
            val area = (bw * bh) / (w * h)
            if (area < 0.01f) continue
            val dir = dirOf((left + right) / 2f / w)
            val dist = when {
                area >= 0.30f -> 0
                area >= 0.08f -> 1
                else -> 2
            }
            items.add(Item(d.label, dir, dist, area))
        }
        return items
    }

    /** Fallback when the detector model is not available. */
    private fun fromMlKit(ctx: Context, bmp: Bitmap, maxItems: Int): List<Item> {
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val objects = Tasks.await(detector.process(InputImage.fromBitmap(bmp, 0)))
            .sortedByDescending { it.boundingBox.width() * it.boundingBox.height() }

        val items = ArrayList<Item>()
        for (o in objects) {
            if (items.size >= maxItems) break
            val box = clamp(o.boundingBox, bmp.width, bmp.height) ?: continue
            val area = (box.width() * box.height()) / (w * h)
            if (area < 0.04f) continue
            val dir = dirOf((box.left + box.right) / 2f / w)
            val dist = when {
                area >= 0.35f -> 0
                area >= 0.12f -> 1
                else -> 2
            }
            val crop = Bitmap.createBitmap(bmp, box.left, box.top, box.width(), box.height())
            val label = bestLabel(ctx, crop)
            if (label == SKIP) continue
            items.add(Item(label, dir, dist, area))
        }
        return items
    }

    private fun bestLabel(ctx: Context, crop: Bitmap): String? {
        return try {
            val labels = Tasks.await(labeler.process(InputImage.fromBitmap(crop, 0)))
                .filter { it.confidence >= 0.5f && !Vocab.isNoise(it.text) }
                .sortedByDescending { it.confidence }
            val top = labels.firstOrNull()
            if (top != null && Vocab.isBackground(top.text)) {
                SKIP
            } else {
                // The 1000-class classifier is more precise when it is confident.
                val net = ImageNetClassifier.classify(ctx, crop)
                    ?.firstOrNull { it.second >= 0.35f && !Vocab.isNoise(it.first) && !Vocab.isBackground(it.first) }
                if (net != null) {
                    net.first
                } else {
                    val real = labels.filter { !Vocab.isBackground(it.text) }
                    (real.firstOrNull { Vocab.isKnown(it.text) } ?: real.firstOrNull())?.text
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun readText(bmp: Bitmap): String = try {
        val t = Tasks.await(recognizer.process(InputImage.fromBitmap(bmp, 0))).text
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(300)
        val letters = t.count { it.isLetter() }
        if (letters >= 4 && letters * 2 >= t.length) t else ""
    } catch (e: Exception) {
        ""
    }

    private fun clamp(r: Rect, w: Int, h: Int): Rect? {
        val l = r.left.coerceIn(0, w - 1)
        val t = r.top.coerceIn(0, h - 1)
        val rr = r.right.coerceIn(l + 1, w)
        val bb = r.bottom.coerceIn(t + 1, h)
        return if (rr - l >= 8 && bb - t >= 8) Rect(l, t, rr, bb) else null
    }

    private fun averageLuma(bmp: Bitmap): Float {
        val small = Bitmap.createScaledBitmap(bmp, 16, 16, true)
        var sum = 0f
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                val p = small.getPixel(x, y)
                sum += 0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)
            }
        }
        return sum / 256f
    }
}
