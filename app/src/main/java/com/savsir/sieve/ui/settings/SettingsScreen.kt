@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.service.GrantResult
import com.savsir.sieve.service.SensitiveAccessStatus
import com.savsir.sieve.service.ShizukuState
import com.savsir.sieve.ui.components.ConnectedChoiceRow
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.SegmentCard
import com.savsir.sieve.ui.components.ShapedIcon
import com.savsir.sieve.ui.components.SieveSwitch
import com.savsir.sieve.ui.components.SieveTopBar
import com.savsir.sieve.ui.components.contentColorOn
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColor
import com.savsir.sieve.ui.components.segmentColors
import com.savsir.sieve.ui.components.segmentShape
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
            SieveTopBar(title = stringResource(R.string.nav_settings), scrollBehavior = scrollBehavior)
        },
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            SectionHeader(stringResource(R.string.settings_colors_title))
            val levels = Level.entries.reversed()
            levels.forEachIndexed { i, level ->
                LevelColorCard(
                    level = level,
                    selected = s.levelColors[level] ?: LevelColors.DEFAULT.getValue(level),
                    shape = segmentShape(i, levels.size),
                    onSelect = { color -> viewModel.setLevelColor(level, color) },
                )
            }
            TextButton(onClick = viewModel::resetColors, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.settings_colors_reset))
            }

            SectionHeader(stringResource(R.string.settings_channels_title))
            SectionBody(R.string.settings_channels_body)
            levels.forEachIndexed { i, level ->
                LinkItem(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = stringResource(R.string.settings_channel_open, stringResource(levelLabel(level))),
                    index = i,
                    count = levels.size,
                    onClick = {
                        viewModel.resolveChannelId(level) { id ->
                            startSafely(
                                context,
                                channelSettingsIntent(context, id),
                                appNotificationSettingsIntent(context),
                            )
                        }
                    },
                )
            }

            if (sensitiveAccess.needed) {
                SensitiveAccessCard(
                    status = sensitiveAccess,
                    autoGrant = s.shizukuAutoGrant,
                    onAutoGrantChange = viewModel::setShizukuAutoGrant,
                    onGrant = viewModel::grantSensitiveAccess,
                )
            }

            SectionHeader(stringResource(R.string.settings_retention_title))
            ConnectedChoiceRow(
                options = RETENTION_OPTIONS,
                selected = s.historyRetentionDays,
                onSelect = viewModel::setRetention,
            ) { days -> days.toString() }

            SectionHeader(stringResource(R.string.settings_rules_title))
            LinkItem(
                icon = Icons.Filled.FileUpload,
                title = stringResource(R.string.settings_export),
                index = 0,
                count = 2,
                onClick = {
                    val date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                    exportLauncher.launch("sieve-rules-$date.json")
                },
            )
            LinkItem(
                icon = Icons.Filled.FileDownload,
                title = stringResource(R.string.settings_import),
                index = 1,
                count = 2,
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )

            Spacer(Modifier.height(20.dp))
            LinkItem(
                icon = Icons.Filled.NotificationsOff,
                title = stringResource(R.string.settings_unmonitored_title),
                body = stringResource(R.string.settings_unmonitored_body),
                index = 0,
                count = 3,
                onClick = onOpenUnmonitored,
            )
            LinkItem(
                icon = Icons.Filled.RestartAlt,
                title = stringResource(R.string.settings_onboarding_title),
                body = stringResource(R.string.settings_onboarding_body),
                index = 1,
                count = 3,
                onClick = onRerunOnboarding,
            )
            LinkItem(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.settings_about_title),
                index = 2,
                count = 3,
                onClick = onOpenAbout,
            )
            Spacer(Modifier.height(16.dp))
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
    SectionHeader(stringResource(R.string.settings_sensitive_title))
    SectionBody(R.string.settings_sensitive_body)
    SegmentCard {
        Text(
            stringResource(
                if (status.granted) R.string.settings_sensitive_status_granted
                else R.string.settings_sensitive_status_hidden,
            ),
            style = MaterialTheme.typography.titleSmallEmphasized,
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
            SieveSwitch(checked = autoGrant, onCheckedChange = null)
        }
        if (!status.granted && status.shizuku != ShizukuState.NOT_RUNNING) {
            FilledTonalButton(onClick = onGrant, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_sensitive_grant_now))
            }
        }
    }
}

/** 48 dp touch target around a color dot that grows into a cookie shape when selected. */
@Composable
private fun Swatch(color: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    val dotSize by animateDpAsState(
        targetValue = if (selected) 42.dp else 32.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "swatch",
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .background(Color(color), if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = contentColorOn(Color(color)),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Explanation between a section header and its items. */
@Composable
private fun SectionBody(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
    )
}

/** Settings row that opens something; [index] and [count] place it in its segmented group. */
@Composable
private fun LinkItem(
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

@Composable
private fun LevelColorCard(level: Level, selected: Int, shape: Shape, onSelect: (Int) -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = shape, color = segmentColor) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(levelLabel(level)),
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.weight(1f),
            )
            FlowRow(modifier = Modifier.selectableGroup(), maxItemsInEachRow = SWATCHES_PER_ROW) {
                LEVEL_COLOR_PALETTE.forEach { color ->
                    Swatch(
                        color = color,
                        name = stringResource(colorName(color)),
                        selected = color == selected,
                        onClick = { onSelect(color) },
                    )
                }
            }
        }
    }
}

private const val SWATCHES_PER_ROW = 4
