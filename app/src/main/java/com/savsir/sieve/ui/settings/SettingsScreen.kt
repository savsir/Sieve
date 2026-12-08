@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.data.settings.Settings
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.SieveTopBar
import com.savsir.sieve.ui.components.formatMinute
import com.savsir.sieve.ui.components.pageColor

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenLevels: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSensitiveAccess: () -> Unit,
    onOpenBackground: () -> Unit,
    onOpenData: () -> Unit,
    onRerunOnboarding: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDigest: () -> Unit = {},
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sensitiveAccess by viewModel.sensitiveAccess.collectAsStateWithLifecycle()
    val batteryExempt by viewModel.batteryExempt.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    SettingsEvents(viewModel.events, snackbarHost)

    // Shizuku may be started, the op changed over adb, or the battery exemption changed, while we are in the background.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSensitiveAccess()
        viewModel.refreshBatteryExempt()
        onPauseOrDispose { }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SieveTopBar(title = stringResource(R.string.nav_settings), scrollBehavior = scrollBehavior)
        },
        containerColor = pageColor,
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            val digestTimesBody = (settings ?: Settings()).digestTimesMinutes
                .joinToString(", ") { formatMinute(it) }
            SectionHeader(stringResource(R.string.settings_group_notifications))
            LinkGroup(
                buildList {
                    add(
                        SettingsLink(
                            icon = Icons.Filled.Palette,
                            title = stringResource(R.string.settings_levels_title),
                            body = stringResource(R.string.settings_levels_body),
                            onClick = onOpenLevels,
                        ),
                    )
                    add(
                        SettingsLink(
                            icon = Icons.Filled.Schedule,
                            title = stringResource(R.string.settings_digest_title),
                            body = digestTimesBody,
                            onClick = onOpenDigest,
                        ),
                    )
                    add(
                        SettingsLink(
                            icon = Icons.Filled.Apps,
                            title = stringResource(R.string.settings_apps_title),
                            body = stringResource(R.string.settings_apps_body),
                            onClick = onOpenApps,
                        ),
                    )
                    if (sensitiveAccess.needed) {
                        add(
                            SettingsLink(
                                icon = Icons.Filled.VisibilityOff,
                                title = stringResource(R.string.settings_sensitive_title),
                                body = stringResource(
                                    if (sensitiveAccess.granted) R.string.settings_sensitive_status_granted
                                    else R.string.settings_sensitive_status_hidden,
                                ),
                                onClick = onOpenSensitiveAccess,
                            ),
                        )
                    }
                },
            )

            SectionHeader(stringResource(R.string.settings_group_app))
            LinkGroup(
                listOf(
                    SettingsLink(
                        icon = Icons.Filled.BatterySaver,
                        title = stringResource(R.string.settings_background_title),
                        body = stringResource(
                            if (batteryExempt) R.string.settings_background_exempt
                            else R.string.settings_background_not_exempt,
                        ),
                        onClick = onOpenBackground,
                    ),
                    SettingsLink(
                        icon = Icons.Filled.Storage,
                        title = stringResource(R.string.settings_data_title),
                        body = stringResource(R.string.settings_data_body),
                        onClick = onOpenData,
                    ),
                    SettingsLink(
                        icon = Icons.Filled.RestartAlt,
                        title = stringResource(R.string.settings_onboarding_title),
                        body = stringResource(R.string.settings_onboarding_body),
                        onClick = onRerunOnboarding,
                    ),
                    SettingsLink(
                        icon = Icons.Filled.Info,
                        title = stringResource(R.string.settings_about_title),
                        onClick = onOpenAbout,
                    ),
                ),
            )
        }
    }
}
