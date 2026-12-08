@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.rules

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextField
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.components.AppIcon
import com.savsir.sieve.ui.components.ConnectedChoiceRow
import com.savsir.sieve.ui.components.DecisionBadge
import com.savsir.sieve.ui.components.ShapedIcon
import com.savsir.sieve.ui.components.SieveDetailBar
import com.savsir.sieve.ui.components.SieveSwitch
import com.savsir.sieve.ui.components.decisionLabel
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColor
import com.savsir.sieve.ui.components.segmentColors
import com.savsir.sieve.ui.components.segmentShape
import java.time.DayOfWeek
import java.time.format.TextStyle

private fun formatMinute(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

@StringRes
private fun actionDescription(action: RuleAction): Int = when (action) {
    RuleAction.PRIORITIZE -> R.string.rule_action_prioritize_desc
    RuleAction.BLOCK -> R.string.rule_action_block_desc
    RuleAction.STACK -> R.string.rule_action_stack_desc
    RuleAction.THROTTLE -> R.string.rule_action_throttle_desc
    RuleAction.DIGEST -> R.string.rule_action_digest_desc
    RuleAction.ALLOWLIST -> R.string.rule_action_allowlist_desc
}

@Composable
fun RuleEditScreen(
    viewModel: RuleEditViewModel,
    onClose: () -> Unit,
    onDuplicate: (Long) -> Unit = {},
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val errors by viewModel.visibleErrors.collectAsStateWithLifecycle()
    val notFound by viewModel.notFound.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    val deleteFailed by viewModel.deleteFailed.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val levelColors by viewModel.levelColors.collectAsStateWithLifecycle()
    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
    val dryRun by viewModel.dryRun.collectAsStateWithLifecycle()
    val dryRunning by viewModel.dryRunning.collectAsStateWithLifecycle()

    var discardDialog by remember { mutableStateOf(false) }
    val requestClose = { if (hasUnsavedChanges && !saving) discardDialog = true else onClose() }
    BackHandler(enabled = hasUnsavedChanges && !saving) { discardDialog = true }

    if (discardDialog) {
        AlertDialog(
            onDismissRequest = { discardDialog = false },
            icon = { Icon(Icons.Filled.ErrorOutline, contentDescription = null) },
            title = { Text(stringResource(R.string.rule_unsaved_title)) },
            text = { Text(stringResource(R.string.rule_unsaved_message)) },
            confirmButton = {
                TextButton(onClick = {
                    discardDialog = false
                    onClose()
                }) {
                    Text(stringResource(R.string.rule_unsaved_discard), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { discardDialog = false }) {
                    Text(stringResource(R.string.rule_unsaved_keep_editing))
                }
            },
        )
    }

    val f = form
    val titleRes = if (f != null && f.id != 0L) R.string.rule_edit_title else R.string.rule_new_title
    var appPicker by remember { mutableStateOf(false) }
    var helpDialog by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }

    if (helpDialog) ConditionHelpDialog(onDismiss = { helpDialog = false })

    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.rules_confirm_delete_title)) },
            text = { Text(stringResource(R.string.rule_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteDialog = false
                    viewModel.delete(onClose)
                }) {
                    Text(stringResource(R.string.rules_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteDialog = false }) { Text(stringResource(R.string.rule_time_cancel)) }
            },
        )
    }

    Scaffold(
        topBar = {
            SieveDetailBar(
                title = stringResource(titleRes),
                onBack = requestClose,
                actions = {
                    IconButton(onClick = { helpDialog = true }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = stringResource(R.string.rule_help))
                    }
                    if (f != null && f.id != 0L) {
                        IconButton(
                            onClick = { onDuplicate(f.id) },
                            shapes = IconButtonDefaults.shapes(),
                            enabled = !saving,
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.rule_duplicate))
                        }
                        IconButton(
                            onClick = { deleteDialog = true },
                            shapes = IconButtonDefaults.shapes(),
                            enabled = !saving,
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.rules_delete))
                        }
                    }
                    FilledIconButton(
                        onClick = { viewModel.save(onClose) },
                        shapes = IconButtonDefaults.shapes(),
                        enabled = f != null && !saving,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = stringResource(R.string.rule_save))
                    }
                },
            )
        },
        containerColor = pageColor,
    ) { padding ->
        if (f == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (notFound) {
                    Text(stringResource(R.string.rule_not_found), style = MaterialTheme.typography.bodyLarge)
                } else {
                    LoadingIndicator()
                }
            }
            return@Scaffold
        }

        val smsLabel = stringResource(R.string.rule_app_sms)
        val labels = remember(apps, smsLabel) {
            buildMap {
                apps?.forEach { put(it.pkg, it.label) }
                put(SMS_PACKAGE_TOKEN, smsLabel)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (saveFailed) ErrorBanner(R.string.rule_save_failed)
            if (deleteFailed) ErrorBanner(R.string.rule_delete_failed)
            if (RuleFormError.NO_CONDITION in errors) ErrorBanner(R.string.rule_error_no_condition)

            OutlinedTextField(
                value = f.name,
                onValueChange = { v -> viewModel.update { it.copy(name = v) } },
                label = { Text(stringResource(R.string.rule_name)) },
                placeholder = { Text(stringResource(R.string.rule_name_hint)) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                singleLine = true,
                isError = RuleFormError.NAME_EMPTY in errors,
                supportingText = errorText(RuleFormError.NAME_EMPTY in errors, R.string.rule_error_name_empty),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )

            // Apps
            SectionCard(Icons.Filled.Apps, R.string.rule_apps_title, R.string.rule_apps_desc) {
                if (f.packages.isEmpty()) {
                    val allowlist = f.action == RuleAction.ALLOWLIST
                    Text(
                        stringResource(if (allowlist) R.string.rule_error_allowlist_apps else R.string.rule_apps_any),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (RuleFormError.ALLOWLIST_APPS_REQUIRED in errors) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        f.packages.sortedBy { labels[it] ?: it }.forEach { pkg ->
                            InputChip(
                                selected = false,
                                onClick = { viewModel.update { it.copy(packages = it.packages - pkg) } },
                                label = { Text(labels[pkg] ?: pkg, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                avatar = { AppAvatar(pkg, viewModel.appInfo, Modifier.size(InputChipDefaults.AvatarSize)) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.rule_remove),
                                        modifier = Modifier.size(InputChipDefaults.IconSize),
                                    )
                                },
                            )
                        }
                    }
                }
                FilledTonalButton(onClick = { appPicker = true }, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.rule_apps_add), modifier = Modifier.padding(start = 8.dp))
                }
            }

            // Conditions
            SectionCard(
                Icons.Filled.FilterAlt,
                R.string.rule_conditions,
                R.string.rule_conditions_desc,
                trailing = if (f.advanced) {
                    null
                } else {
                    {
                        RegexChip(selected = f.regex) { on ->
                            val m = if (on) MatchMode.REGEX else MatchMode.CONTAINS
                            viewModel.update { it.copy(anyTextMode = m, excludeMode = m) }
                        }
                    }
                },
            ) {
                if (f.advanced) {
                    ConditionField(
                        label = R.string.rule_cond_search,
                        icon = Icons.Filled.Search,
                        mode = f.anyTextMode,
                        pattern = f.anyTextPattern,
                        invalid = RuleFormError.INVALID_ANY_TEXT_REGEX in errors,
                        errorRes = R.string.rule_error_invalid_any_text_regex,
                        onMode = { m -> viewModel.update { it.copy(anyTextMode = m) } },
                        onPattern = { p -> viewModel.update { it.copy(anyTextPattern = p) } },
                    )
                    SearchFieldChips(f.anyTextFields) { fields -> viewModel.update { it.copy(anyTextFields = fields) } }
                    ConditionField(
                        label = R.string.rule_cond_title,
                        icon = Icons.Filled.Title,
                        mode = f.titleMode,
                        pattern = f.titlePattern,
                        invalid = RuleFormError.INVALID_TITLE_REGEX in errors,
                        onMode = { m -> viewModel.update { it.copy(titleMode = m) } },
                        onPattern = { p -> viewModel.update { it.copy(titlePattern = p) } },
                    )
                    ConditionField(
                        label = R.string.rule_cond_text,
                        icon = Icons.AutoMirrored.Filled.Notes,
                        mode = f.textMode,
                        pattern = f.textPattern,
                        invalid = RuleFormError.INVALID_TEXT_REGEX in errors,
                        onMode = { m -> viewModel.update { it.copy(textMode = m) } },
                        onPattern = { p -> viewModel.update { it.copy(textPattern = p) } },
                    )
                    ConditionField(
                        label = R.string.rule_cond_sender,
                        icon = Icons.Filled.Person,
                        mode = f.senderMode,
                        pattern = f.senderPattern,
                        invalid = RuleFormError.INVALID_SENDER_REGEX in errors,
                        onMode = { m -> viewModel.update { it.copy(senderMode = m) } },
                        onPattern = { p -> viewModel.update { it.copy(senderPattern = p) } },
                    )
                    ConditionField(
                        label = R.string.rule_cond_exclude,
                        icon = Icons.Filled.Block,
                        mode = f.excludeMode,
                        pattern = f.excludePattern,
                        invalid = RuleFormError.INVALID_EXCLUDE_REGEX in errors,
                        errorRes = R.string.rule_error_invalid_exclude_regex,
                        hintRes = R.string.rule_cond_exclude_desc,
                        onMode = { m -> viewModel.update { it.copy(excludeMode = m) } },
                        onPattern = { p -> viewModel.update { it.copy(excludePattern = p) } },
                    )
                } else {
                    SimpleConditions(
                        form = f,
                        anyTextInvalid = RuleFormError.INVALID_ANY_TEXT_REGEX in errors,
                        excludeInvalid = RuleFormError.INVALID_EXCLUDE_REGEX in errors,
                        onUpdate = viewModel::update,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column {
                    ToggleRow(
                        icon = Icons.Filled.Payments,
                        title = R.string.rule_requires_amount,
                        description = R.string.rule_requires_amount_desc,
                        checked = f.requiresAmount,
                    ) { v -> viewModel.update { it.copy(requiresAmount = v) } }
                    AnimatedVisibility(visible = f.requiresAmount) {
                        OutlinedTextField(
                            value = f.minAmount,
                            onValueChange = { v ->
                                viewModel.update { it.copy(minAmount = v.filter(Char::isDigit).take(9)) }
                            },
                            label = { Text(stringResource(R.string.rule_min_amount)) },
                            placeholder = { Text(stringResource(R.string.rule_min_amount_hint)) },
                            prefix = { Text("≥") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            supportingText = { Text(stringResource(R.string.rule_min_amount_desc)) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                    }
                    ToggleRow(
                        icon = Icons.Filled.VisibilityOff,
                        title = R.string.rule_requires_redacted,
                        description = R.string.rule_requires_redacted_desc,
                        checked = f.requiresRedacted,
                    ) { v -> viewModel.update { it.copy(requiresRedacted = v) } }
                    ToggleRow(
                        icon = Icons.Filled.Schedule,
                        title = R.string.rule_time_window,
                        description = R.string.rule_time_window_desc,
                        checked = f.timeEnabled,
                    ) { v -> viewModel.update { it.copy(timeEnabled = v) } }
                }
                AnimatedVisibility(visible = f.timeEnabled) {
                    TimeWindowEditor(
                        startMinute = f.startMinute,
                        endMinute = f.endMinute,
                        days = f.days,
                        onStart = { m -> viewModel.update { it.copy(startMinute = m) } },
                        onEnd = { m -> viewModel.update { it.copy(endMinute = m) } },
                        onToggleDay = { d ->
                            viewModel.update { it.copy(days = if (d in it.days) it.days - d else it.days + d) }
                        },
                    )
                }
            }

            // Action
            SectionCard(Icons.Filled.Bolt, R.string.rule_action, R.string.rule_action_desc) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleAction.values().toList().chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { a ->
                                ActionOption(
                                    action = a,
                                    isSelected = f.action == a,
                                    onClick = {
                                        viewModel.update {
                                            it.copy(
                                                action = a,
                                                level = if (a == RuleAction.PRIORITIZE) it.level ?: Level.HIGH else it.level,
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = f.action == RuleAction.PRIORITIZE) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubsectionHeader(R.string.rule_level, R.string.rule_level_desc)
                        ConnectedChoiceRow(
                            options = Level.values().toList(),
                            selected = f.level,
                            onSelect = { l -> viewModel.update { it.copy(level = l) } },
                            leading = { l -> levelColors[l]?.let { LevelDot(Color(it)) } },
                        ) { l -> stringResource(levelLabel(l)) }
                        if (RuleFormError.LEVEL_REQUIRED in errors) {
                            Text(
                                stringResource(R.string.rule_error_level_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = f.action == RuleAction.THROTTLE) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val throttleError = RuleFormError.THROTTLE_WINDOW_REQUIRED in errors
                        OutlinedTextField(
                            value = f.throttleMinutes,
                            onValueChange = { v ->
                                viewModel.update { it.copy(throttleMinutes = v.filter(Char::isDigit).take(6)) }
                            },
                            label = { Text(stringResource(R.string.rule_throttle_minutes)) },
                            leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                            suffix = { Text(stringResource(R.string.rule_minutes_suffix)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = throttleError,
                            supportingText = {
                                Text(
                                    stringResource(
                                        if (throttleError) R.string.rule_error_throttle_required else R.string.rule_throttle_desc
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ToggleRow(
                            icon = Icons.Filled.Apps,
                            title = R.string.rule_throttle_per_app,
                            description = R.string.rule_throttle_per_app_desc,
                            checked = f.throttlePerApp,
                        ) { v -> viewModel.update { it.copy(throttlePerApp = v) } }
                    }
                }
            }

            FilledTonalButton(
                onClick = { viewModel.runDryRun() },
                enabled = !dryRunning && !saving,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (dryRunning) {
                    LoadingIndicator(modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Text(stringResource(R.string.rule_test_history), modifier = Modifier.padding(start = 8.dp))
            }
        }

        if (appPicker) {
            AppPickerSheet(
                apps = apps,
                appInfo = viewModel.appInfo,
                selected = f.packages,
                onToggle = { pkg ->
                    viewModel.update { it.copy(packages = if (pkg in it.packages) it.packages - pkg else it.packages + pkg) }
                },
                onDismiss = { appPicker = false },
            )
        }

        val result = dryRun
        if (result != null) {
            DryRunSheet(
                result = result,
                appInfo = viewModel.appInfo,
                onDismiss = { viewModel.clearDryRun() },
            )
        }
    }
}

private fun errorText(show: Boolean, @StringRes res: Int): (@Composable () -> Unit)? =
    if (show) ({ Text(stringResource(res)) }) else null

@Composable
private fun ErrorBanner(@StringRes message: Int) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null)
            Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionCard(
    icon: ImageVector,
    @StringRes title: Int,
    @StringRes description: Int,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = segmentColor),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ShapedIcon(
                    icon,
                    polygon = MaterialShapes.Cookie9Sided,
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer,
                    size = 48.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        stringResource(description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun SubsectionHeader(@StringRes title: Int, @StringRes description: Int) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    @StringRes title: Int,
    @StringRes description: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

/**
 * One search box with chips for where to search, and an exclusion box that opens on demand. The
 * card's regex chip sets the mode of both boxes.
 */
@Composable
private fun SimpleConditions(
    form: RuleForm,
    anyTextInvalid: Boolean,
    excludeInvalid: Boolean,
    onUpdate: ((RuleForm) -> RuleForm) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column {
            OutlinedTextField(
                value = form.anyTextPattern,
                onValueChange = { p -> onUpdate { it.copy(anyTextPattern = p) } },
                label = { Text(stringResource(R.string.rule_cond_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                isError = anyTextInvalid,
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedFieldMessage(
                text = when {
                    anyTextInvalid -> R.string.rule_error_invalid_any_text_regex
                    form.regex -> R.string.rule_cond_hint_regex
                    else -> null
                },
                isError = anyTextInvalid,
            )
        }
        SearchFieldChips(form.anyTextFields) { fields -> onUpdate { it.copy(anyTextFields = fields) } }
    }

    var excludeOpen by rememberSaveable { mutableStateOf(false) }
    AnimatedContent(
        targetState = excludeOpen || form.excludePattern.isNotBlank(),
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.92f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.92f))
        },
        contentAlignment = Alignment.Center,
        label = "exclude",
        modifier = Modifier.fillMaxWidth(),
    ) { open ->
        if (open) {
            Column {
                OutlinedTextField(
                    value = form.excludePattern,
                    onValueChange = { p ->
                        excludeOpen = true
                        onUpdate { it.copy(excludePattern = p) }
                    },
                    label = { Text(stringResource(R.string.rule_cond_exclude)) },
                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = {
                            excludeOpen = false
                            onUpdate { it.copy(excludePattern = "") }
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.rule_remove_exclude))
                        }
                    },
                    singleLine = true,
                    isError = excludeInvalid,
                    modifier = Modifier.fillMaxWidth(),
                )
                AnimatedFieldMessage(
                    text = if (excludeInvalid) R.string.rule_error_invalid_exclude_regex else R.string.rule_cond_exclude_desc,
                    isError = excludeInvalid,
                )
            }
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                FilledTonalButton(onClick = { excludeOpen = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(R.string.rule_add_exclude), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@StringRes
private fun fieldLabel(field: TextField): Int = when (field) {
    TextField.TITLE -> R.string.rule_cond_title
    TextField.TEXT -> R.string.rule_cond_text
    TextField.SENDER -> R.string.rule_cond_sender
}

/**
 * Where the search box looks; any number can be on, but the last one cannot be turned off. The
 * chips share the full width equally.
 */
@Composable
private fun SearchFieldChips(selected: Set<TextField>, onChange: (Set<TextField>) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField.entries.forEach { field ->
            val on = field in selected
            FilterChip(
                selected = on,
                onClick = {
                    val next = if (on) selected - field else selected + field
                    if (next.isNotEmpty()) onChange(next)
                },
                label = {
                    Text(
                        stringResource(fieldLabel(field)),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                // Always an icon, so the label does not shift when the chip is toggled.
                leadingIcon = { ChipStateIcon(on) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** ✓ when on; ✕ in the label's muted color when off, so an off chip reads as inactive. */
@Composable
private fun ChipStateIcon(on: Boolean) {
    Icon(
        if (on) Icons.Filled.Check else Icons.Filled.Close,
        contentDescription = null,
        tint = if (on) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(FilterChipDefaults.IconSize),
    )
}

@Composable
private fun RegexChip(selected: Boolean, onChange: (Boolean) -> Unit) {
    FilterChip(
        selected = selected,
        onClick = { onChange(!selected) },
        label = { Text(stringResource(R.string.rule_mode_regex)) },
        // Always an icon, so the chip keeps its width and the card title does not shift.
        leadingIcon = { ChipStateIcon(selected) },
    )
}

@Composable
private fun ConditionField(
    @StringRes label: Int,
    icon: ImageVector,
    mode: MatchMode,
    pattern: String,
    invalid: Boolean,
    @StringRes errorRes: Int = R.string.rule_error_invalid_regex,
    @StringRes hintRes: Int? = null,
    onMode: (MatchMode) -> Unit,
    onPattern: (String) -> Unit,
) {
    val regex = mode == MatchMode.REGEX
    Column {
        OutlinedTextField(
            value = pattern,
            onValueChange = onPattern,
            label = { Text(stringResource(label)) },
            leadingIcon = { Icon(icon, contentDescription = null) },
            trailingIcon = {
                FilterChip(
                    selected = regex,
                    onClick = { onMode(if (regex) MatchMode.CONTAINS else MatchMode.REGEX) },
                    label = { Text(stringResource(R.string.rule_mode_regex)) },
                    leadingIcon = if (regex) {
                        { Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(end = 8.dp),
                )
            },
            singleLine = true,
            isError = invalid,
            modifier = Modifier.fillMaxWidth(),
        )
        AnimatedFieldMessage(
            text = when {
                invalid -> errorRes
                hintRes != null -> hintRes
                regex -> R.string.rule_cond_hint_regex
                else -> null
            },
            isError = invalid,
        )
    }
}

/**
 * Supporting text under a text field, drawn outside it so it can animate: it slides in and out
 * when it appears or goes away, and cross-fades when it changes, e.g. from a hint to an error.
 */
@Composable
private fun AnimatedFieldMessage(@StringRes text: Int?, isError: Boolean) {
    // Keeps the last message, so it stays visible while sliding out.
    val last = remember { IntArray(1) }
    if (text != null) last[0] = text
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        AnimatedContent(
            targetState = last[0] to isError,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "fieldMessage",
        ) { (res, error) ->
            Text(
                stringResource(res),
                style = MaterialTheme.typography.bodySmall,
                color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp),
            )
        }
    }
}

/** Choice tile that fills with the primary color and rounds out when selected. */
@Composable
private fun ActionOption(
    action: RuleAction,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val corner by animateDpAsState(
        targetValue = if (isSelected) 28.dp else 12.dp,
        animationSpec = motion.defaultSpatialSpec(),
        label = "corner",
    )
    val container by animateColorAsState(
        targetValue = if (isSelected) scheme.primary else scheme.surfaceContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "container",
    )
    val content by animateColorAsState(
        targetValue = if (isSelected) scheme.onPrimary else scheme.onSurface,
        animationSpec = motion.defaultEffectsSpec(),
        label = "content",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = content,
        modifier = modifier.semantics {
            selected = isSelected
            role = Role.RadioButton
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(actionIcon(action), contentDescription = null)
            Text(
                stringResource(actionLabel(action)),
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(actionDescription(action)),
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun TimeWindowEditor(
    startMinute: Int,
    endMinute: Int,
    days: Set<DayOfWeek>,
    onStart: (Int) -> Unit,
    onEnd: (Int) -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeTile(R.string.rule_time_from, startMinute, Modifier.weight(1f)) { pickStart = true }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TimeTile(R.string.rule_time_to, endMinute, Modifier.weight(1f)) { pickEnd = true }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DayOfWeek.values().forEach { d ->
                ToggleButton(
                    checked = d in days,
                    onCheckedChange = { onToggleDay(d) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) { Text(d.getDisplayName(TextStyle.SHORT, LocalLocale.current.platformLocale)) }
            }
        }
        Text(
            stringResource(R.string.rule_days_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (pickStart) {
        RuleTimePickerDialog(R.string.rule_time_from, startMinute, onConfirm = { onStart(it); pickStart = false }, onDismiss = { pickStart = false })
    }
    if (pickEnd) {
        RuleTimePickerDialog(R.string.rule_time_to, endMinute, onConfirm = { onEnd(it); pickEnd = false }, onDismiss = { pickEnd = false })
    }
}

@Composable
private fun TimeTile(@StringRes label: Int, minute: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
            Text(formatMinute(minute), style = MaterialTheme.typography.headlineMediumEmphasized)
        }
    }
}

@Composable
private fun AppAvatar(pkg: String, appInfo: AppInfoCache, modifier: Modifier = Modifier) {
    if (pkg == SMS_PACKAGE_TOKEN) {
        Icon(Icons.Filled.Sms, contentDescription = null, modifier = modifier)
    } else {
        AppIcon(pkg, appInfo, modifier)
    }
}

@Composable
private fun AppPickerSheet(
    apps: List<AppEntry>?,
    appInfo: AppInfoCache,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val smsLabel = stringResource(R.string.rule_app_sms)
    val entries = remember(apps, query, smsLabel) {
        val all = listOf(AppEntry(SMS_PACKAGE_TOKEN, smsLabel)) + apps.orEmpty()
        val q = query.trim()
        if (q.isEmpty()) all else all.filter { it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxHeight(0.9f).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.rule_apps_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            )
            if (apps == null) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(entries, key = { _, entry -> entry.pkg }) { i, entry ->
                    SegmentedListItem(
                        checked = entry.pkg in selected,
                        onCheckedChange = { onToggle(entry.pkg) },
                        shapes = ListItemDefaults.segmentedShapes(i, entries.size),
                        colors = segmentColors(),
                        leadingContent = { AppAvatar(entry.pkg, appInfo, Modifier.size(36.dp)) },
                        trailingContent = { Checkbox(checked = entry.pkg in selected, onCheckedChange = null) },
                        supportingContent = if (entry.pkg != SMS_PACKAGE_TOKEN) {
                            { Text(entry.pkg, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        } else {
                            null
                        },
                    ) {
                        Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Button(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.align(Alignment.End).padding(vertical = 12.dp),
            ) {
                Text(stringResource(R.string.rule_apps_done))
            }
        }
    }
}

/** Regex examples shown in the help dialog; patterns are code, so they are not translated. */
private val regexHelpExamples = listOf(
    "kargo|teslim|paket" to R.string.rule_help_regex_any,
    "(?=.*kargo)(?=.*teslim)" to R.string.rule_help_regex_all,
    "\\beft\\b" to R.string.rule_help_regex_word,
    "hesap.{0,30}kilit" to R.string.rule_help_regex_gap,
)

@Composable
private fun ConditionHelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null) },
        title = { Text(stringResource(R.string.rule_help_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HelpSection(R.string.rule_mode_contains, R.string.rule_help_contains)
                HelpSection(R.string.rule_mode_regex, R.string.rule_help_regex)
                regexHelpExamples.forEach { (pattern, description) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            pattern,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        Text(
                            stringResource(description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(stringResource(R.string.rule_help_regex_case), style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
                HelpSection(R.string.rule_help_combine_title, R.string.rule_help_combine)
                HorizontalDivider()
                HelpSection(R.string.rule_help_any_exclude_title, R.string.rule_help_any_exclude)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.rule_help_close)) }
        },
    )
}

@Composable
private fun HelpSection(@StringRes title: Int, @StringRes body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RuleTimePickerDialog(
    @StringRes title: Int,
    initialMinute: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = initialMinute / 60,
        initialMinute = initialMinute % 60,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(bottom = 20.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text(stringResource(R.string.rule_time_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.rule_time_cancel)) }
        },
    ) { TimePicker(state = state) }
}

@Composable
private fun DryRunSheet(
    result: DryRunResult,
    appInfo: AppInfoCache,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxHeight(0.85f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.rule_dry_run_title), style = MaterialTheme.typography.titleLargeEmphasized)
            Text(
                stringResource(
                    R.string.rule_dry_run_summary,
                    result.totalChecked,
                    result.matchedCount,
                    result.changedCount,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (result.items.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.rule_dry_run_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    itemsIndexed(result.items, key = { _, item -> item.record.id }) { i, item ->
                        val snap = item.record.snapshot
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = segmentShape(i, result.items.size),
                            color = segmentColor,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(snap.packageName, appInfo, Modifier.size(36.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        snap.title.ifBlank { snap.appLabel },
                                        style = MaterialTheme.typography.titleSmallEmphasized,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (snap.text.isNotBlank()) {
                                        Text(
                                            snap.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (item.changed) {
                                    Text(
                                        stringResource(
                                            R.string.rule_dry_run_changed,
                                            stringResource(decisionLabel(item.oldDecision)),
                                            stringResource(decisionLabel(item.newDecision)),
                                        ),
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    DecisionBadge(item.newDecision, levelColor = null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Outlined, so the level color stays visible on both the checked and the unchecked button. */
@Composable
private fun LevelDot(color: Color) {
    Box(
        Modifier
            .size(12.dp)
            .background(color, CircleShape)
            .border(1.5.dp, LocalContentColor.current, CircleShape),
    )
}
