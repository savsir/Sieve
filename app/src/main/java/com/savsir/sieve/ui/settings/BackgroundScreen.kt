@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.SegmentCard
import com.savsir.sieve.ui.onboarding.currentPhoneMaker
import com.savsir.sieve.ui.onboarding.openBatteryExemption
import com.savsir.sieve.ui.onboarding.openMakerSettings

/** What keeps the system from stopping the listener: the battery exemption and the phone maker's own settings. */
@Composable
fun BackgroundScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val exempt by viewModel.batteryExempt.collectAsStateWithLifecycle()

    // The exemption is granted in a system dialog or page.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshBatteryExempt()
        onPauseOrDispose { }
    }

    SettingsPage(stringResource(R.string.settings_background_title), viewModel, onBack) {
        SectionHeader(stringResource(R.string.onboarding_step_battery_title))
        SectionBody(R.string.onboarding_step_battery_body)
        SegmentCard {
            Text(
                stringResource(
                    if (exempt) R.string.settings_background_exempt else R.string.settings_background_not_exempt,
                ),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = if (exempt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            if (!exempt) {
                FilledTonalButton(
                    onClick = { openBatteryExemption(context) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.onboarding_grant))
                }
            }
        }
        currentPhoneMaker?.let { maker ->
            SectionHeader(stringResource(R.string.onboarding_step_maker_title))
            SectionBody(R.string.onboarding_step_maker_body)
            SegmentCard {
                Text(stringResource(maker.tip), style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton(
                    onClick = { openMakerSettings(context, maker) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.onboarding_open_settings))
                }
            }
        }
    }
}
