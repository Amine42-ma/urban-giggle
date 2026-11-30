package com.basira.assistant

import android.content.Intent
import android.os.Bundle
import android.view.View

class MainActivity : BaseActivity() {
    private lateinit var speaker: Speaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // First launch: let the user choose Arabic or French before anything else.
        if (!Lang.isChosen(this)) {
            startActivity(Intent(this, SettingsActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_main)
        Translations.prepare()
        speaker = Speaker(this)
        findViewById<View>(R.id.btnAssistant).setOnClickListener {
            startActivity(Intent(this, AssistantActivity::class.java))
        }
        findViewById<View>(R.id.btnDescribe).setOnClickListener {
            startActivity(Intent(this, DescribeActivity::class.java))
        }
        findViewById<View>(R.id.btnWalk).setOnClickListener {
            startActivity(Intent(this, WalkActivity::class.java))
        }
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        if (savedInstanceState == null) speaker.speak(getString(R.string.main_welcome))
    }

    override fun onStop() {
        if (::speaker.isInitialized) speaker.stop()
        super.onStop()
    }

    override fun onDestroy() {
        if (::speaker.isInitialized) speaker.shutdown()
        super.onDestroy()
    }
}
