package com.basira.assistant

import android.content.Context

/** Turns an [Analysis] into sentences in the chosen language. [ctx] must be an activity (language-wrapped). */
object Narrator {
    class WalkAlert(val hazard: Boolean, val text: String, val signature: String)

    private fun dirText(ctx: Context, dir: Int): String = ctx.getString(
        when (dir) {
            -1 -> R.string.dir_left
            1 -> R.string.dir_right
            else -> R.string.dir_ahead
        }
    )

    private fun distText(ctx: Context, dist: Int): String = ctx.getString(
        when (dist) {
            0 -> R.string.dist_very_close
            1 -> R.string.dist_close
            else -> R.string.dist_far
        }
    )

    private fun nameOf(ctx: Context, label: String?, fallback: Int): String =
        if (label == null) ctx.getString(fallback) else Vocab.name(ctx, label)

    private fun itemSentence(ctx: Context, i: Item): String =
        ctx.getString(
            R.string.item_fmt,
            nameOf(ctx, i.label, R.string.item_unknown),
            dirText(ctx, i.dir),
            distText(ctx, i.dist)
        )

    /** Full description for the "describe" screen. */
    fun describe(ctx: Context, a: Analysis): String {
        val parts = ArrayList<String>()
        if (a.dark) parts.add(ctx.getString(R.string.describe_dark))
        // The sky says nothing useful to a walking person: mention it only when it is all there is.
        val usable = a.scene.filter { !Vocab.isNoise(it) }
        var names = usable.filter { !Vocab.isSky(it) }.take(5).map { Vocab.name(ctx, it) }.distinct()
        if (names.isEmpty() && a.items.isEmpty()) {
            names = usable.take(2).map { Vocab.name(ctx, it) }.distinct()
        }
        if (names.isNotEmpty()) {
            parts.add(ctx.getString(R.string.describe_scene, names.joinToString(Lang.separator(ctx))))
        }
        val seen = HashSet<String>()
        for (i in a.items) {
            if (seen.add(i.label + "|" + i.dir)) parts.add(itemSentence(ctx, i))
        }
        if (a.text.isNotEmpty()) parts.add(ctx.getString(R.string.describe_text, a.text))
        if (parts.isEmpty() || (a.dark && parts.size == 1)) {
            parts.add(ctx.getString(R.string.describe_nothing))
        }
        return parts.joinToString(" ")
    }

    private fun isHazard(i: Item): Boolean {
        val label = i.label
        // Sky, ground and the like cannot be bumped into.
        if (label != null && Vocab.isBackground(label)) return false
        val vehicle = label != null && Vocab.isHazard(label)
        // Something big in the middle of the picture is in the way, whatever it is.
        return (i.dir == 0 && i.dist <= 1) || (vehicle && i.area >= 0.08f)
    }

    /** Short alert for walk mode, or null when nothing worth saying was seen. */
    fun walk(ctx: Context, a: Analysis): WalkAlert? {
        val danger = a.items.firstOrNull { isHazard(it) }
        if (danger != null) {
            val text = ctx.getString(
                R.string.hazard_fmt,
                nameOf(ctx, danger.label, R.string.walk_obstacle),
                dirText(ctx, danger.dir),
                distText(ctx, danger.dist)
            )
            return WalkAlert(true, text, "H:" + danger.label + danger.dir + danger.dist)
        }
        if (a.scene.any { it.equals("stairs", ignoreCase = true) }) {
            return WalkAlert(true, ctx.getString(R.string.walk_stairs), "H:stairs")
        }
        val shown = a.items.take(2)
        if (shown.isEmpty()) return null
        val text = shown.joinToString(" ") { itemSentence(ctx, it) }
        return WalkAlert(false, text, "I:" + shown.joinToString("|") { it.label + it.dir })
    }
}
