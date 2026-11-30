package com.basira.assistant

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.text.Normalizer

/** Finds a phone app (system role or installed app) from a spoken name, in Arabic or French. */
object AppLauncher {
    private class Candidate(val names: List<String>, val intent: Intent)

    // Spoken names for popular apps, by package.
    private val aliases: Map<String, List<String>> = mapOf(
        "com.whatsapp" to listOf("واتساب", "واتس اب", "whatsapp", "whats app"),
        "com.whatsapp.w4b" to listOf("واتساب للاعمال", "whatsapp business"),
        "com.android.chrome" to listOf("كروم", "chrome", "جوجل كروم"),
        "com.google.android.youtube" to listOf("يوتيوب", "youtube"),
        "com.google.android.apps.maps" to listOf("خرائط جوجل", "خرائط", "google maps", "maps"),
        "com.google.android.gm" to listOf("جيميل", "gmail"),
        "com.facebook.katana" to listOf("فيسبوك", "فيس بوك", "facebook"),
        "com.facebook.orca" to listOf("ماسنجر", "messenger"),
        "com.instagram.android" to listOf("انستغرام", "انستجرام", "انستا", "instagram"),
        "org.telegram.messenger" to listOf("تيليجرام", "تلغرام", "تليجرام", "telegram"),
        "com.zhiliaoapp.musically" to listOf("تيك توك", "tiktok", "tik tok"),
        "com.snapchat.android" to listOf("سناب شات", "سناب", "snapchat"),
        "com.twitter.android" to listOf("تويتر", "اكس", "twitter"),
        "com.android.vending" to listOf("متجر بلاي", "بلاي ستور", "جوجل بلاي", "play store", "google play"),
        "com.google.android.apps.photos" to listOf("صور جوجل", "google photos"),
        "com.spotify.music" to listOf("سبوتيفاي", "spotify"),
        "com.google.android.apps.translate" to listOf("الترجمة", "مترجم", "translate", "traduction", "traducteur")
    )

    private fun selector(category: String): Intent =
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)

    // Built-in roles: work with whatever default app the phone brand provides.
    private fun roles(): List<Candidate> = listOf(
        Candidate(listOf("الهاتف", "اتصال", "اتصل", "phone", "dialer", "call", "telephone", "appeler"), Intent(Intent.ACTION_DIAL)),
        Candidate(listOf("الكاميرا", "كاميرا", "camera", "appareil photo", "appareil"), Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        Candidate(listOf("الرسائل", "رسائل", "messages", "sms", "texts"), selector(Intent.CATEGORY_APP_MESSAGING)),
        Candidate(listOf("جهات الاتصال", "الاسماء", "contacts", "repertoire"), selector(Intent.CATEGORY_APP_CONTACTS)),
        Candidate(listOf("الاعدادات", "اعدادات", "settings", "parametres", "reglages"), Intent(Settings.ACTION_SETTINGS)),
        Candidate(listOf("المنبه", "الساعة", "alarm", "clock", "reveil", "horloge", "alarme"), Intent(AlarmClock.ACTION_SHOW_ALARMS)),
        Candidate(listOf("المتصفح", "browser", "internet", "navigateur"), selector(Intent.CATEGORY_APP_BROWSER)),
        Candidate(listOf("الخرائط", "الخريطة", "maps", "map", "cartes", "plans"), selector(Intent.CATEGORY_APP_MAPS)),
        Candidate(listOf("البريد", "الايميل", "email", "mail", "courriel", "e mail"), selector(Intent.CATEGORY_APP_EMAIL)),
        Candidate(listOf("المعرض", "الصور", "gallery", "photos", "galerie"), selector(Intent.CATEGORY_APP_GALLERY)),
        Candidate(listOf("الحاسبة", "الالة الحاسبة", "calculator", "calculatrice"), selector(Intent.CATEGORY_APP_CALCULATOR)),
        Candidate(listOf("التقويم", "calendar", "agenda", "calendrier"), selector(Intent.CATEGORY_APP_CALENDAR))
    )

    /**
     * Lowercase, drop accents and Arabic diacritics, unify a few Arabic letter variants,
     * drop punctuation and the leading "ال".
     */
    fun normalize(s: String): String {
        val decomposed = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        val sb = StringBuilder()
        for (ch in decomposed) {
            when {
                ch.category == CharCategory.NON_SPACING_MARK -> {}
                ch == '\u0640' -> {}
                ch == 'ى' -> sb.append('ي')
                ch == 'ة' -> sb.append('ه')
                ch.isLetterOrDigit() -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.toString().split(" ").filter { it.isNotEmpty() }
            .joinToString(" ") { if (it.startsWith("ال") && it.length > 4) it.substring(2) else it }
    }

    private fun score(name: String, target: String): Int = when {
        name.isEmpty() -> 0
        name == target -> 3
        minOf(name.length, target.length) >= 3 && (name.contains(target) || target.contains(name)) -> 2
        else -> 0
    }

    /** Returns the intent that opens the best match for the spoken name, or null. */
    fun find(ctx: Context, spoken: String): Intent? {
        val target = normalize(spoken)
        if (target.length < 2) return null
        val candidates = ArrayList<Candidate>()
        candidates.addAll(roles())
        val pm = ctx.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in pm.queryIntentActivities(launcher, 0)) {
            val pkg = ri.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg) ?: continue
            val names = mutableListOf(ri.loadLabel(pm).toString())
            names.addAll(aliases[pkg].orEmpty())
            candidates.add(Candidate(names, launch))
        }
        var best: Candidate? = null
        var bestScore = 0
        for (c in candidates) {
            val s = c.names.maxOf { score(normalize(it), target) }
            if (s > bestScore) {
                best = c
                bestScore = s
            }
        }
        return best?.intent
    }

    fun start(ctx: Context, intent: Intent): Boolean = try {
        ctx.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }
}
