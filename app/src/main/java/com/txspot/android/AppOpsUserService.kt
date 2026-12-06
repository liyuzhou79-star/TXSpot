package com.txspot.android

import android.app.AppOpsManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shizuku UserService that reads fine-location AppOps records
 * (v1.0.35). Runs in the shell user process started by Shizuku,
 * which holds GET_APP_OPS_STATS; the app process does not.
 *
 * This is NOT an Android component: it is started by the
 * Shizuku server with app_process from the APK, so it needs
 * no Manifest entry (but it does need an R8 keep rule, see
 * proguard-rules.pro).
 *
 * Shizuku v13 tries the Context constructor first and falls
 * back to the no-arg one on older versions. Without a Context
 * there is no AppOpsManager to query, so the service reports
 * "no_context" and the caller degrades.
 */
class AppOpsUserService : IAppOpsService.Stub {

    private val context: Context?

    constructor() : super() {
        context = null
    }

    constructor(context: Context) : super() {
        this.context = context
    }

    /**
     * Shizuku UserService destroy convention: unbinding does
     * not kill the process, so the service exits itself.
     */
    override fun destroy() {
        System.exit(0)
    }

    override fun getFineLocationOpsJson(): String {
        val ctx = context
            ?: return JSONObject().apply { put("error", "no_context") }.toString()
        return try {
            val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val packages = appOps.getPackagesForOps(
                intArrayOf(AppOpsManager.OP_FINE_LOCATION)
            ) ?: emptyList()
            val ops = JSONArray()
            for (pkg in packages) {
                var last = 0L
                for (entry in pkg.ops) {
                    if (entry.op == AppOpsManager.OP_FINE_LOCATION) {
                        last = maxOf(last, entry.time)
                    }
                }
                if (last > 0L) {
                    ops.put(
                        JSONObject().apply {
                            put("package", pkg.packageName)
                            put("last", last)
                        }
                    )
                }
            }
            JSONObject().apply { put("ops", ops) }.toString()
        } catch (_: SecurityException) {
            JSONObject().apply { put("error", "permission") }.toString()
        } catch (_: Exception) {
            JSONObject().apply { put("error", "error") }.toString()
        }
    }
}
