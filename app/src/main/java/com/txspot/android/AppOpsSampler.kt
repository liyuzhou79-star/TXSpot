package com.txspot.android

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import rikka.shizuku.Shizuku

/**
 * One fine-location AppOps sample via the Shizuku UserService
 * (v1.0.35). Binds, reads once, unbinds: the service process
 * is created for the sample and destroyed right after, nothing
 * is left running in the background.
 *
 * Failure reasons are fixed codes, never exception text:
 * "no_context" (service has no Context, Shizuku too old),
 * "permission" (shell may not read AppOps), "timeout"
 * (no connection in 10 seconds), "bind_failed" (binder gone
 * or gate not authorized), "error" (anything else).
 */
sealed interface AppOpsSampleResult {
    data class Ok(val entries: List<AppOpsEntry>) : AppOpsSampleResult
    data class Failed(val reason: String) : AppOpsSampleResult
}

object AppOpsSampler {

    private const val SAMPLE_TIMEOUT_MILLIS = 10_000L

    suspend fun sampleFineLocationOps(context: Context): AppOpsSampleResult {
        if (readShizukuState(context) != ShizukuGateState.AUTHORIZED) {
            return AppOpsSampleResult.Failed("bind_failed")
        }
        if (!Shizuku.pingBinder()) {
            return AppOpsSampleResult.Failed("bind_failed")
        }
        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, AppOpsUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("appops")
            .tag("AppOpsService")
            .version(BuildConfig.VERSION_CODE)
            .debuggable(BuildConfig.DEBUG)
        val connected = CompletableDeferred<IAppOpsService>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                if (service != null) {
                    connected.complete(IAppOpsService.Stub.asInterface(service))
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                // Binder died mid-sample; the timeout handles it.
            }
        }
        return try {
            Shizuku.bindUserService(args, connection)
            try {
                val service = withTimeoutOrNull(SAMPLE_TIMEOUT_MILLIS) {
                    connected.await()
                } ?: return AppOpsSampleResult.Failed("timeout")
                val json = withContext(Dispatchers.IO) {
                    service.getFineLocationOpsJson()
                }
                parseSampleJson(json)
            } finally {
                runCatching {
                    Shizuku.unbindUserService(args, connection, true)
                }
            }
        } catch (_: Exception) {
            AppOpsSampleResult.Failed("bind_failed")
        }
    }

    private fun parseSampleJson(json: String): AppOpsSampleResult {
        return try {
            val o = JSONObject(json)
            if (o.has("error")) {
                return AppOpsSampleResult.Failed(o.optString("error", "error"))
            }
            val arr = o.optJSONArray("ops") ?: return AppOpsSampleResult.Ok(emptyList())
            val entries = ArrayList<AppOpsEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val pkg = item.optString("package", "")
                val last = item.optLong("last", 0L)
                if (pkg.isEmpty() || last <= 0L) continue
                if (pkg == BuildConfig.APPLICATION_ID) continue
                entries.add(AppOpsEntry(packageName = pkg, lastAtMillis = last))
            }
            AppOpsSampleResult.Ok(entries)
        } catch (_: Exception) {
            AppOpsSampleResult.Failed("error")
        }
    }
}
