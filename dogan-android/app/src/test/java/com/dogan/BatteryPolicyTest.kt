package com.dogan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryPolicyTest {
    @Test
    fun cadenceSpecDefaults() {
        assertEquals(16_000L, BatteryPolicy.DEFAULT_IMAGE_INTERVAL_MS)
        assertEquals(128, BatteryPolicy.DEFAULT_PARAM_INTERVAL_SEC)
        assertEquals(16, BatteryPolicy.DEFAULT_UPLOAD_INTERVAL_SEC)
    }

    @Test
    fun cadenceFloorsClampStaleValuesUp() {
        // Stored/server-pushed values from before the spec must not pull
        // the phone back to sub-second polling.
        assertEquals(128, BatteryPolicy.normalizeTelemetryIntervalSec(1))
        assertEquals(128, BatteryPolicy.normalizeTelemetryIntervalSec(5))
        assertEquals(16_000L, BatteryPolicy.normalizeImageIntervalMs(1_000L))
        assertEquals(16, BatteryPolicy.normalizeUploadIntervalSec(2))
        assertEquals(128, BatteryPolicy.normalizeSensorIntervalSec(1))
        assertEquals(30, BatteryPolicy.normalizeSettingsSyncIntervalSec(15))
    }

    @Test
    fun settingsStoreNormalizersFollowPolicy() {
        assertEquals(128, SettingsStore.normalizeTelemetryIntervalSec(5))
        assertEquals(16_000L, SettingsStore.normalizeIntervalMs(5_000L))
        assertEquals(16, SettingsStore.normalizeUploadIntervalSec(2))
        assertEquals(128, SettingsStore.normalizeSensorIntervalSec(30))
    }

    @Test
    fun backoffGrowsAndCaps() {
        assertEquals(16_000L, BatteryPolicy.backoffMs(16_000L, 0))
        assertEquals(32_000L, BatteryPolicy.backoffMs(16_000L, 1))
        assertEquals(128_000L, BatteryPolicy.backoffMs(16_000L, 3))
        assertTrue(BatteryPolicy.backoffMs(16_000L, 20) <= BatteryPolicy.MAX_UPLOAD_BACKOFF_MS)
    }

    @Test
    fun imagePolicyDefaultsToAutoButHonorsOnDemand() {
        assertEquals(ImageUploadPolicy.AUTO, ImageUploadPolicy.fromStoredValue(null))
        assertEquals(ImageUploadPolicy.AUTO, ImageUploadPolicy.fromStoredValue("auto"))
        assertEquals(ImageUploadPolicy.ON_DEMAND, ImageUploadPolicy.fromStoredValue("on_demand"))
    }
}
