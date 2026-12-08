package com.savsir.sieve.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlaylistRemove
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.savsir.sieve.R

/** Groups the app lists: apps whose notifications are ignored, and apps hidden from the home screen's noisiest apps. */
@Composable
fun AppsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenUnmonitored: () -> Unit,
    onOpenIgnored: () -> Unit,
) {
    SettingsPage(stringResource(R.string.settings_apps_title), viewModel, onBack) {
        LinkGroup(
            listOf(
                SettingsLink(
                    icon = Icons.Filled.NotificationsOff,
                    title = stringResource(R.string.settings_unmonitored_title),
                    body = stringResource(R.string.settings_unmonitored_body),
                    onClick = onOpenUnmonitored,
                ),
                SettingsLink(
                    icon = Icons.Filled.PlaylistRemove,
                    title = stringResource(R.string.settings_ignored_title),
                    body = stringResource(R.string.settings_ignored_body),
                    onClick = onOpenIgnored,
                ),
            ),
        )
    }
}
