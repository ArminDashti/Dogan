package com.dogan

import android.content.Context
import android.os.Build
import android.provider.Settings

/** Resolves a stable device identifier and a human-readable phone name. */
object DeviceIdentity {
    /** Returns the Android ID, or a package-scoped fallback when the ID is missing or invalid. */
    fun resolveDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        return if (!androidId.isNullOrBlank() && androidId != "9774d56d682e549c") {
            androidId
        } else {
            "dogan-${context.packageName}"
        }
    }

    /**
     * Returns the phone's own name (Settings → About phone), falling back to
     * manufacturer + model (e.g. "Samsung Galaxy A54") so the WebUI never has
     * to label a handset with its raw hex Android ID.
     */
    fun resolveDeviceName(context: Context): String {
        val deviceName = Settings.Global.getString(
            context.contentResolver,
            Settings.Global.DEVICE_NAME,
        )
        return formatPhoneName(deviceName, Build.MANUFACTURER, Build.MODEL)
    }

    internal fun formatPhoneName(deviceName: String?, manufacturer: String?, model: String?): String {
        val named = deviceName?.trim().orEmpty()
        if (named.isNotBlank() && !named.equals("android", ignoreCase = true)) {
            return named
        }
        val maker = manufacturer?.trim().orEmpty()
        val phoneModel = model?.trim().orEmpty()
        val combined = listOf(maker, phoneModel)
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .joinToString(" ")
        return combined.ifBlank { "Android phone" }
    }
}
