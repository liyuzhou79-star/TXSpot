package com.txspot.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Cache size math (v1.0.16 F1): the numbers the pages show, without touching Android. */
class CacheSizeTest {

    private fun tempDir(prefix: String): File =
        File.createTempFile(prefix, "").let {
            it.delete()
            it.mkdir()
            it
        }

    @Test
    fun emptyDirIsZero() {
        val dir = tempDir("txspot-cache-empty")
        try {
            assertEquals(0L, dirSizeBytes(dir))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun missingDirIsZero() {
        assertEquals(0L, dirSizeBytes(File("/nonexistent-txspot-dir-xyz")))
    }

    @Test
    fun nestedFilesAreSummed() {
        val dir = tempDir("txspot-cache-nested")
        try {
            File(dir, "a.bin").writeBytes(ByteArray(100))
            val sub = File(dir, "sub").apply { mkdirs() }
            File(sub, "b.bin").writeBytes(ByteArray(250))
            File(sub, "c.bin").writeBytes(ByteArray(50))
            assertEquals(400L, dirSizeBytes(dir))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun formatZero() {
        assertEquals("0.0", formatCacheMb(0))
    }

    @Test
    fun formatMegabytes() {
        assertEquals("1.5", formatCacheMb(1_572_864))
    }

    @Test
    fun formatGigabytes() {
        assertTrue(formatCacheMb(2_147_483_648).startsWith("2048.0"))
    }
}
