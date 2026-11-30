package com.basira.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

object LocationHelper {
    private const val PER_PROVIDER_TIMEOUT_MS = 9000L

    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Calls back on the main thread with a recent location, or null if none could be found. */
    @SuppressLint("MissingPermission")
    fun getLocation(ctx: Context, callback: (Location?) -> Unit) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val fine = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        // GPS only with precise permission; the network provider is the fallback (and works indoors).
        val order = if (fine) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER)
        }
        val enabled = order.filter {
            try {
                lm.isProviderEnabled(it)
            } catch (e: Exception) {
                false
            }
        }
        var best: Location? = null
        for (p in enabled) {
            try {
                val l = lm.getLastKnownLocation(p)
                val cur = best
                if (l != null && (cur == null || l.time > cur.time)) best = l
            } catch (e: SecurityException) {
                // provider not permitted (approximate location only): try the next one
            }
        }
        val last = best
        if (last != null && System.currentTimeMillis() - last.time < 60_000) {
            callback(last)
            return
        }
        if (enabled.isEmpty()) {
            callback(last)
            return
        }
        val done = AtomicBoolean(false)
        val finish: (Location?) -> Unit = { l -> if (done.compareAndSet(false, true)) callback(l) }
        request(lm, ctx, enabled, 0, last, finish)
    }

    /** Tries the providers one after the other; a provider that gives nothing in time hands over to the next. */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun request(
        lm: LocationManager,
        ctx: Context,
        providers: List<String>,
        index: Int,
        fallback: Location?,
        finish: (Location?) -> Unit
    ) {
        if (index >= providers.size) {
            finish(fallback)
            return
        }
        val provider = providers[index]
        val advanced = AtomicBoolean(false)

        fun next(l: Location?) {
            if (l != null) {
                finish(l)
            } else if (advanced.compareAndSet(false, true)) {
                request(lm, ctx, providers, index + 1, fallback, finish)
            }
        }

        Handler(Looper.getMainLooper()).postDelayed({ next(null) }, PER_PROVIDER_TIMEOUT_MS)
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(ctx)) { l -> next(l) }
            } else {
                lm.requestSingleUpdate(provider, object : LocationListener {
                    override fun onLocationChanged(location: Location) { next(location) }
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }, Looper.getMainLooper())
            }
        } catch (e: SecurityException) {
            next(null)
        }
    }
}
