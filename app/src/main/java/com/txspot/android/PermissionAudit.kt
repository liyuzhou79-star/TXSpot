package com.txspot.android

import org.json.JSONArray
import org.json.JSONObject

/** Permission audit (v1.0.11 F4). Pure logic, no Android imports. */

/** Permission ids shown on the audit page. */
const val AUDIT_PERMISSION_LOCATION = "location"
const val AUDIT_PERMISSION_NOTIFICATION = "notification"
const val AUDIT_PERMISSION_MEDIA = "media"
const val AUDIT_PERMISSION_OVERLAY = "overlay"
const val AUDIT_PERMISSION_EXACT_ALARM = "exact_alarm"
const val AUDIT_PERMISSION_BATTERY = "battery"

val AUDIT_PERMISSION_IDS: List<String> = listOf(
    AUDIT_PERMISSION_LOCATION,
    AUDIT_PERMISSION_NOTIFICATION,
    AUDIT_PERMISSION_MEDIA,
    AUDIT_PERMISSION_OVERLAY,
    AUDIT_PERMISSION_EXACT_ALARM,
    AUDIT_PERMISSION_BATTERY
)

/** Gate-blocked event kinds. */
const val AUDIT_GATE_MOCK_MISSING = "mock_missing"
const val AUDIT_GATE_LOCATION_MISSING = "location_missing"
const val AUDIT_GATE_OVERLAY_BLOCKED = "overlay_blocked"
const val AUDIT_GATE_EXACT_ALARM_MISSING = "exact_alarm_missing"

/** What the user was doing when the gate closed. */
const val AUDIT_TRIGGER_START = "start"
const val AUDIT_TRIGGER_TIMER = "timer"
const val AUDIT_TRIGGER_RESUME = "resume"
const val AUDIT_TRIGGER_BALL = "ball"

/** Blocked events kept, newest first. */
const val AUDIT_MAX_EVENTS = 50

/**
 * One permission's request counts.
 *
 * `pending` means the request went out (a settings page
 * was opened) and the outcome has not been read back
 * yet: the next resume read resolves it. Launcher
 * callbacks know the outcome at once, so they never
 * leave a record pending.
 */
data class PermissionAuditRecord(
    val id: String,
    val requests: Int,
    val granted: Int,
    val denied: Int,
    val lastRequestAtMillis: Long,
    val lastGranted: Boolean,
    val pending: Boolean = false
)

/** One time a gate closed on the user. */
data class AuditGateEvent(
    val kind: String,
    val trigger: String,
    val atMillis: Long,
    val detail: String = ""
)

/** Zeroed rows for every permission id, in page order. */
fun emptyAuditRecords(): List<PermissionAuditRecord> =
    AUDIT_PERMISSION_IDS.map {
        PermissionAuditRecord(it, 0, 0, 0, 0L, false, false)
    }

/**
 * Record one request. `granted` null means the outcome
 * is not known yet (a settings page was opened): the
 * row stays pending until [resolveAuditOutcome] reads
 * the live state back.
 */
fun recordAuditRequest(
    records: List<PermissionAuditRecord>,
    id: String,
    granted: Boolean?,
    nowMillis: Long
): List<PermissionAuditRecord> {
    var found = false
    val out = records.map { record ->
        if (record.id != id) return@map record
        found = true
        if (granted == null) {
            record.copy(
                requests = record.requests + 1,
                lastRequestAtMillis = nowMillis,
                pending = true
            )
        } else {
            record.copy(
                requests = record.requests + 1,
                granted = record.granted + if (granted) 1 else 0,
                denied = record.denied + if (granted) 0 else 1,
                lastRequestAtMillis = nowMillis,
                lastGranted = granted,
                pending = false
            )
        }
    }
    if (!found) return records
    return out
}

/** Resolve a pending row from the live state read back on resume. */
fun resolveAuditOutcome(
    records: List<PermissionAuditRecord>,
    id: String,
    grantedNow: Boolean,
    nowMillis: Long
): List<PermissionAuditRecord> =
    records.map { record ->
        if (record.id != id || !record.pending) return@map record
        record.copy(
            granted = record.granted + if (grantedNow) 1 else 0,
            denied = record.denied + if (grantedNow) 0 else 1,
            lastGranted = grantedNow,
            pending = false
        )
    }

fun encodeAuditRecords(records: List<PermissionAuditRecord>): String {
    val arr = JSONArray()
    records.forEach { r ->
        arr.put(
            JSONObject().apply {
                put("id", r.id)
                put("requests", r.requests)
                put("granted", r.granted)
                put("denied", r.denied)
                put("last", r.lastRequestAtMillis)
                put("lastGranted", r.lastGranted)
                put("pending", r.pending)
            }
        )
    }
    return arr.toString()
}

fun decodeAuditRecords(json: String): List<PermissionAuditRecord> {
    val rows = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "")
            if (id.isEmpty()) return@mapNotNull null
            PermissionAuditRecord(
                id = id,
                requests = o.optInt("requests", 0),
                granted = o.optInt("granted", 0),
                denied = o.optInt("denied", 0),
                lastRequestAtMillis = o.optLong("last", 0L),
                lastGranted = o.optBoolean("lastGranted", false),
                pending = o.optBoolean("pending", false)
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
    // Fill in ids that have no row yet (first run, or an
    // older build): every permission shows on the page.
    return AUDIT_PERMISSION_IDS.map { id ->
        rows.firstOrNull { it.id == id }
            ?: PermissionAuditRecord(id, 0, 0, 0, 0L, false, false)
    } + rows.filter { it.id !in AUDIT_PERMISSION_IDS }
}

/** Prepend one blocked event, newest first, capped. */
fun recordGateEvent(
    events: List<AuditGateEvent>,
    kind: String,
    trigger: String,
    nowMillis: Long,
    detail: String = ""
): List<AuditGateEvent> =
    (listOf(AuditGateEvent(kind, trigger, nowMillis, detail)) + events)
        .take(AUDIT_MAX_EVENTS)

fun encodeGateEvents(events: List<AuditGateEvent>): String {
    val arr = JSONArray()
    events.forEach { e ->
        arr.put(
            JSONObject().apply {
                put("kind", e.kind)
                put("trigger", e.trigger)
                put("at", e.atMillis)
                put("detail", e.detail)
            }
        )
    }
    return arr.toString()
}

fun decodeGateEvents(json: String): List<AuditGateEvent> {
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val kind = o.optString("kind", "")
            if (kind.isEmpty()) return@mapNotNull null
            AuditGateEvent(
                kind = kind,
                trigger = o.optString("trigger", AUDIT_TRIGGER_START),
                atMillis = o.optLong("at", 0L),
                detail = o.optString("detail", "")
            )
        }.take(AUDIT_MAX_EVENTS)
    } catch (_: Exception) {
        emptyList()
    }
}
