@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.rules

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSort
import com.savsir.sieve.core.presets.displayName
import com.savsir.sieve.ui.components.EmptyState
import com.savsir.sieve.ui.components.SearchField
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.ShapedIcon
import com.savsir.sieve.ui.components.SieveSwitch
import com.savsir.sieve.ui.components.SieveTopBar
import com.savsir.sieve.ui.components.contentColorOn
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColors
import com.savsir.sieve.ui.components.segmentShape
import kotlinx.coroutines.launch

@StringRes
internal fun actionLabel(action: RuleAction): Int = when (action) {
    RuleAction.PRIORITIZE -> R.string.rule_action_prioritize
    RuleAction.BLOCK -> R.string.rule_action_block
    RuleAction.STACK -> R.string.rule_action_stack
    RuleAction.THROTTLE -> R.string.rule_action_throttle
    RuleAction.DIGEST -> R.string.rule_action_digest
    RuleAction.ALLOWLIST -> R.string.rule_action_allowlist
}

@StringRes
internal fun levelLabel(level: Level): Int = when (level) {
    Level.CRITICAL -> R.string.level_critical
    Level.HIGH -> R.string.level_high
    Level.NORMAL -> R.string.level_normal
}

internal fun actionIcon(action: RuleAction): ImageVector = when (action) {
    RuleAction.PRIORITIZE -> Icons.Filled.NotificationsActive
    RuleAction.BLOCK -> Icons.Filled.Block
    RuleAction.STACK -> Icons.Filled.Layers
    RuleAction.THROTTLE -> Icons.Filled.Timer
    RuleAction.DIGEST -> Icons.Filled.Inbox
    RuleAction.ALLOWLIST -> Icons.Filled.DoneAll
}

@StringRes
private fun sectionTitle(section: RuleSection): Int = when (section) {
    RuleSection.FINANCE_SECURITY -> R.string.rules_section_finance
    RuleSection.NOISE -> R.string.rules_section_noise
    RuleSection.MINE -> R.string.rules_section_mine
}

@StringRes
private fun sortLabel(sort: RuleSort): Int = when (sort) {
    RuleSort.ADDED -> R.string.rules_sort_added
    RuleSort.NAME -> R.string.rules_sort_name
    RuleSort.ACTION -> R.string.rules_sort_action
}

@Composable
internal fun SortMenu(selected: RuleSort, onSelect: (RuleSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.rules_sort))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RuleSort.values().forEach { sort ->
                val isSelected = sort == selected
                DropdownMenuItem(
                    text = { Text(stringResource(sortLabel(sort))) },
                    onClick = {
                        expanded = false
                        onSelect(sort)
                    },
                    modifier = Modifier.semantics { this.selected = isSelected },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
fun RulesScreen(
    viewModel: RulesViewModel,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenPresets: () -> Unit,
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    DeletedRuleSnackbar(viewModel, snackbarHost)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.imePadding().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SieveTopBar(
                title = stringResource(R.string.nav_rules),
                actions = {
                    if (ui.mine.isNotEmpty()) SortMenu(selected = ui.sort, onSelect = viewModel::setSort)
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.rules_add))
            }
        },
        containerColor = pageColor,
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        if (!ui.loaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LoadingIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item("search") {
                SearchField(
                    query = viewModel.query,
                    onQueryChange = viewModel::search,
                    label = stringResource(R.string.rules_search),
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                )
            }
            val results = ui.results
            if (results != null) {
                if (results.values.all { it.isEmpty() }) {
                    item("no_results") {
                        EmptyState(Icons.Filled.SearchOff, stringResource(R.string.rules_search_empty))
                    }
                }
                (listOf(RuleSection.MINE) + PRESET_SECTIONS).forEach { section ->
                    ruleSection(section, ui, viewModel, onEdit, results[section].orEmpty())
                }
            } else {
                item("presets") { PresetsLink(ui.presets, onOpenPresets) }
                if (ui.mine.isEmpty()) {
                    item("empty") {
                        EmptyState(Icons.AutoMirrored.Filled.List, stringResource(R.string.rules_empty))
                    }
                }
                ruleSection(RuleSection.MINE, ui, viewModel, onEdit)
            }
        }
    }
}

/** Opens the starter rules page. */
@Composable
private fun PresetsLink(presets: List<Rule>, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(0, 1),
        colors = segmentColors(),
        leadingContent = { ShapedIcon(Icons.Filled.AutoAwesome, size = 44.dp) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        supportingContent = {
            Text(
                if (presets.isEmpty()) {
                    stringResource(R.string.rules_presets_none_added)
                } else {
                    stringResource(R.string.rules_presets_summary, presets.count { it.enabled }, presets.size)
                }
            )
        },
    ) {
        Text(stringResource(R.string.rules_presets_title))
    }
}

