package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Permission audit (v1.0.11 F4). */
class PermissionAuditTest {

    @Test
    fun emptyRecordsHaveSixZeroRows() {
        val records = emptyAuditRecords()
        assertEquals(AUDIT_PERMISSION_IDS, records.map { it.id })
        records.forEach {
            assertEquals(0, it.requests)
            assertEquals(0, it.granted)
            assertEquals(0, it.denied)
            assertEquals(0L, it.lastRequestAtMillis)
            assertFalse(it.lastGranted)
            assertFalse(it.pending)
        }
    }

    @Test
    fun recordGrantedAndDenied() {
        var records = emptyAuditRecords()
        records = recordAuditRequest(records, AUDIT_PERMISSION_LOCATION, true, 1000L)
        records = recordAuditRequest(records, AUDIT_PERMISSION_LOCATION, false, 2000L)
        val row = records.first { it.id == AUDIT_PERMISSION_LOCATION }
        assertEquals(2, row.requests)
        assertEquals(1, row.granted)
        assertEquals(1, row.denied)
        assertEquals(2000L, row.lastRequestAtMillis)
        assertFalse(row.lastGranted)
        assertFalse(row.pending)
        // Other rows untouched.
        assertEquals(0, records.first { it.id == AUDIT_PERMISSION_MEDIA }.requests)
    }

    @Test
    fun recordPendingThenResolve() {
        var records = emptyAuditRecords()
        // A settings page was opened: outcome unknown yet.
        records = recordAuditRequest(records, AUDIT_PERMISSION_OVERLAY, null, 1000L)
        var row = records.first { it.id == AUDIT_PERMISSION_OVERLAY }
        assertEquals(1, row.requests)
        assertEquals(0, row.granted)
        assertEquals(0, row.denied)
        assertTrue(row.pending)
        // Back from settings: the live state says granted.
        records = resolveAuditOutcome(records, AUDIT_PERMISSION_OVERLAY, true, 2000L)
        row = records.first { it.id == AUDIT_PERMISSION_OVERLAY }
        assertEquals(1, row.requests)
        assertEquals(1, row.granted)
        assertEquals(0, row.denied)
        assertTrue(row.lastGranted)
        assertFalse(row.pending)
    }

    @Test
    fun resolveNonPendingIsNoop() {
        val records = emptyAuditRecords()
        val resolved = resolveAuditOutcome(records, AUDIT_PERMISSION_BATTERY, true, 1000L)
        assertEquals(records, resolved)
    }

    @Test
    fun recordUnknownIdIsNoop() {
        val records = emptyAuditRecords()
        assertEquals(
            records,
            recordAuditRequest(records, "not_a_permission", true, 1000L)
        )
    }

    @Test
    fun recordsRoundTrip() {
        var records = emptyAuditRecords()
        records = recordAuditRequest(records, AUDIT_PERMISSION_LOCATION, true, 1000L)
        records = recordAuditRequest(records, AUDIT_PERMISSION_MEDIA, null, 2000L)
        assertEquals(records, decodeAuditRecords(encodeAuditRecords(records)))
    }

    @Test
    fun decodeBadJsonGivesZeroRows() {
        assertEquals(emptyAuditRecords(), decodeAuditRecords("not json"))
        assertEquals(emptyAuditRecords(), decodeAuditRecords(""))
    }

    @Test
    fun decodePartialJsonFillsMissingRows() {
        val decoded = decodeAuditRecords(
            "[{\"id\":\"location\",\"requests\":3,\"granted\":2,\"denied\":1," +
                "\"last\":5000,\"lastGranted\":false,\"pending\":false}]"
        )
        assertEquals(AUDIT_PERMISSION_IDS, decoded.map { it.id })
        val row = decoded.first { it.id == AUDIT_PERMISSION_LOCATION }
        assertEquals(3, row.requests)
        assertEquals(2, row.granted)
        assertEquals(1, row.denied)
        assertEquals(5000L, row.lastRequestAtMillis)
        assertEquals(0, decoded.first { it.id == AUDIT_PERMISSION_MEDIA }.requests)
    }

    @Test
    fun gateEventsNewestFirst() {
        var events = emptyList<AuditGateEvent>()
        events = recordGateEvent(events, AUDIT_GATE_MOCK_MISSING, AUDIT_TRIGGER_START, 1000L)
        events = recordGateEvent(events, AUDIT_GATE_LOCATION_MISSING, AUDIT_TRIGGER_TIMER, 2000L)
        assertEquals(2, events.size)
        assertEquals(AUDIT_GATE_LOCATION_MISSING, events[0].kind)
        assertEquals(AUDIT_TRIGGER_TIMER, events[0].trigger)
        assertEquals(2000L, events[0].atMillis)
        assertEquals(AUDIT_GATE_MOCK_MISSING, events[1].kind)
    }

    @Test
    fun gateEventsCappedAtFifty() {
        var events = emptyList<AuditGateEvent>()
        repeat(AUDIT_MAX_EVENTS + 10) { i ->
            events = recordGateEvent(
                events, AUDIT_GATE_OVERLAY_BLOCKED, AUDIT_TRIGGER_BALL, 1000L + i
            )
        }
        assertEquals(AUDIT_MAX_EVENTS, events.size)
        // The newest survives; the oldest ten fell off.
        assertEquals(1000L + AUDIT_MAX_EVENTS + 9, events[0].atMillis)
        assertEquals(1000L + 10, events.last().atMillis)
    }

    @Test
    fun gateEventsRoundTrip() {
        var events = emptyList<AuditGateEvent>()
        events = recordGateEvent(
            events, AUDIT_GATE_OVERLAY_BLOCKED, AUDIT_TRIGGER_BALL, 1000L,
            "WindowNotShown"
        )
        events = recordGateEvent(events, AUDIT_GATE_MOCK_MISSING, AUDIT_TRIGGER_RESUME, 2000L)
        assertEquals(events, decodeGateEvents(encodeGateEvents(events)))
        assertEquals("WindowNotShown", events[1].detail)
    }

    @Test
    fun decodeGateEventsBadJsonIsEmpty() {
        assertEquals(emptyList<AuditGateEvent>(), decodeGateEvents("not json"))
        assertEquals(emptyList<AuditGateEvent>(), decodeGateEvents(""))
    }
}
