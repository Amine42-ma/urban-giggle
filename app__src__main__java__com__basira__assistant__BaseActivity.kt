package com.basira.assistant

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatActivity

/** Every screen extends this so that texts and layout direction follow the chosen language. */
open class BaseActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Lang.wrap(newBase))
    }

    // AppCompat can replace our locale with the system one; keep ours (only the night mode is taken from it).
    override fun applyOverrideConfiguration(overrideConfiguration: Configuration?) {
        if (overrideConfiguration != null) {
            val uiMode = overrideConfiguration.uiMode
            overrideConfiguration.setTo(baseContext.resources.configuration)
            overrideConfiguration.uiMode = uiMode
        }
        super.applyOverrideConfiguration(overrideConfiguration)
    }
}
