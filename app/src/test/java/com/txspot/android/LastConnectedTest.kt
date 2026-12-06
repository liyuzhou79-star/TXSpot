package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LastConnectedTest {

    private val point = LocationPoint(1.369369, 103.849478)
    private val otherPoint = LocationPoint(39.9042, 116.4074)
    private val stops = listOf(
        LocationPoint(1.369369, 103.849478),
        LocationPoint(1.370000, 103.850000),
        LocationPoint(1.371000, 103.851000)
    )

    private fun pointRecord(name: String? = "Home") = LastConnectedRecord(
        kind = LAST_CONNECTED_POINT,
        name = name,
        id = "",
        points = listOf(point),
        speedMps = 0.0,
        endMode = END_STOP,
        disguise = DisguiseSettings()
    )

    private fun routeRecord() = LastConnectedRecord(
        kind = LAST_CONNECTED_ROUTE,
        name = "Evening walk",
        id = "route-1",
        points = stops,
        speedMps = 1.4,
        endMode = END_STOP,
        disguise = DisguiseSettings()
    )

    private fun marksRecord() = LastConnectedRecord(
        kind = LAST_CONNECTED_MARKS,
        name = "Tour",
        id = "template-1",
        points = stops,
        speedMps = 1.4,
        endMode = END_LOOP,
        disguise = DisguiseSettings(dwellSeconds = 20)
    )

    @Test
    fun roundTrip_point_keepsNameAndPoint() {
        val record = pointRecord()
        val back = LastConnectedRecord.fromJson(record.toJson())
        assertEquals(record, back)
        assertEquals(point, back!!.displayPoint())
    }

    @Test
    fun roundTrip_route_keepsStopsSpeedAndName() {
        val record = routeRecord()
        val back = LastConnectedRecord.fromJson(record.toJson())
        assertEquals(record, back)
        assertEquals(stops.first(), back!!.displayPoint())
    }

    @Test
    fun roundTrip_marks_keepsDisguise() {
        val record = marksRecord()
        val back = LastConnectedRecord.fromJson(record.toJson())
        assertEquals(record, back)
        assertEquals(20, back!!.disguise.dwellSeconds)
        assertEquals(stops.first(), back.displayPoint())
    }

    @Test
    fun fromJson_badKind_isNull() {
        val json = pointRecord().toJson().replace("\"point\"", "\"orbit\"")
        assertNull(LastConnectedRecord.fromJson(json))
    }

    @Test
    fun fromJson_routeWithOneStop_isNull() {
        val record = routeRecord().copy(points = listOf(point))
        assertNull(LastConnectedRecord.fromJson(record.toJson()))
    }

    @Test
    fun fromJson_emptyPoints_isNull() {
        val json = """{"kind":"point","name":"Home","id":"","points":"[]","speedMps":0,"endMode":"stop","disguise":{}}"""
        assertNull(LastConnectedRecord.fromJson(json))
    }

    @Test
    fun fromJson_garbage_isNull() {
        assertNull(LastConnectedRecord.fromJson("not json at all"))
        assertNull(LastConnectedRecord.fromJson(""))
    }

    @Test
    fun merge_samePoint_keepsOldName() {
        val merged = mergeLastConnectedPoint(pointRecord("Home"), point, null)
        assertEquals("Home", merged.name)
    }

    @Test
    fun merge_otherPoint_takesNewName() {
        val merged = mergeLastConnectedPoint(pointRecord("Home"), otherPoint, "Office")
        assertEquals("Office", merged.name)
        assertEquals(otherPoint, merged.displayPoint())
    }

    @Test
    fun merge_otherPointWithoutName_nameIsNull() {
        val merged = mergeLastConnectedPoint(pointRecord("Home"), otherPoint, null)
        assertNull(merged.name)
        assertEquals(otherPoint, merged.displayPoint())
    }

    @Test
    fun merge_noExisting_usesGivenName() {
        val merged = mergeLastConnectedPoint(null, point, "Home")
        assertEquals("Home", merged.name)
        assertTrue(merged.kind == LAST_CONNECTED_POINT)
    }
}
