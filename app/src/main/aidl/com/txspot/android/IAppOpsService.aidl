package com.txspot.android;

/**
 * AppOps read service, run under the shell user by Shizuku
 * (v1.0.35). The app process itself cannot read other apps'
 * AppOps records (GET_APP_OPS_STATS is a signature-level
 * permission), but the shell user holds it, so this runs in
 * the Shizuku UserService process instead of in the app.
 *
 * destroy() is the Shizuku UserService destroy convention:
 * the process is not killed on unbind, so the service must
 * clean up and exit itself. Its transaction code is fixed
 * by the Shizuku API (16777114).
 */
interface IAppOpsService {
    void destroy() = 16777114;

    /**
     * One fine-location AppOps sample as JSON:
     * {"ops":[{"package":"com.example","last":1730000000000}]}
     * or {"error":"no_context"|"permission"|"error"}.
     * "last" is AppOpsManager's last access time (millis);
     * only packages with last > 0 are included. The caller
     * (app process) resolves display names itself.
     */
    String getFineLocationOpsJson() = 1;
}
