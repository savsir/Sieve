package com.savsir.sieve.ui.onboarding

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import com.savsir.sieve.R

/** Makers whose own task manager stops background apps even when they are exempt from battery optimization. */
enum class PhoneMaker(@StringRes val tip: Int) {
    HONOR(R.string.onboarding_oem_honor),
    XIAOMI(R.string.onboarding_oem_xiaomi),
    HUAWEI(R.string.onboarding_oem_huawei),
    OPPO(R.string.onboarding_oem_oppo),
    SAMSUNG(R.string.onboarding_oem_samsung),
    VIVO(R.string.onboarding_oem_vivo),
}

/** The manufacturer wins over the brand: older Honor phones are made by Huawei and run its system. */
fun phoneMakerOf(manufacturer: String, brand: String): PhoneMaker? = makerNamed(manufacturer) ?: makerNamed(brand)

private fun makerNamed(name: String): PhoneMaker? = when (name.trim().lowercase()) {
    "honor", "hihonor" -> PhoneMaker.HONOR
    "xiaomi", "redmi", "poco" -> PhoneMaker.XIAOMI
    "huawei" -> PhoneMaker.HUAWEI
    "oppo", "realme", "oneplus" -> PhoneMaker.OPPO
    "samsung" -> PhoneMaker.SAMSUNG
    "vivo", "iqoo" -> PhoneMaker.VIVO
    else -> null
}

val currentPhoneMaker: PhoneMaker? by lazy { phoneMakerOf(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty()) }

internal fun openBatteryExemption(context: Context) = startSafely(
    context,
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    appDetailsIntent(context),
    generalSettingsIntent(),
)

/**
 * Opens the maker's background or autostart page. These pages are undocumented and differ between system versions,
 * so the app info page is always the fallback.
 */
internal fun openMakerSettings(context: Context, maker: PhoneMaker) =
    startSafely(context, *makerIntents(maker).toTypedArray(), appDetailsIntent(context), generalSettingsIntent())

private fun makerIntents(maker: PhoneMaker): List<Intent> = when (maker) {
    PhoneMaker.HONOR -> listOf(
        page("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        page("com.hihonor.systemmanager", "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"),
    )
    PhoneMaker.HUAWEI -> listOf(
        page("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        page("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
    )
    PhoneMaker.SAMSUNG -> listOf(
        // Type 2 is the list of never sleeping apps.
        Intent("com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY")
            .setPackage("com.samsung.android.lool")
            .putExtra("activity_type", 2),
        page("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
    )
    PhoneMaker.VIVO -> listOf(
        page("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
    )
    // Their app info page itself holds the autostart and battery options.
    PhoneMaker.XIAOMI, PhoneMaker.OPPO -> emptyList()
}

private fun page(packageName: String, className: String): Intent =
    Intent().setComponent(ComponentName(packageName, className))
