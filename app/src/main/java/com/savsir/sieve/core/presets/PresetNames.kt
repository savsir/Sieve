package com.savsir.sieve.core.presets

import android.content.res.Resources
import androidx.annotation.StringRes
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Rule

/** A string resource and, for noise rules, the app name it takes. */
data class PresetName(@StringRes val res: Int, val app: String? = null)

/**
 * Presets are stored under their English catalog name, so the name can follow the app language.
 * Null for rules that are not presets and for presets the user has renamed.
 */
fun presetName(presetId: String?, name: String): PresetName? = when {
    presetId == null -> null
    presetId.startsWith("noise.") -> when {
        name.endsWith(NOISE_TITLE) -> PresetName(R.string.preset_noise_title, name.removeSuffix(NOISE_TITLE))
        name.endsWith(NOISE) -> PresetName(R.string.preset_noise, name.removeSuffix(NOISE))
        else -> null
    }
    FinancePresets.rules.none { it.presetId == presetId && it.name == name } -> null
    else -> when (presetId) {
        "fin.card_spend" -> PresetName(R.string.preset_card_spend)
        "fin.transfer" -> PresetName(R.string.preset_transfer)
        "fin.otp" -> PresetName(R.string.preset_otp)
        "fin.otp_redacted" -> PresetName(R.string.preset_otp_redacted)
        "sec.password_changed" -> PresetName(R.string.preset_password_changed)
        "sec.account_locked" -> PresetName(R.string.preset_account_locked)
        "sec.new_login" -> PresetName(R.string.preset_new_login)
        else -> null
    }
}

/** The name to show for a rule called [name]: localized for an unrenamed preset, else [name] itself. */
fun ruleDisplayName(resources: Resources, presetId: String?, name: String): String {
    val preset = presetName(presetId, name) ?: return name
    return if (preset.app != null) resources.getString(preset.res, preset.app) else resources.getString(preset.res)
}

fun Rule.displayName(resources: Resources): String = ruleDisplayName(resources, presetId, name)

private const val NOISE = " noise"
private const val NOISE_TITLE = " noise (title)"
