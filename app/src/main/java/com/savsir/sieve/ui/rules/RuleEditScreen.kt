@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.rules

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextField
import com.savsir.sieve.ui.components.ConfirmDialog
import com.savsir.sieve.ui.components.ConnectedChoiceRow
import com.savsir.sieve.ui.components.ShapedIcon
import com.savsir.sieve.ui.components.SieveDetailBar
import com.savsir.sieve.ui.components.SieveSwitch
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColor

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
    val status by viewModel.status.collectAsStateWithLifecycle()
    val levelColors by viewModel.levelColors.collectAsStateWithLifecycle()
    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
    val saving = status.saving
    val apps = status.apps

    var discardDialog by remember { mutableStateOf(false) }
    val requestClose = { if (hasUnsavedChanges && !saving) discardDialog = true else onClose() }
    BackHandler(enabled = hasUnsavedChanges && !saving) { discardDialog = true }

    if (discardDialog) {
        ConfirmDialog(
            title = R.string.rule_unsaved_title,
            message = R.string.rule_unsaved_message,
            confirmLabel = R.string.rule_unsaved_discard,
            dismissLabel = R.string.rule_unsaved_keep_editing,
            icon = Icons.Filled.ErrorOutline,
            onConfirm = onClose,
            onDismiss = { discardDialog = false },
        )
    }

    val f = form
    val titleRes = if (f != null && f.id != 0L) R.string.rule_edit_title else R.string.rule_new_title
    var appPicker by remember { mutableStateOf(false) }
    var helpDialog by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }

    if (helpDialog) ConditionHelpDialog(onDismiss = { helpDialog = false })

    if (deleteDialog) {
        ConfirmDialog(
            title = R.string.rules_confirm_delete_title,
            message = R.string.rule_delete_message,
            confirmLabel = R.string.rules_delete,
            icon = Icons.Filled.Delete,
            onConfirm = { viewModel.delete(onClose) },
            onDismiss = { deleteDialog = false },
        )
    }

    // Motion for switching between the single search box and separate fields.
    val layoutEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val layoutSpatialSize = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()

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
                if (status.notFound) {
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
            if (status.saveFailed) ErrorBanner(R.string.rule_save_failed)
            if (status.deleteFailed) ErrorBanner(R.string.rule_delete_failed)
            if (RuleFormError.NoCondition in errors) ErrorBanner(R.string.rule_error_no_condition)

            OutlinedTextField(
                value = f.name,
                onValueChange = { v -> viewModel.update { it.copy(name = v) } },
                label = { Text(stringResource(R.string.rule_name)) },
                placeholder = { Text(stringResource(R.string.rule_name_hint)) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                singleLine = true,
                isError = RuleFormError.NameEmpty in errors,
                supportingText = errorText(RuleFormError.NameEmpty in errors, R.string.rule_error_name_empty),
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
                        color = if (RuleFormError.AllowlistAppsRequired in errors) {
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
                trailing = {
                    // The regex switch belongs to the single search box only. It only fades and keeps
                    // its place, so the card title does not move while the fields below change.
                    val regexAlpha by animateFloatAsState(
                        targetValue = if (f.advanced) 0f else 1f,
                        animationSpec = layoutEffects,
                        label = "regexChipAlpha",
                    )
                    Box(
                        Modifier
                            .graphicsLayer { alpha = regexAlpha }
                            .then(if (f.advanced) Modifier.clearAndSetSemantics {} else Modifier),
                    ) {
                        RegexChip(selected = f.regex) { on ->
                            if (!f.advanced) {
                                val m = if (on) MatchMode.REGEX else MatchMode.CONTAINS
                                viewModel.update { it.withSharedMode(m) }
                            }
                        }
                    }
                },
            ) {
                // Fades through to the other layout while the card resizes to it.
                AnimatedContent(
                    targetState = f.advanced,
                    transitionSpec = {
                        fadeIn(layoutEffects) togetherWith fadeOut(layoutEffects) using
                            SizeTransform(clip = true) { _, _ -> layoutSpatialSize }
                    },
                    label = "conditionsLayout",
                ) { advanced ->
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (advanced) {
                            ConditionSlot.entries.forEach { slot ->
                                val ui = slot.ui
                                ConditionField(
                                    label = ui.label,
                                    icon = ui.icon,
                                    input = f[slot],
                                    invalid = RuleFormError.InvalidRegex(slot) in errors,
                                    errorRes = ui.errorRes,
                                    hintRes = ui.hintRes,
                                    onInput = { input -> viewModel.update { it.withCondition(slot) { input } } },
                                )
                                if (slot == ConditionSlot.ANY_TEXT) {
                                    SearchFieldChips(f.anyTextFields) { fields ->
                                        viewModel.update { it.copy(anyTextFields = fields) }
                                    }
                                }
                            }
                        } else {
                            SimpleConditions(
                                form = f,
                                anyTextInvalid = RuleFormError.InvalidRegex(ConditionSlot.ANY_TEXT) in errors,
                                excludeInvalid = RuleFormError.InvalidRegex(ConditionSlot.EXCLUDE) in errors,
                                onUpdate = viewModel::update,
                            )
                        }
                    }
                }
                LayoutSwitch(form = f, onAdvanced = viewModel::setAdvanced)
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
                        if (RuleFormError.LevelRequired in errors) {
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
                        val throttleError = RuleFormError.ThrottleWindowRequired in errors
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
                enabled = !status.dryRunning && !saving,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (status.dryRunning) {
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

        val result = status.dryRun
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
                value = form[ConditionSlot.ANY_TEXT].pattern,
                onValueChange = { p -> onUpdate { it.withCondition(ConditionSlot.ANY_TEXT) { c -> c.copy(pattern = p) } } },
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
        targetState = excludeOpen || form[ConditionSlot.EXCLUDE].pattern.isNotBlank(),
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
                    value = form[ConditionSlot.EXCLUDE].pattern,
                    onValueChange = { p ->
                        excludeOpen = true
                        onUpdate { it.withCondition(ConditionSlot.EXCLUDE) { c -> c.copy(pattern = p) } }
                    },
                    label = { Text(stringResource(R.string.rule_cond_exclude)) },
                    leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = {
                            excludeOpen = false
                            onUpdate { it.withCondition(ConditionSlot.EXCLUDE) { c -> c.copy(pattern = "") } }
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

/** Switches the conditions between the single search box and separate fields per text. */
@Composable
private fun LayoutSwitch(form: RuleForm, onAdvanced: (Boolean) -> Unit) {
    val canSimplify = remember(form) { !form.advanced || !needsAdvanced(form.toRule()) }
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val spatialSize = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    // The icon turns half a circle each way, so the switch reads as a toggle.
    val iconTurn by animateFloatAsState(
        targetValue = if (form.advanced) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "layoutIconTurn",
    )
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { onAdvanced(!form.advanced) }, enabled = canSimplify) {
            Icon(
                Icons.Filled.Tune,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize).rotate(iconTurn),
            )
            AnimatedContent(
                targetState = form.advanced,
                transitionSpec = {
                    fadeIn(effects) togetherWith fadeOut(effects) using SizeTransform(clip = false) { _, _ -> spatialSize }
                },
                label = "layoutLabel",
            ) { advanced ->
                Text(
                    stringResource(if (advanced) R.string.rule_layout_simple else R.string.rule_layout_advanced),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = !canSimplify,
            enter = fadeIn(effects) + expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
            exit = fadeOut(effects) + shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
        ) {
            Text(
                stringResource(R.string.rule_layout_simple_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** How a [ConditionSlot] looks in the advanced layout. */
private class SlotUi(
    @param:StringRes val label: Int,
    val icon: ImageVector,
    @param:StringRes val errorRes: Int = R.string.rule_error_invalid_regex,
    @param:StringRes val hintRes: Int? = null,
)

private val ConditionSlot.ui: SlotUi
    get() = when (this) {
        ConditionSlot.ANY_TEXT -> SlotUi(
            R.string.rule_cond_search,
            Icons.Filled.Search,
            errorRes = R.string.rule_error_invalid_any_text_regex,
        )
        ConditionSlot.TITLE -> SlotUi(R.string.rule_cond_title, Icons.Filled.Title)
        ConditionSlot.TEXT -> SlotUi(R.string.rule_cond_text, Icons.AutoMirrored.Filled.Notes)
        ConditionSlot.SENDER -> SlotUi(R.string.rule_cond_sender, Icons.Filled.Person)
        ConditionSlot.EXCLUDE -> SlotUi(
            R.string.rule_cond_exclude,
            Icons.Filled.Block,
            errorRes = R.string.rule_error_invalid_exclude_regex,
            hintRes = R.string.rule_cond_exclude_desc,
        )
    }

@Composable
private fun ConditionField(
    @StringRes label: Int,
    icon: ImageVector,
    input: ConditionInput,
    invalid: Boolean,
    @StringRes errorRes: Int,
    @StringRes hintRes: Int?,
    onInput: (ConditionInput) -> Unit,
) {
    val regex = input.regex
    Column {
        OutlinedTextField(
            value = input.pattern,
            onValueChange = { p -> onInput(input.copy(pattern = p)) },
            label = { Text(stringResource(label)) },
            leadingIcon = { Icon(icon, contentDescription = null) },
            trailingIcon = {
                FilterChip(
                    selected = regex,
                    onClick = { onInput(input.copy(mode = if (regex) MatchMode.CONTAINS else MatchMode.REGEX)) },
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
