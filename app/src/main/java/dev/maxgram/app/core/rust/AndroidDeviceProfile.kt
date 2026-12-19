package dev.maxgram.app.core.rust

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import dev.maxgram.app.core.prefs.AppSettings
import dev.maxgram.app.core.prefs.DeviceIdMode
import dev.maxgram.app.core.rust.uniffi.ResourceProfileDto
import dev.maxgram.app.core.rust.uniffi.UserAgentDto
import java.util.Locale
import java.util.TimeZone

object AndroidDeviceProfile {
    const val SDK_APP_VERSION = "26.45.0"
    const val SDK_BUILD_NUMBER = 6960

    fun buildUserAgent(context: Context): UserAgentDto {
        val deviceName = formatDeviceName(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
        )
        val osVersion = "Android ${Build.VERSION.RELEASE?.takeIf { it.isNotBlank() } ?: "14"}"
        val arch = Build.SUPPORTED_ABIS?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "arm64-v8a"
        val (dpi, widthPx, heightPx) = readDisplayMetrics(context)
        val screen = formatScreenSpec(dpi, widthPx, heightPx)
        val lang = Locale.getDefault().language.ifBlank { "ru" }
        val tz = TimeZone.getDefault().id.ifBlank { "Europe/Moscow" }

        return UserAgentDto(
            deviceType = "ANDROID",
            pushDeviceType = "GCM",
            appVersion = SDK_APP_VERSION,
            arch = arch,
            buildNumber = SDK_BUILD_NUMBER,
            osVersion = osVersion,
            locale = lang,
            deviceLocale = lang,
            deviceName = deviceName,
            screen = screen,
            timezone = tz,
        )
    }

    /**
     * Experimental browser handshake profile (matching Komet `WebClientProfile.firefoxLinux`)
     * used only when the user explicitly opts into "Всегда отправлять SMS" after warning.
     */
    fun buildWebUserAgent(): UserAgentDto {
        val lang = Locale.getDefault().language.ifBlank { "ru" }
        val tz = TimeZone.getDefault().id.ifBlank { "Europe/Moscow" }
        return UserAgentDto(
            deviceType = "WEB",
            pushDeviceType = "WEBPUSH",
            appVersion = "26.9.6",
            arch = "",
            buildNumber = 0,
            osVersion = "Linux",
            locale = lang,
            deviceLocale = lang,
            deviceName = "Firefox",
            screen = "1080x1920 1.0x",
            timezone = tz,
        )
    }

    fun autoResourceProfile(context: Context): ResourceProfileDto {
        val am = context.getSystemService(ActivityManager::class.java)
        return resolveResourceProfile(am?.isLowRamDevice == true)
    }

    @SuppressLint("HardwareIds")
    fun resolveDeviceId(context: Context, settings: AppSettings): String? = when (settings.deviceIdMode) {
        DeviceIdMode.RANDOM_HEX -> null
        DeviceIdMode.ANDROID_ID ->
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        DeviceIdMode.CUSTOM ->
            settings.customDeviceId.trim().takeIf { it.isNotEmpty() }
    }

    private fun readDisplayMetrics(context: Context): Triple<Int, Int, Int> {
        val dm = context.resources.displayMetrics
        val dpi = dm.densityDpi.takeIf { it > 0 } ?: 420
        val wm = context.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val bounds = wm.currentWindowMetrics.bounds
            val w = bounds.width().takeIf { it > 0 } ?: dm.widthPixels
            val h = bounds.height().takeIf { it > 0 } ?: dm.heightPixels
            return Triple(dpi, w, h)
        }
        val real = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.getRealMetrics(real)
        val w = real.widthPixels.takeIf { it > 0 } ?: dm.widthPixels.coerceAtLeast(1080)
        val h = real.heightPixels.takeIf { it > 0 } ?: dm.heightPixels.coerceAtLeast(2400)
        return Triple(dpi, w, h)
    }
}

internal fun formatDeviceName(manufacturer: String, model: String): String {
    val mfg = manufacturer.trim()
    val mdl = model.trim()
    return when {
        mfg.isEmpty() && mdl.isEmpty() -> "Android Device"
        mfg.isEmpty() -> mdl
        mdl.isEmpty() -> mfg
        mdl.startsWith(mfg, ignoreCase = true) -> mdl
        else -> "$mfg $mdl"
    }
}

internal fun formatScreenSpec(densityDpi: Int, widthPx: Int, heightPx: Int): String {
    val safeDpi = densityDpi.coerceAtLeast(120)
    val safeW = widthPx.coerceAtLeast(320)
    val safeH = heightPx.coerceAtLeast(480)
    return "${safeDpi}dpi ${safeDpi}dpi ${safeW}x${safeH}"
}

internal fun resolveResourceProfile(isLowRamDevice: Boolean): ResourceProfileDto =
    if (isLowRamDevice) ResourceProfileDto.COMPACT else ResourceProfileDto.STANDARD
