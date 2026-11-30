package com.basira.assistant

import android.content.Context

/** Tiny wrapper around SharedPreferences. Only the chosen language is stored; there are no keys or accounts. */
object Prefs {
    private const val FILE = "basira"
    private const val KEY_LANG = "lang"

    /** "ar", "fr", or "" if the user has not chosen yet. */
    fun lang(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_LANG, "") ?: ""

    fun setLang(ctx: Context, code: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_LANG, code).commit()
    }
}
