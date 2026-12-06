package com.txspot.android

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Process
import android.os.SystemClock

/**
 * The mock location feed itself. This is the part that talks to
 * Android's test-provider API — the same mechanism Fake Traveler
 * uses, and the same one Android leaves open for developer
 * testing. No root, no Xposed, no Shizuku.
 *
 * The providers fed are GPS + network, and the fused provider
 * too on Android 12 and later (Fake Traveler does the same:
 * without the fused provider, apps that read the fused
 * provider would see the real point).
 *
 * Hard limit, by Android's design: every point fed here is
 * marked as mocked. Apps that check the flag can tell.
 */
object MockManager {

    /** Has the user picked this app as the mock location app? */
    fun isMockAppSelected(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return ops.checkOpNoThrow(
            AppOpsManager.OPSTR_MOCK_LOCATION,
            Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    private fun providerNames(): List<String> {
        val names = mutableListOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            names.add(LocationManager.FUSED_PROVIDER)
        }
        return names
    }

    @SuppressLint("MissingPermission")
    fun start(context: Context, point: LocationPoint): MockFeedResult {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        for (name in providerNames()) {
            try {
                addTestProvider(manager, name)
                manager.setTestProviderEnabled(name, true)
            } catch (_: Exception) {
                // One provider failing must not kill the others.
            }
        }
        return setLocation(context, point)
    }

    @SuppressLint("MissingPermission")
    fun setLocation(context: Context, point: LocationPoint): MockFeedResult {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val ok = mutableListOf<String>()
        val failed = mutableMapOf<String, String>()
        for (name in providerNames()) {
            try {
                val location = Location(name).apply {
                    latitude = point.latitude
                    longitude = point.longitude
                    altitude = 0.0
                    accuracy = 5f
                    speed = 0f
                    time = System.currentTimeMillis()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                }
                manager.setTestProviderLocation(name, location)
                ok.add(name)
            } catch (e: Exception) {
                // A provider that is not set up is skipped.
                // Only the exception class is kept (v1.0.33
                // F3): no message, no stack, no coordinates.
                failed[name] = e.javaClass.simpleName
            }
        }
        return MockFeedResult(ok, failed)
    }

    fun stop(context: Context) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        for (name in providerNames()) {
            try {
                manager.setTestProviderEnabled(name, false)
            } catch (_: Exception) {
            }
            try {
                manager.removeTestProvider(name)
            } catch (_: Exception) {
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun addTestProvider(manager: LocationManager, name: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val properties = ProviderProperties.Builder()
                .setHasNetworkRequirement(false)
                .setHasSatelliteRequirement(name == LocationManager.GPS_PROVIDER)
                .setHasCellRequirement(false)
                .setHasMonetaryCost(false)
                .setHasAltitudeSupport(true)
                .setHasSpeedSupport(true)
                .setHasBearingSupport(true)
                .setPowerUsage(Criteria.POWER_LOW)
                .setAccuracy(Criteria.ACCURACY_FINE)
                .build()
            manager.addTestProvider(name, properties)
        } else {
            manager.addTestProvider(
                name,
                false,
                name == LocationManager.GPS_PROVIDER,
                false,
                false,
                true,
                true,
                true,
                Criteria.POWER_LOW,
                Criteria.ACCURACY_FINE
            )
        }
    }
}
