package com.basira.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/** Tells the user where they are: street, area and nearby named places (free OpenStreetMap services, no key). */
object PlaceInfo {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private val overpassServers = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    private val arTypes = mapOf(
        "restaurant" to "مطعم", "cafe" to "مقهى", "pharmacy" to "صيدلية", "bank" to "بنك",
        "mosque" to "مسجد", "hospital" to "مستشفى", "clinic" to "عيادة", "school" to "مدرسة",
        "supermarket" to "سوبرماركت", "bakery" to "مخبزة", "fuel" to "محطة وقود", "atm" to "صراف آلي",
        "bus_stop" to "موقف حافلة", "park" to "حديقة", "hotel" to "فندق", "post_office" to "مكتب بريد",
        "fast_food" to "وجبات سريعة", "convenience" to "بقالة", "clothes" to "محل ملابس",
        "place_of_worship" to "مكان عبادة", "marketplace" to "سوق", "university" to "جامعة",
        "college" to "كلية", "police" to "شرطة", "townhall" to "بلدية", "library" to "مكتبة",
        "doctors" to "طبيب", "dentist" to "طبيب أسنان", "butcher" to "جزار", "hairdresser" to "حلاق",
        "kindergarten" to "روضة"
    )

    private val frTypes = mapOf(
        "restaurant" to "restaurant", "cafe" to "café", "pharmacy" to "pharmacie", "bank" to "banque",
        "mosque" to "mosquée", "hospital" to "hôpital", "clinic" to "clinique", "school" to "école",
        "supermarket" to "supermarché", "bakery" to "boulangerie", "fuel" to "station-service",
        "atm" to "distributeur de billets", "bus_stop" to "arrêt de bus", "park" to "parc", "hotel" to "hôtel",
        "post_office" to "bureau de poste", "fast_food" to "restauration rapide", "convenience" to "épicerie",
        "clothes" to "magasin de vêtements", "place_of_worship" to "lieu de culte", "marketplace" to "marché",
        "university" to "université", "college" to "collège", "police" to "police", "townhall" to "mairie",
        "library" to "bibliothèque", "doctors" to "médecin", "dentist" to "dentiste", "butcher" to "boucherie",
        "hairdresser" to "coiffeur", "kindergarten" to "école maternelle"
    )

    private fun typeName(code: String, kind: String): String {
        val readable = kind.replace('_', ' ')
        return when (code) {
            Lang.AR -> arTypes[kind] ?: readable
            Lang.FR -> frTypes[kind] ?: readable
            else -> readable
        }
    }

    /** Calls onText on the main thread with a sentence describing the current place. */
    fun describe(ctx: Context, onText: (String) -> Unit) {
        // The application context knows nothing of the chosen language, so wrap it.
        val app = Lang.wrap(ctx.applicationContext)
        val code = Lang.code(ctx)
        LocationHelper.getLocation(ctx) { loc ->
            if (loc == null) {
                onText(app.getString(R.string.where_unknown))
            } else {
                io.execute {
                    val text = try {
                        build(app, code, loc.latitude, loc.longitude)
                    } catch (e: Exception) {
                        app.getString(R.string.where_error)
                    }
                    main.post { onText(text) }
                }
            }
        }
    }

    private fun build(ctx: Context, code: String, lat: Double, lon: Double): String {
        val sep = if (code == Lang.AR) "، " else ", "
        val parts = mutableListOf<String>()
        val place = try {
            reverse(code, sep, lat, lon)
        } catch (e: Exception) {
            ""
        }
        if (place.isNotEmpty()) parts.add(ctx.getString(R.string.where_street, place))
        val near = nearby(code, lat, lon)
        if (near.isNotEmpty()) parts.add(ctx.getString(R.string.where_nearby, near.joinToString(sep)))
        if (parts.isEmpty()) return ctx.getString(R.string.where_error)
        return parts.joinToString(" ")
    }

    private fun reverse(code: String, sep: String, lat: Double, lon: Double): String {
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&addressdetails=1&lat=$lat&lon=$lon"
        val json = JSONObject(httpGet(url, code, 12000))
        val a = json.optJSONObject("address")
        if (a != null) {
            val road = a.optString("road")
            val area = listOf("neighbourhood", "suburb", "quarter", "city_district")
                .map { a.optString(it) }.firstOrNull { it.isNotEmpty() }.orEmpty()
            val city = listOf("city", "town", "village", "municipality")
                .map { a.optString(it) }.firstOrNull { it.isNotEmpty() }.orEmpty()
            val joined = listOf(road, area, city).filter { it.isNotEmpty() }.joinToString(sep)
            if (joined.isNotEmpty()) return joined
        }
        return json.optString("display_name")
    }

    private fun nearby(code: String, lat: Double, lon: Double): List<String> {
        val q = "[out:json][timeout:10];nwr(around:150,$lat,$lon)[name];out tags 40;"
        val encoded = URLEncoder.encode(q, "UTF-8")
        for (server in overpassServers) {
            try {
                val body = httpGet("$server?data=$encoded", code, 15000)
                return parseNearby(code, body)
            } catch (e: Exception) {
                // try the next server
            }
        }
        return emptyList()
    }

    private fun parseNearby(code: String, body: String): List<String> {
        val els = JSONObject(body).getJSONArray("elements")
        val out = LinkedHashSet<String>()
        for (i in 0 until els.length()) {
            val tags = els.getJSONObject(i).optJSONObject("tags") ?: continue
            // Prefer the name written in the chosen language when OpenStreetMap has it.
            val name = tags.optString("name:$code").ifEmpty { tags.optString("name") }
            if (name.isEmpty()) continue
            val kind = listOf("amenity", "shop", "tourism", "leisure", "public_transport")
                .map { tags.optString(it) }.firstOrNull { it.isNotEmpty() } ?: continue
            out.add(typeName(code, kind) + " " + name)
            if (out.size >= 6) break
        }
        return out.toList()
    }

    private fun httpGet(url: String, code: String, timeout: Int): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = timeout
            c.readTimeout = timeout
            c.setRequestProperty("User-Agent", "Basira/2.0 (Android accessibility app)")
            c.setRequestProperty("Accept-Language", code)
            if (c.responseCode !in 200..299) throw IOException("HTTP " + c.responseCode)
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
