package com.basira.assistant

import android.os.Looper
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.concurrent.TimeUnit

/**
 * Offline English -> Arabic / French translation (Google ML Kit). It gives a name in the chosen language to
 * any word the vision models return, so the vocabulary is not limited to a hand-written list.
 * The two language packs (about 30 MB each) are downloaded once, over the internet; after that no internet is needed.
 */
object Translations {
    private val translators = HashMap<String, Translator>()
    private val cache = HashMap<String, String>()

    // After a failure (pack not downloaded yet) do not try again for a minute, so speech is never delayed twice.
    @Volatile private var retryAfter = 0L

    @Synchronized
    private fun translator(target: String): Translator = translators.getOrPut(target) {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(target)
                .build()
        )
    }

    /** Starts downloading the Arabic and French packs in the background if they are not on the phone yet. */
    fun prepare() {
        for (target in listOf(TranslateLanguage.ARABIC, TranslateLanguage.FRENCH)) {
            try {
                translator(target).downloadModelIfNeeded(DownloadConditions.Builder().build())
            } catch (e: Exception) {
                // No internet now: it will be tried again at the next start.
            }
        }
    }

    /** Blocking: call from a background thread. Returns null when the pack is missing or translation fails. */
    fun translate(en: String, french: Boolean): String? {
        val target = if (french) TranslateLanguage.FRENCH else TranslateLanguage.ARABIC
        val word = en.trim().lowercase()
        if (word.isEmpty()) return null
        val key = target + "|" + word
        val hit = synchronized(this) { cache[key] }
        if (hit != null) return hit
        // Never block the screen thread.
        if (Looper.myLooper() == Looper.getMainLooper()) return null
        if (System.currentTimeMillis() < retryAfter) return null
        return try {
            val out = Tasks.await(translator(target).translate(word), 3, TimeUnit.SECONDS)
            if (out.isNullOrBlank()) {
                null
            } else {
                synchronized(this) { cache[key] = out }
                out
            }
        } catch (e: Exception) {
            retryAfter = System.currentTimeMillis() + 60_000L
            null
        }
    }
}
