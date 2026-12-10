package com.dogan

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceIdentityTest {
    @Test
    fun prefersPhoneNameSetting() {
        assertEquals(
            "Armin's phone",
            DeviceIdentity.formatPhoneName(" Armin's phone ", "samsung", "SM-A546E"),
        )
    }

    @Test
    fun fallsBackToManufacturerAndModel() {
        assertEquals(
            "Samsung SM-A546E",
            DeviceIdentity.formatPhoneName(null, "Samsung", "SM-A546E"),
        )
        assertEquals(
            "Google Pixel 8",
            DeviceIdentity.formatPhoneName("android", "Google", "Pixel 8"),
        )
    }

    @Test
    fun fallsBackToGenericName() {
        assertEquals(
            "Android phone",
            DeviceIdentity.formatPhoneName("", "", ""),
        )
    }
}
