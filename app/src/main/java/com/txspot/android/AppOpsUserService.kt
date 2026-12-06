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
 *
 * Why reflection: AppOpsManager.getPackagesForOps,
 * OP_FINE_LOCATION, PackageOps and OpEntry are all @hide /
 * @SystemApi — they exist in the framework at runtime but
 * are NOT in the public SDK (android.jar), so direct calls
 * fail CI compilation. The Shizuku README states the
 * UserService process "has no non-SDK API restrictions",
 * so reflection on these members is allowed here — and
 * only here. The app process itself must never do this.
 * The int[] overload is tried first (all API levels), the
 * String[] overload second (API 30+, in case the int one
 * was ever removed); both filter server-side to fine
 * location only, so the returned entries need no op check.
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
            val entries = readFineLocationOps(appOps)
                ?: return JSONObject().apply { put("error", "error") }.toString()
            val ops = JSONArray()
            for (entry in entries) {
                ops.put(
                    JSONObject().apply {
                        put("package", entry.packageName)
                        put("last", entry.lastAtMillis)
                    }
                )
            }
            JSONObject().apply { put("ops", ops) }.toString()
        } catch (_: SecurityException) {
            JSONObject().apply { put("error", "permission") }.toString()
        } catch (_: Exception) {
            JSONObject().apply { put("error", "error") }.toString()
        }
    }

    /**
     * All packages that used fine location, with their most
     * recent access time. Null when the read path itself is
     * missing on this Android version (a failure, not "no
     * records"); empty when the read worked and nothing was
     * recorded. A server-side permission denial is rethrown
     * as SecurityException so the caller can say so.
     */
    private fun readFineLocationOps(appOps: AppOpsManager): List<AppOpsEntry>? {
        val managerClass = AppOpsManager::class.java
        // int[] overload first: present on every API level.
        try {
            val method = managerClass.getMethod(
                "getPackagesForOps", IntArray::class.java
            )
            val op = managerClass.getField("OP_FINE_LOCATION").getInt(null)
            val result = method.invoke(appOps, intArrayOf(op)) as? List<*>
            return parsePackages(result ?: emptyList<Any?>())
        } catch (e: Exception) {
            unwrapSecurity(e)?.let { throw it }
        }
        // String[] overload second (API 30+), in case the
        // int one was ever removed on a future version.
        try {
            val method = managerClass.getMethod(
                "getPackagesForOps", Array<String>::class.java
            )
            val result = method.invoke(
                appOps, arrayOf(AppOpsManager.OPSTR_FINE_LOCATION)
            ) as? List<*>
            return parsePackages(result ?: emptyList<Any?>())
        } catch (e: Exception) {
            unwrapSecurity(e)?.let { throw it }
        }
        return null
    }

    /** A SecurityException anywhere in the cause chain. */
    private fun unwrapSecurity(t: Throwable): SecurityException? {
        var cur: Throwable? = t
        while (cur != null) {
            if (cur is SecurityException) return cur
            cur = cur.cause
        }
        return null
    }

    /** PackageOps -> (package, latest access time), time > 0 only. */
    private fun parsePackages(packages: List<*>): List<AppOpsEntry> {
        val out = ArrayList<AppOpsEntry>()
        for (pkg in packages) {
            if (pkg == null) continue
            val pkgClass = pkg.javaClass
            val name = runCatching {
                pkgClass.getMethod("getPackageName").invoke(pkg) as? String
            }.getOrNull() ?: continue
            val ops = runCatching {
                pkgClass.getMethod("getOps").invoke(pkg) as? List<*>
            }.getOrNull() ?: continue
            var last = 0L
            for (entry in ops) {
                if (entry == null) continue
                val time = runCatching {
                    entry.javaClass.getMethod("getTime").invoke(entry) as? Long
                }.getOrNull() ?: 0L
                last = maxOf(last, time)
            }
            if (last > 0L) out.add(AppOpsEntry(name, last))
        }
        return out
    }
}
