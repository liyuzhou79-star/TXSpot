package com.txspot.android

/**
 * Which of the two resume gates is closed (v1.0.6). Pure:
 * the home screen's resume-failed guide card decides from
 * this which fix buttons to show.
 */
data class ClosedResumeGates(
    /** TXSpot is no longer the mock location app. */
    val mockMissing: Boolean,
    /** The location permission was taken back. */
    val locationMissing: Boolean
)

/**
 * Null when both gates are open and a feed may resume;
 * otherwise which gate is closed. At least one flag is
 * always true when the result is non-null.
 */
fun closedResumeGates(
    mockSelected: Boolean,
    locationGranted: Boolean
): ClosedResumeGates? {
    if (mockSelected && locationGranted) return null
    return ClosedResumeGates(
        mockMissing = !mockSelected,
        locationMissing = !locationGranted
    )
}
