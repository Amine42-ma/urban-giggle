package com.basira.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

/** Walk mode: looks through the camera every few seconds (on the phone, no internet) and warns about obstacles. */
class WalkActivity : BaseActivity() {
    private lateinit var speaker: Speaker
    private lateinit var preview: PreviewView
    private lateinit var status: TextView
    private lateinit var toggle: Button
    private var imageCapture: ImageCapture? = null
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val tick = Runnable { runTick() }
    private var running = true
    @Volatile private var inFlight = false
    private var failures = 0
    private var lastSignature = ""
    private var lastHazardAt = 0L
    private var lastInfoAt = 0L
    private var hazardActive = false

    private val camPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else speaker.speak(getString(R.string.describe_need_camera))
        }

    private val locPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) whereAmI() else speaker.speak(getString(R.string.need_location))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_walk)
        preview = findViewById(R.id.preview)
        status = findViewById(R.id.status)
        toggle = findViewById(R.id.btnToggle)
        speaker = Speaker(this)
        toggle.setOnClickListener { toggleRunning() }
        findViewById<View>(R.id.btnWhere).setOnClickListener { whereAmI() }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            camPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider = future.get()
                val previewUseCase = Preview.Builder().build()
                previewUseCase.setSurfaceProvider(preview.surfaceProvider)
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, previewUseCase, capture)
                imageCapture = capture
                speaker.speak(getString(R.string.walk_start))
                schedule(4000)
            } catch (e: Exception) {
                speaker.speak(getString(R.string.camera_error))
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun schedule(ms: Long) {
        main.removeCallbacks(tick)
        if (running) main.postDelayed(tick, ms)
    }

    private fun runTick() {
        if (!running) return
        val ic = imageCapture
        if (ic == null || inFlight) {
            schedule(1000)
            return
        }
        inFlight = true
        ic.takePicture(io, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val outcome: Result<Narrator.WalkAlert?> = runCatching {
                    val analysis = SceneAnalyzer.analyze(this@WalkActivity, ImageUtil.toBitmap(image, 512), false, 4)
                    Narrator.walk(this@WalkActivity, analysis)
                }
                runOnUiThread {
                    inFlight = false
                    if (!isDestroyed) {
                        handleResult(outcome)
                        schedule(INTERVAL_MS)
                    }
                }
            }

            override fun onError(exception: ImageCaptureException) {
                runOnUiThread {
                    inFlight = false
                    schedule(2000)
                }
            }
        })
    }

    private fun handleResult(outcome: Result<Narrator.WalkAlert?>) {
        outcome.onSuccess { alert ->
            failures = 0
            val now = SystemClock.elapsedRealtime()
            if (alert == null) {
                if (hazardActive) {
                    hazardActive = false
                    lastSignature = ""
                    status.text = getString(R.string.walk_clear)
                    speaker.speak(getString(R.string.walk_clear))
                }
                return@onSuccess
            }
            status.text = alert.text
            if (alert.hazard) {
                hazardActive = true
                // A warning interrupts anything being said. The same warning repeats every 8 seconds while it lasts.
                if (alert.signature != lastSignature || now - lastHazardAt > 8000) {
                    lastSignature = alert.signature
                    lastHazardAt = now
                    speaker.speak(alert.text)
                }
            } else {
                // Ordinary descriptions never cut off speech in progress and are not repeated.
                if (alert.signature != lastSignature && !speaker.isSpeaking() && now - lastInfoAt > 10000) {
                    lastSignature = alert.signature
                    lastInfoAt = now
                    speaker.speak(alert.text)
                }
            }
        }.onFailure {
            failures++
            if (failures == 1 || failures % 5 == 0) speaker.speak(getString(R.string.err_generic))
        }
    }

    private fun updateToggle() {
        toggle.setText(if (running) R.string.btn_pause else R.string.btn_resume)
    }

    private fun toggleRunning() {
        running = !running
        updateToggle()
        if (running) {
            speaker.speak(getString(R.string.walk_resumed))
            schedule(1500)
        } else {
            main.removeCallbacks(tick)
            speaker.speak(getString(R.string.walk_paused))
        }
    }

    private fun whereAmI() {
        if (!LocationHelper.hasPermission(this)) {
            locPermission.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            return
        }
        speaker.speak(getString(R.string.where_locating))
        PlaceInfo.describe(this) { text ->
            if (!isDestroyed) {
                status.text = text
                speaker.speak(text)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> { whereAmI(); true }
            KeyEvent.KEYCODE_VOLUME_DOWN -> { toggleRunning(); true }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onStart() {
        super.onStart()
        if (running) schedule(1500)
    }

    override fun onStop() {
        main.removeCallbacks(tick)
        speaker.stop()
        super.onStop()
    }

    override fun onDestroy() {
        speaker.shutdown()
        io.shutdown()
        super.onDestroy()
    }

    private companion object {
        const val INTERVAL_MS = 4000L
    }
}
