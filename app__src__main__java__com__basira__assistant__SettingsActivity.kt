package com.basira.assistant

import android.content.Intent
import android.os.Bundle
import android.view.View

/** Language choice: Arabic (top button) or French (bottom button). Also shown on the first launch. */
class SettingsActivity : BaseActivity() {
    private lateinit var speaker: Speaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        speaker = Speaker(this)
        findViewById<View>(R.id.btnArabic).setOnClickListener { choose(Lang.AR) }
        findViewById<View>(R.id.btnFrench).setOnClickListener { choose(Lang.FR) }
        if (savedInstanceState == null) announce()
    }

    /** Speaks the instructions in Arabic, then in French, whatever language is currently selected. */
    private fun announce() {
        val ar = Lang.forCode(this, Lang.AR).getString(R.string.lang_prompt)
        val fr = Lang.forCode(this, Lang.FR).getString(R.string.lang_prompt)
        speaker.setLanguage(Lang.AR)
        speaker.speak(ar) {
            speaker.setLanguage(Lang.FR)
            speaker.speak(fr, false)
        }
    }

    private fun choose(code: String) {
        Lang.set(this, code)
        // Restart from the main screen so every screen picks up the new language.
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    override fun onStop() {
        speaker.stop()
        super.onStop()
    }

    override fun onDestroy() {
        speaker.shutdown()
        super.onDestroy()
    }
}
