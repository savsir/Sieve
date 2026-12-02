@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Switch
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.service.GrantResult
import com.savsir.sieve.service.SensitiveAccessStatus
import com.savsir.sieve.service.ShizukuState
import com.savsir.sieve.ui.onboarding.appNotificationSettingsIntent
import com.savsir.sieve.ui.onboarding.startSafely
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@StringRes
private fun levelLabel(level: Level): Int = when (level) {
    Level.CRITICAL -> R.string.level_critical
    Level.HIGH -> R.string.level_high
    Level.NORMAL -> R.string.level_normal
}

@StringRes
private fun colorName(color: Int): Int = when (LEVEL_COLOR_PALETTE.indexOf(color)) {
    0 -> R.string.color_red
    1 -> R.string.color_orange
    2 -> R.string.color_amber
    3 -> R.string.color_green
    4 -> R.string.color_teal
    5 -> R.string.color_blue
    6 -> R.string.color_purple
    else -> R.string.color_brown
}

private fun channelSettingsIntent(context: Context, channelId: String): Intent =
    Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(AndroidSettings.EXTRA_CHANNEL_ID, channelId)

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenUnmonitored: () -> Unit,
    onOpenAbout: () -> Unit,
    onRerunOnboarding: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sensitiveAccess by viewModel.sensitiveAccess.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val resources = context.resources

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                SettingsEvent.Exported -> resources.getString(R.string.settings_export_done)
                SettingsEvent.ExportFailed -> resources.getString(R.string.settings_export_failed)
                SettingsEvent.ImportTooLarge -> resources.getString(R.string.settings_import_too_large)
                SettingsEvent.ImportFailed -> resources.getString(R.string.settings_import_failed)
                is SettingsEvent.Imported -> resources.getString(
                    R.string.settings_import_result,
                    resources.getQuantityString(R.plurals.settings_imported, event.inserted, event.inserted),
                    resources.getQuantityString(R.plurals.settings_skipped, event.skipped, event.skipped),
                )
                is SettingsEvent.SensitiveGrant -> resources.getString(grantMessage(event.result))
            }
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(message)
        }
    }

    // Shizuku may be started, or the op changed over adb, while we are in the background.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSensitiveAccess()
        onPauseOrDispose { }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.export(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.import(uri) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.nav_settings)) },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        val s = settings
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LoadingIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Level colors
            SectionCard(R.string.settings_colors_title) {
                Level.entries.reversed().forEach { level ->
                    val selected = s.levelColors[level] ?: LevelColors.DEFAULT.getValue(level)
                    Text(stringResource(levelLabel(level)), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LEVEL_COLOR_PALETTE.forEach { color ->
                            Swatch(
                                color = color,
                                name = stringResource(colorName(color)),
                                selected = color == selected,
                                onClick = { viewModel.setLevelColor(level, color) },
                            )
                        }
                    }
                }
                TextButton(onClick = viewModel::resetColors) {
                    Text(stringResource(R.string.settings_colors_reset))
                }
            }

            // Per-level channel settings
            SectionCard(R.string.settings_channels_title) {
                Text(
                    stringResource(R.string.settings_channels_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Level.entries.reversed().forEach { level ->
                    OutlinedButton(
                        onClick = {
                            viewModel.resolveChannelId(level) { id ->
                                startSafely(
                                    context,
                                    channelSettingsIntent(context, id),
                                    appNotificationSettingsIntent(context),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.settings_channel_open, stringResource(levelLabel(level)))) }
                }
            }

            if (sensitiveAccess.needed) {
                SensitiveAccessCard(
                    status = sensitiveAccess,
                    autoGrant = s.shizukuAutoGrant,
                    onAutoGrantChange = viewModel::setShizukuAutoGrant,
                    onGrant = viewModel::grantSensitiveAccess,
                )
            }

            // Retention
            SectionCard(R.string.settings_retention_title) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    RETENTION_OPTIONS.forEachIndexed { i, days ->
                        SegmentedButton(
                            selected = s.historyRetentionDays == days,
                            onClick = { viewModel.setRetention(days) },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = RETENTION_OPTIONS.size),
                            label = { Text(days.toString(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }

            // Export / import
            SectionCard(R.string.settings_rules_title) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                            exportLauncher.launch("sieve-rules-$date.json")
                        },
                    ) { Text(stringResource(R.string.settings_export)) }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    ) { Text(stringResource(R.string.settings_import)) }
                }
            }

            // Navigation entries
            Card(Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_unmonitored_title)) },
                    supportingContent = { Text(stringResource(R.string.settings_unmonitored_body)) },
                    modifier = Modifier.clickable(onClick = onOpenUnmonitored),
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_onboarding_title)) },
                    supportingContent = { Text(stringResource(R.string.settings_onboarding_body)) },
                    modifier = Modifier.clickable(onClick = onRerunOnboarding),
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_about_title)) },
                    modifier = Modifier.clickable(onClick = onOpenAbout),
                )
            }
        }
    }
}

@StringRes
private fun grantMessage(result: GrantResult): Int = when (result) {
    GrantResult.GRANTED -> R.string.settings_sensitive_granted_now
    GrantResult.ALREADY_GRANTED, GrantResult.NOT_NEEDED -> R.string.settings_sensitive_status_granted
    GrantResult.SHIZUKU_NOT_RUNNING -> R.string.settings_sensitive_shizuku_not_running
    GrantResult.PERMISSION_REQUESTED -> R.string.settings_sensitive_shizuku_no_permission
    GrantResult.FAILED -> R.string.settings_sensitive_grant_failed
}

@Composable
private fun SensitiveAccessCard(
    status: SensitiveAccessStatus,
    autoGrant: Boolean,
    onAutoGrantChange: (Boolean) -> Unit,
    onGrant: () -> Unit,
) {
    SectionCard(R.string.settings_sensitive_title) {
        Text(
            stringResource(R.string.settings_sensitive_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(
                if (status.granted) R.string.settings_sensitive_status_granted
                else R.string.settings_sensitive_status_hidden,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = if (status.granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = autoGrant, role = Role.Switch, onValueChange = onAutoGrantChange),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_sensitive_auto), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(
                        when (status.shizuku) {
                            ShizukuState.NOT_RUNNING -> R.string.settings_sensitive_shizuku_not_running
                            ShizukuState.NO_PERMISSION -> R.string.settings_sensitive_shizuku_no_permission
                            ShizukuState.READY -> R.string.settings_sensitive_shizuku_ready
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = autoGrant, onCheckedChange = null)
        }
        if (!status.granted && status.shizuku != ShizukuState.NOT_RUNNING) {
            OutlinedButton(onClick = onGrant, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_sensitive_grant_now))
            }
        }
    }
}

@Composable
private fun SectionCard(@StringRes title: Int, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Swatch(color: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(Color(color), CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}
