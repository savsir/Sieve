@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.data.settings.Settings
import com.savsir.sieve.service.GrantResult
import com.savsir.sieve.ui.components.ShapedIcon
import com.savsir.sieve.ui.components.SieveDetailBar
import com.savsir.sieve.ui.components.SieveSwitch
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColors
import kotlinx.coroutines.flow.Flow

/** Page below the settings list. Shows [content] once the settings are read. */
@Composable
internal fun SettingsPage(
    title: String,
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    content: @Composable ColumnScope.(Settings) -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    SettingsEvents(viewModel.events, snackbarHost)
    Scaffold(
        topBar = { SieveDetailBar(title = title, onBack = onBack) },
        containerColor = pageColor,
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
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            content(s)
        }
    }
}

/** Shows results as snackbars. Every settings screen collects, so a result is not lost when the user goes back. */
@Composable
internal fun SettingsEvents(events: Flow<SettingsEvent>, snackbarHost: SnackbarHostState) {
    val resources = LocalContext.current.resources
    LaunchedEffect(events) {
        events.collect { event ->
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
                is SettingsEvent.ImportedWithSettings -> resources.getString(
                    R.string.settings_import_with_settings_result,
                    resources.getQuantityString(R.plurals.settings_imported, event.inserted, event.inserted),
                    resources.getQuantityString(R.plurals.settings_skipped, event.skipped, event.skipped),
                )
                SettingsEvent.HistoryCleared -> resources.getString(R.string.settings_clear_history_done)
                SettingsEvent.TestSent -> resources.getString(R.string.settings_test_sent)
                SettingsEvent.TestBlocked -> resources.getString(R.string.settings_test_blocked)
                SettingsEvent.DigestDelivered -> resources.getString(R.string.settings_digest_delivered)
                SettingsEvent.DigestEmpty -> resources.getString(R.string.settings_digest_empty)
                SettingsEvent.DigestBlocked -> resources.getString(R.string.settings_digest_blocked)
                is SettingsEvent.SensitiveGrant -> resources.getString(grantMessage(event.result))
            }
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(message)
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

/** Explanation between a section header and its items. */
@Composable
internal fun SectionBody(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
    )
}

/** Settings row that opens something; [index] and [count] place it in its segmented group. */
@Composable
internal fun LinkItem(
    icon: ImageVector,
    title: String,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    body: String? = null,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = segmentColors(),
        leadingContent = { ShapedIcon(icon) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        supportingContent = if (body != null) ({ Text(body) }) else null,
    ) { Text(title) }
}

/** One row of a [LinkGroup]. */
internal data class SettingsLink(
    val icon: ImageVector,
    val title: String,
    val onClick: () -> Unit,
    val body: String? = null,
)

/**
 * Segmented group of [LinkItem]s whose positions come from the list itself, so rows can be
 * left out conditionally without recounting indexes by hand.
 */
@Composable
internal fun LinkGroup(links: List<SettingsLink>) {
    links.forEachIndexed { index, link ->
        LinkItem(
            icon = link.icon,
            title = link.title,
            index = index,
            count = links.size,
            onClick = link.onClick,
            body = link.body,
        )
    }
}

/** Switch row placed inside a [com.savsir.sieve.ui.components.SegmentCard]. */
@Composable
internal fun SettingsToggleRow(
    @StringRes title: Int,
    @StringRes description: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SieveSwitch(checked = checked, onCheckedChange = null)
    }
}

internal fun channelSettingsIntent(context: Context, channelId: String): Intent =
    Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(AndroidSettings.EXTRA_CHANNEL_ID, channelId)
