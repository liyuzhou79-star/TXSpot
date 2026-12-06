package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Test

/** The audit page's Shizuku gate (v1.0.34 F2). */
class ShizukuGateTest {

    @Test
    fun notInstalledWinsOverEverything() {
        assertEquals(
            ShizukuGateState.NOT_INSTALLED,
            shizukuGateState(
                installed = false, binderAlive = true,
                authorized = true, preV11 = true
            )
        )
    }

    @Test
    fun installedButNoBinderIsNotRunning() {
        assertEquals(
            ShizukuGateState.NOT_RUNNING,
            shizukuGateState(
                installed = true, binderAlive = false,
                authorized = false, preV11 = false
            )
        )
    }

    @Test
    fun staleAuthorizedFlagWithoutBinderIsNotRunning() {
        // A leftover "authorized" from an earlier run must
        // never open the page when the service is dead.
        assertEquals(
            ShizukuGateState.NOT_RUNNING,
            shizukuGateState(
                installed = true, binderAlive = false,
                authorized = true, preV11 = false
            )
        )
    }

    @Test
    fun binderAliveUnauthorizedIsNotAuthorized() {
        assertEquals(
            ShizukuGateState.NOT_AUTHORIZED,
            shizukuGateState(
                installed = true, binderAlive = true,
                authorized = false, preV11 = false
            )
        )
    }

    @Test
    fun binderAliveAuthorizedIsAuthorized() {
        assertEquals(
            ShizukuGateState.AUTHORIZED,
            shizukuGateState(
                installed = true, binderAlive = true,
                authorized = true, preV11 = false
            )
        )
    }

    @Test
    fun preV11IsUnsupportedEvenWhenAuthorized() {
        assertEquals(
            ShizukuGateState.UNSUPPORTED,
            shizukuGateState(
                installed = true, binderAlive = true,
                authorized = true, preV11 = true
            )
        )
    }
}
