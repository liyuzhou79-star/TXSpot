# Project specific ProGuard rules. v0.1.0 has no reflection or
# native entry points, so nothing needs keeping beyond the defaults.

# v1.0.35: AppOpsUserService is started by the Shizuku server
# with app_process, by class name, from the APK — R8 would
# strip it as unused code, and the AIDL Stub with it.
-keep class com.txspot.android.AppOpsUserService { *; }
-keep class com.txspot.android.IAppOpsService* { *; }