/** Offers undo after each delete made on this screen. */
@Composable
internal fun DeletedRuleSnackbar(viewModel: RulesViewModel, snackbarHost: SnackbarHostState) {
    val deletedMessage = stringResource(R.string.rules_deleted)
    val undoLabel = stringResource(R.string.rules_undo)

    LaunchedEffect(viewModel) {
        viewModel.deleted.collect { rule ->
            snackbarHost.currentSnackbarData?.dismiss()
            val result = snackbarHost.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restore(rule)
        }
    }
}

/** Header and [rules] of [section]; nothing when there are none. */
internal fun LazyListScope.ruleSection(
    section: RuleSection,
    ui: RulesUiState,
    viewModel: RulesViewModel,
    onEdit: (Long) -> Unit,
    rules: List<Rule> = ui.sections[section].orEmpty(),
) {
    if (rules.isEmpty()) return
    item("header_${section.name}") {
        SectionHeader(stringResource(sectionTitle(section)))
    }
    itemsIndexed(rules, key = { _, rule -> rule.id }) { i, rule ->
        RuleRow(
            rule = rule,
            index = i,
            count = rules.size,
            modifier = Modifier.animateItem(),
            levelColors = ui.levelColors,
            invalidRegex = rule.id in ui.invalidRegexIds,
            falseAlarms = ui.falseAlarmCounts[rule.id] ?: 0,
            onToggle = { viewModel.setEnabled(rule, it) },
            onClick = { onEdit(rule.id) },
            onDelete = { onFailed -> viewModel.delete(rule, onFailed) },
        )
    }
}

@Composable
private fun RuleRow(
    rule: Rule,
    index: Int,
    count: Int,
    levelColors: Map<Level, Int>,
    invalidRegex: Boolean,
    falseAlarms: Int,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: (onFailed: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentDelete by rememberUpdatedState(onDelete)
    // The swipe state keeps its first confirmValueChange lambda, so read the flag through rememberUpdatedState.
    val needsConfirm by rememberUpdatedState(sectionOf(rule) == RuleSection.FINANCE_SECURITY || rule.level == Level.CRITICAL)
    var confirming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // The swipe state is created after the lambdas that need it, so it is reached through this holder.
    val stateHolder = remember { mutableStateOf<SwipeToDismissBoxState?>(null) }
    val resetSwipe: () -> Unit = remember { { scope.launch { stateHolder.value?.reset() }; Unit } }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                if (needsConfirm) {
                    confirming = true
                    false
                } else {
                    currentDelete { resetSwipe() }
                    true
                }
            } else {
                false
            }
        },
    )
    stateHolder.value = dismissState
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.rules_confirm_delete_title)) },
            text = { Text(stringResource(R.string.rules_confirm_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    currentDelete { resetSwipe() }
                }) { Text(stringResource(R.string.rules_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.rule_time_cancel)) }
            },
        )
    }
    val hits = rule.hitCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            // Only while swiping: the row's corners morph when pressed and would let the red show through.
            if (dismissState.dismissDirection != SwipeToDismissBoxValue.Settled) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.errorContainer, segmentShape(index, count))
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.rules_delete),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
    ) {
        SegmentedListItem(
            onClick = onClick,
            shapes = ListItemDefaults.segmentedShapes(index, count),
            colors = segmentColors(),
            leadingContent = { RuleIcon(rule, levelColors) },
            trailingContent = { SieveSwitch(checked = rule.enabled, onCheckedChange = onToggle) },
            supportingContent = {
                Column {
                    val hitsText = pluralStringResource(R.plurals.rules_hits, hits, hits)
                    val summary = if (falseAlarms > 0) {
                        "$hitsText · ${stringResource(R.string.rules_false_alarms, falseAlarms)}"
                    } else {
                        hitsText
                    }
                    Text(summary)
                    if (invalidRegex) {
                        AssistChip(
                            onClick = onClick,
                            label = { Text(stringResource(R.string.rules_invalid_regex)) },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            },
        ) {
            Text(rule.displayName(LocalContext.current.resources), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Action icon; a prioritizing rule takes the color of its level. */
@Composable
internal fun RuleIcon(rule: Rule, levelColors: Map<Level, Int>) {
    val levelColor = if (rule.action == RuleAction.PRIORITIZE) rule.level?.let { levelColors[it] } else null
    val container = if (levelColor != null) Color(levelColor) else MaterialTheme.colorScheme.secondaryContainer
    ShapedIcon(
        icon = actionIcon(rule.action),
        contentDescription = stringResource(actionLabel(rule.action)),
        polygon = if (levelColor != null) MaterialShapes.Cookie9Sided else MaterialShapes.Cookie4Sided,
        container = container,
        content = if (levelColor != null) contentColorOn(container) else MaterialTheme.colorScheme.onSecondaryContainer,
        size = 44.dp,
    )
}
