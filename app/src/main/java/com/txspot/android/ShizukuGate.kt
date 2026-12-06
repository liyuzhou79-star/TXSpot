package com.txspot.android

/** The audit page's Shizuku gate (v1.0.34 F2). Pure logic, no Android imports. */

/**
 * What the shield button finds when it looks for
 * Shizuku. Only AUTHORIZED opens the full audit page;
 * every other state shows the explanation page with a
 * pill that fits that state.
 */
enum class ShizukuGateState {
    /** The Shizuku app is not installed. */
    NOT_INSTALLED,

    /** Shizuku is installed, but its service is not running. */
    NOT_RUNNING,

    /** The service runs, but TXSpot has no authorization yet. */
    NOT_AUTHORIZED,

    /** The service runs and TXSpot is authorized. */
    AUTHORIZED,

    /** Pre-v11 Shizuku: a different permission model, unsupported. */
    UNSUPPORTED
}

/**
 * Pure: which gate state the four facts add up to. The
 * order is load-bearing — `preV11` is only meaningful
 * once the binder is alive (checkSelfPermission throws
 * without a binder), and "not installed" wins over
 * everything else, so callers must read the facts in
 * this order: installed, binder alive, pre-v11,
 * authorized. A missing binder with a stale "authorized"
 * flag still reads as NOT_RUNNING, never AUTHORIZED.
 */
fun shizukuGateState(
    installed: Boolean,
    binderAlive: Boolean,
    authorized: Boolean,
    preV11: Boolean
): ShizukuGateState = when {
    !installed -> ShizukuGateState.NOT_INSTALLED
    !binderAlive -> ShizukuGateState.NOT_RUNNING
    preV11 -> ShizukuGateState.UNSUPPORTED
    authorized -> ShizukuGateState.AUTHORIZED
    else -> ShizukuGateState.NOT_AUTHORIZED
}
