package com.torbox.manager.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatTest {
    @Test fun byteValuesRetainUnitsAndDirectionIsolation() {
        assertEquals("\u20660 B\u2069", formatBytes(0))
        assertEquals("\u20661.00 KB\u2069", formatBytes(1024))
        assertEquals("\u20661.00 GB\u2069", formatBytes(1024L * 1024L * 1024L))
    }

    @Test fun etaAndSpeedRepresentMissingValues() {
        assertEquals("—", formatEta(0))
        assertEquals("1h 1m", formatEta(3661))
        assertEquals("—", formatSpeed(0))
    }

    @Test fun episodeRecognitionDistinguishesOrdinaryTitles() {
        assertTrue(isTvShow("Example S01E02"))
        assertTrue(isTvShow("Example 1x03"))
        assertFalse(isTvShow("Example 2024"))
    }

    @Test fun metadataIsExtractedOnlyWhenPresent() {
        assertEquals("2024", extractYear("Example 2024"))
        assertEquals("1080p", extractQuality("Example 1080p"))
        assertEquals("2160p", extractQuality("Example 4K"))
        assertNull(extractYear("Example"))
        assertNull(extractQuality("Example"))
    }
}
