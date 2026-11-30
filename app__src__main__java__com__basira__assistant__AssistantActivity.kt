package com.basira.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.io.IOException
import java.util.concurrent.Executors

class AssistantActivity : BaseActivity() {
    private lateinit var speaker: Speaker
    private lateinit var status: TextView
    private var recognizer: SpeechRecognizer? = null
    private val io = Executors.newSingleThreadExecutor()
    private var lastSpoken = ""
    private var failures = 0
    private var active = true
    private var stoppedOnce = false
    private var notFound: String? = null

    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) greetAndListen() else say(getString(R.string.assistant_need_mic)) { finish() }
        }

    private val locPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) whereAmI()
            else say(getString(R.string.need_location)) { listenNow() }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_assistant)
        status = findViewById(R.id.status)
        speaker = Speaker(this)
        findViewById<View>(R.id.talk).setOnClickListener { listenNow() }
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            say(getString(R.string.assistant_unavailable)) { finish() }
        } else if (hasMic) {
            greetAndListen()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun say(text: String, then: (() -> Unit)? = null) {
        lastSpoken = text
        status.text = text
        speaker.speak(text, true, then)
    }

    private fun greetAndListen() {
        say(getString(R.string.assistant_ready)) { listenNow() }
    }

    private fun listenNow() {
        if (!active) return
        speaker.stop()
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                status.text = getString(R.string.assistant_listening)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onError(error: Int) {
                if (error == SpeechRecognizer.ERROR_CLIENT) return
                retry(getString(R.string.assistant_not_heard))
            }
            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                if (list.isNotEmpty()) status.text = list[0]
                if (!handleAny(list)) retry(getString(R.string.assistant_not_understood))
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Lang.recognizerTag(this@AssistantActivity))
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        r.startListening(intent)
    }

    private fun retry(message: String) {
        failures++
        if (failures >= 2) {
            failures = 0
            say(message + " " + getString(R.string.assistant_tap))
        } else {
            say(message) { listenNow() }
        }
    }

    private fun handleAny(list: List<String>): Boolean {
        notFound = null
        for (t in list) {
            if (handle(t)) {
                failures = 0
                return true
            }
        }
        val nf = notFound
        if (nf != null) {
            failures = 0
            say(getString(R.string.assistant_not_found, nf)) { listenNow() }
            return true
        }
        return false
    }

    private fun onlyFillers(token: String, fillers: Set<String>): Boolean =
        AppLauncher.normalize(token).split(" ").all { it.isEmpty() || it in fillers }

    /** Words after the first one, without filler words at the start (and polite words at the end). */
    private fun restOf(raw: String, leading: Set<String>, trailing: Set<String>): String =
        raw.trim().split(Regex("\\s+")).drop(1)
            .dropWhile { onlyFillers(it, leading) }
            .dropLastWhile { onlyFillers(it, trailing) }
            .joinToString(" ")

    private fun handle(raw: String): Boolean {
        val text = AppLauncher.normalize(raw)
        val words = text.split(" ").filter { it.isNotEmpty() }
        if (words.isEmpty()) return false
        val first = words.first()

        if (first in OPEN) {
            val matchName = words.drop(1).filter { it !in FILLERS }.joinToString(" ")
            val shown = raw.trim().split(Regex("\\s+")).drop(1).joinToString(" ")
            if (matchName.isEmpty()) return false
            val intent = AppLauncher.find(this, matchName)
            if (intent == null) {
                if (notFound == null) notFound = shown
                return false
            }
            say(getString(R.string.assistant_opening, shown)) {
                if (!AppLauncher.start(this, intent)) {
                    say(getString(R.string.assistant_not_found, shown)) { listenNow() }
                }
            }
            return true
        }
        if (first in NAV) {
            val dest = restOf(raw, NAV_FILLERS, POLITE)
            if (dest.isEmpty()) return false
            navigateTo(dest)
            return true
        }
        if (first in SEARCH) {
            val query = restOf(raw, SEARCH_FILLERS, POLITE)
            if (query.isEmpty()) return false
            search(query)
            return true
        }
        if (words.any { it in BACK }) {
            say(getString(R.string.assistant_back)) { finish() }
            return true
        }
        if (words.any { it in HELP }) {
            say(getString(R.string.assistant_help)) { listenNow() }
            return true
        }
        if (words.any { it in REPEAT }) {
            val previous = lastSpoken
            say(previous) { listenNow() }
            return true
        }
        if (words.any { it in LANGUAGE }) {
            speaker.stop()
            startActivity(Intent(this, SettingsActivity::class.java))
            return true
        }
        if (words.any { it in WALK } || WALK_PHRASES.any { text.contains(it) }) {
            speaker.stop()
            startActivity(Intent(this, WalkActivity::class.java))
            return true
        }
        if (WHERE_PHRASES.any { text.contains(it) }) {
            whereAmI()
            return true
        }
        if (words.any { it in DESCRIBE } || DESCRIBE_PHRASES.any { text.contains(it) }) {
            speaker.stop()
            startActivity(Intent(this, DescribeActivity::class.java))
            return true
        }
        return false
    }

    private fun search(query: String) {
        say(getString(R.string.search_searching, query))
        val lang = Lang.code(this)
        io.execute {
            val outcome = runCatching { WikiSearch.answer(lang, query) }
            runOnUiThread {
                if (active && !isDestroyed) searchDone(outcome)
            }
        }
    }

    private fun searchDone(outcome: Result<String?>) {
        outcome.onSuccess { found ->
            val text = found.orEmpty()
            if (text.isBlank()) say(getString(R.string.search_nothing)) { listenNow() }
            else say(text + " " + getString(R.string.search_source)) { listenNow() }
        }.onFailure { e ->
            val msg = if (e is IOException) R.string.err_network else R.string.err_generic
            say(getString(msg)) { listenNow() }
        }
    }

    private fun whereAmI() {
        if (!LocationHelper.hasPermission(this)) {
            locPermission.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            return
        }
        say(getString(R.string.where_locating))
        PlaceInfo.describe(this) { text ->
            if (active && !isDestroyed) say(text) { listenNow() }
        }
    }

    private fun navigateTo(dest: String) {
        val maps = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=" + Uri.encode(dest) + "&mode=w")
        ).setPackage("com.google.android.apps.maps")
        val generic = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(dest)))
        say(getString(R.string.nav_starting, dest)) {
            if (!AppLauncher.start(this, maps) && !AppLauncher.start(this, generic)) {
                say(getString(R.string.nav_failed)) { listenNow() }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        active = true
        // Back from another screen or app: the user hears silence, so start listening again.
        if (stoppedOnce) {
            stoppedOnce = false
            say(getString(R.string.assistant_listening)) { listenNow() }
        }
    }

    override fun onStop() {
        active = false
        stoppedOnce = true
        speaker.stop()
        recognizer?.destroy()
        recognizer = null
        super.onStop()
    }

    override fun onDestroy() {
        speaker.shutdown()
        io.shutdown()
        super.onDestroy()
    }

    private companion object {
        // All words are written in normalized form (see AppLauncher.normalize): lowercase, no accents.
        val OPEN = setOf(
            "افتح", "فتح", "شغل", "اطلق",
            "open", "launch", "start", "run",
            "ouvre", "ouvrir", "ouvrez", "lance", "lancer", "lancez", "demarre", "demarrer"
        )
        val NAV = setOf(
            "خذني", "وجهني", "ارشدني", "وصلني",
            "navigate", "directions", "take",
            "emmene", "emmenez", "guide", "guidez", "conduis", "itineraire", "navigue", "naviguer"
        )
        val NAV_FILLERS = setOf(
            "الي", "الى", "لي", "من", "نحو", "باتجاه", "فضلك",
            "to", "the", "me", "please",
            "vers", "a", "au", "aux", "la", "le", "les", "l", "moi", "jusqu", "chez", "svp"
        )
        val SEARCH = setOf(
            "ابحث", "ابحثي", "بحث",
            "search", "google", "look",
            "cherche", "chercher", "recherche", "rechercher", "renseigne"
        )
        val SEARCH_FILLERS = setOf(
            "لي", "عن", "ما", "هو", "هي", "ماذا", "من", "في", "فضلك",
            "about", "for", "on", "up", "me", "the", "what", "is", "who", "a", "an", "of", "please",
            "moi", "sur", "de", "du", "des", "d", "la", "le", "les", "l", "un", "une", "qui", "est",
            "quoi", "que", "qu", "ce", "c", "s", "il", "y", "vous", "pour", "au", "aux", "en", "svp"
        )
        val POLITE = setOf("please", "svp", "plait", "vous", "il", "s", "te", "فضلك", "من", "لي")
        val BACK = setOf(
            "رجوع", "ارجع", "خروج", "اخرج", "اغلاق",
            "back", "exit", "close", "quit",
            "retour", "retourne", "quitter", "quitte", "fermer", "ferme", "sortir", "arrete", "stop"
        )
        val HELP = setOf("مساعده", "ساعدني", "help", "aide", "aidez", "aider")
        val REPEAT = setOf("كرر", "اعد", "اعاده", "repeat", "repete", "repeter", "repetez", "encore")
        val LANGUAGE = setOf("لغه", "language", "langue", "langage")
        val WALK = setOf("مشي", "امشي", "walk", "walking", "marche", "marcher")
        val WALK_PHRASES = listOf("وضع المشي", "walk mode", "mode marche")
        val WHERE_PHRASES = listOf(
            "اين انا", "مكاني", "موقعي", "حولي",
            "where am i", "my location", "around me", "near me",
            "ou suis je", "ou je suis", "ma position", "ma localisation", "autour de moi", "dans quelle rue"
        )
        val DESCRIBE = setOf("صف", "وصف", "describe", "decris", "decrire", "decrit")
        val DESCRIBE_PHRASES = listOf(
            "ما امامي", "ماذا امامي", "ماذا يوجد",
            "in front", "what do you see", "what is this", "look at",
            "devant moi", "qu est ce qu il y a", "que vois tu", "qu est ce que tu vois", "regarde"
        )
        val FILLERS = setOf(
            "تطبيق", "برنامج", "لي", "من", "فضلك",
            "app", "application", "the", "please", "my",
            "appli", "l", "le", "la", "les", "mon", "ma", "moi", "svp", "plait", "vous", "s", "il", "te", "d", "du", "de"
        )
    }
}
