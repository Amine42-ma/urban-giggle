package com.basira.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer

/**
 * Second object detector: YOLOv8 trained on Open Images V7 (601 everyday things: stairs, door, table, toilet,
 * traffic sign, bottle, phone, fruit, tools, animals...). It runs on the phone through ONNX Runtime.
 * The model (oiv7.onnx) and its names (oiv7_names.txt) are produced when the APK is built (see build-apk.yml).
 * If they are missing or fail to load, [detect] returns null and the app keeps working with the other models.
 */
object OpenImagesDetector {
    private const val MODEL = "oiv7.onnx"
    private const val NAMES = "oiv7_names.txt"
    private const val SIZE = 640
    private const val MIN_SCORE = 0.30f
    private const val IOU = 0.55f
    private const val MAX_RESULTS = 12

    // Broad parent classes: when something more specific overlaps, the specific name should win.
    private val generic = setOf(
        "animal", "mammal", "bird", "food", "fruit", "vegetable", "clothing", "footwear", "building",
        "plant", "tool", "vehicle", "land vehicle", "furniture", "home appliance", "kitchen appliance",
        "human body", "toy", "musical instrument", "sports equipment", "kitchenware", "tableware",
        "luggage and bags", "office supplies", "personal care", "fashion accessory", "sculpture"
    )

    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var names: List<String> = emptyList()
    private var failed = false

    @Synchronized
    private fun ready(ctx: Context): Boolean {
        if (session != null) return true
        if (failed) return false
        return try {
            val app = ctx.applicationContext
            val list = app.assets.open(NAMES).bufferedReader(Charsets.UTF_8).readLines()
                .map { cleanName(it) }
            val bytes = app.assets.open(MODEL).use { it.readBytes() }
            val e = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions()
            opts.setIntraOpNumThreads(4)
            session = e.createSession(bytes, opts)
            env = e
            names = list
            true
        } catch (t: Throwable) {
            failed = true
            false
        }
    }

    private fun cleanName(raw: String): String =
        raw.substringBefore('(').trim().lowercase()

    /** Blocking. Returns null when the model is not available or fails. */
    @Suppress("UNCHECKED_CAST")
    @Synchronized
    fun detect(ctx: Context, bmp: Bitmap): List<Det>? {
        if (!ready(ctx)) return null
        val s = session ?: return null
        val e = env ?: return null
        return try {
            val w = bmp.width
            val h = bmp.height
            val scale = minOf(SIZE.toFloat() / w, SIZE.toFloat() / h)
            val nw = Math.round(w * scale)
            val nh = Math.round(h * scale)
            val dx = (SIZE - nw) / 2
            val dy = (SIZE - nh) / 2

            // Letterbox to 640x640 with grey borders, like the training pipeline.
            val boxed = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(boxed)
            canvas.drawColor(Color.rgb(114, 114, 114))
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bmp, null, Rect(dx, dy, dx + nw, dy + nh), paint)
            val pixels = IntArray(SIZE * SIZE)
            boxed.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
            boxed.recycle()

            val plane = SIZE * SIZE
            val data = FloatArray(3 * plane)
            for (i in 0 until plane) {
                val p = pixels[i]
                data[i] = Color.red(p) / 255f
                data[plane + i] = Color.green(p) / 255f
                data[2 * plane + i] = Color.blue(p) / 255f
            }

            val tensor = OnnxTensor.createTensor(
                e, FloatBuffer.wrap(data), longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())
            )
            val inputName = s.inputNames.first()
            var output: Array<FloatArray>? = null
            tensor.use { t ->
                s.run(mapOf(inputName to t)).use { result ->
                    output = (result[0].value as Array<Array<FloatArray>>)[0]
                }
            }
            val raw = output ?: return null

            // Output is [4 + classes, anchors] (channel first). Accept the transposed layout too.
            val channelFirst = raw.size < raw[0].size
            val channels = if (channelFirst) raw.size else raw[0].size
            val anchors = if (channelFirst) raw[0].size else raw.size
            val classes = channels - 4
            if (classes <= 0) return null

            fun v(c: Int, a: Int): Float = if (channelFirst) raw[c][a] else raw[a][c]

            val cands = ArrayList<Det>()
            for (a in 0 until anchors) {
                var best = -1
                var bestScore = 0f
                for (c in 0 until classes) {
                    val sc = v(4 + c, a)
                    if (sc > bestScore) {
                        bestScore = sc
                        best = c
                    }
                }
                if (best < 0 || bestScore < MIN_SCORE) continue
                val name = names.getOrNull(best) ?: continue
                if (name.isBlank()) continue
                val cx = v(0, a)
                val cy = v(1, a)
                val bw = v(2, a)
                val bh = v(3, a)
                // Back to the coordinates of the original photo.
                val left = ((cx - bw / 2f) - dx) / scale
                val top = ((cy - bh / 2f) - dy) / scale
                val right = ((cx + bw / 2f) - dx) / scale
                val bottom = ((cy + bh / 2f) - dy) / scale
                val adjusted = if (name in generic) bestScore * 0.6f else bestScore
                cands.add(Det(name, adjusted, left, top, right, bottom))
            }
            nms(cands).take(MAX_RESULTS)
        } catch (t: Throwable) {
            null
        }
    }

    /** Class-agnostic non-maximum suppression: the best-scoring box wins over overlapping ones. */
    private fun nms(dets: List<Det>): List<Det> {
        val sorted = dets.sortedByDescending { it.score }.take(200)
        val kept = ArrayList<Det>()
        for (d in sorted) {
            if (kept.none { iou(it, d) > IOU }) kept.add(d)
        }
        return kept
    }

    fun iou(a: Det, b: Det): Float {
        val l = maxOf(a.left, b.left)
        val t = maxOf(a.top, b.top)
        val r = minOf(a.right, b.right)
        val bt = minOf(a.bottom, b.bottom)
        val inter = maxOf(0f, r - l) * maxOf(0f, bt - t)
        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        val union = areaA + areaB - inter
        return if (union <= 0f) 0f else inter / union
    }
}
