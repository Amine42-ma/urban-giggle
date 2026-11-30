package com.basira.assistant

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Text-to-speech wrapper. Speaks in the chosen language. The done callback always runs on the main thread. */
class Speaker(context: Context) {
    private class Pending(val text: String, val done: (() -> Unit)?)

    private val main = Handler(Looper.getMainLooper())
    private val callbacks = ConcurrentHashMap<String, () -> Unit>()
    private val pending = mutableListOf<Pending>()
    private var ready = false
    private var failed = false
    private var counter = 0
    private var langCode: String = Lang.code(context)
    private val tts: TextToSpeech =
        TextToSpeech(context.applicationContext) { status -> main.post { onInit(status) } }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            failed = true
            flushPending()
            return
        }
        applyLanguage()
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { complete(utteranceId, true) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { complete(utteranceId, true) }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { complete(utteranceId, false) }
        })
        ready = true
        flushPending()
    }

    private fun applyLanguage() {
        val result = tts.setLanguage(Locale.forLanguageTag(langCode))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            // No voice for this language on the phone: fall back so the app still works.
            tts.setLanguage(Locale.ENGLISH)
        }
    }

    /** Changes the voice language for the next sentences ("ar" or "fr"). */
    fun setLanguage(code: String) {
        langCode = code
        if (ready) applyLanguage()
    }

    private fun complete(id: String?, run: Boolean) {
        if (id == null) return
        val cb = callbacks.remove(id) ?: return
        if (run) main.post { cb() }
    }

    private fun flushPending() {
        val items = pending.toList()
        pending.clear()
        items.forEach { speak(it.text, false, it.done) }
    }

    fun speak(text: String, flush: Boolean = true, done: (() -> Unit)? = null) {
        if (failed) {
            if (done != null) main.post { done() }
            return
        }
        if (!ready) {
            pending.add(Pending(text, done))
            return
        }
        val id = "u" + counter++
        if (done != null) callbacks[id] = done
        // The engine refuses very long texts.
        tts.speak(text.take(3500), if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
    }

    fun isSpeaking(): Boolean = ready && tts.isSpeaking

    fun stop() {
        pending.clear()
        callbacks.clear()
        if (ready) tts.stop()
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }
}
