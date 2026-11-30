package com.basira.assistant

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** The language chosen by the user (Arabic or French) and helpers to apply it everywhere. */
object Lang {
    const val AR = "ar"
    const val FR = "fr"

    fun isChosen(ctx: Context): Boolean = Prefs.lang(ctx).isNotEmpty()

    /** The language in use. Before the first choice it follows the phone: French on a French phone, else Arabic. */
    fun code(ctx: Context): String = when (Prefs.lang(ctx)) {
        FR -> FR
        AR -> AR
        else -> if (Locale.getDefault().language == FR) FR else AR
    }

    fun set(ctx: Context, code: String) {
        Prefs.setLang(ctx, if (code == FR) FR else AR)
    }

    /** Separator between spoken list items. */
    fun separator(ctx: Context): String = if (code(ctx) == AR) "، " else ", "

    /** Language tag for the speech recognizer. */
    fun recognizerTag(ctx: Context): String = if (code(ctx) == FR) "fr-FR" else "ar"

    /** The same context, but its resources use the chosen language. Also sets the default locale. */
    fun wrap(base: Context): Context {
        val locale = Locale.forLanguageTag(code(base))
        Locale.setDefault(locale)
        return forLocale(base, locale)
    }

    /** The same context with resources in a given language. Does not change the saved choice. */
    fun forCode(base: Context, code: String): Context = forLocale(base, Locale.forLanguageTag(code))

    private fun forLocale(base: Context, locale: Locale): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
