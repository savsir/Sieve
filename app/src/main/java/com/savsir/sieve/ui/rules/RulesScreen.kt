@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.rules

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import kotlinx.coroutines.launch

@StringRes
internal fun actionLabel(action: RuleAction): Int = when (action) {
    RuleAction.PRIORITIZE -> R.string.rule_action_prioritize
    RuleAction.BLOCK -> R.string.rule_action_block
    RuleAction.STACK -> R.string.rule_action_stack
    RuleAction.THROTTLE -> R.string.rule_action_throttle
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
private fun SortMenu(selected: RuleSort, onSelect: (RuleSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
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
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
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

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.nav_rules)) },
                actions = {
                    if (ui.sections.isNotEmpty()) SortMenu(selected = ui.sort, onSelect = viewModel::setSort)
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.rules_add))
            }
        },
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (ui.sections.isEmpty()) {
                item("empty") {
                    Text(
                        text = stringResource(R.string.rules_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            RuleSection.values().forEach { section ->
                val rules = ui.sections[section].orEmpty()
                if (rules.isNotEmpty()) {
                    item("header_${section.name}") {
                        Text(
                            text = stringResource(sectionTitle(section)),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(rules, key = { it.id }) { rule ->
                        RuleRow(
                            rule = rule,
                            levelColors = ui.levelColors,
                            invalidRegex = rule.id in ui.invalidRegexIds,
                            onToggle = { viewModel.setEnabled(rule, it) },
                            onClick = { onEdit(rule.id) },
                            onDelete = { onFailed -> viewModel.delete(rule, onFailed) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleRow(
    rule: Rule,
    levelColors: Map<Level, Int>,
    invalidRegex: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: (onFailed: () -> Unit) -> Unit,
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
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.large)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.rules_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    actionIcon(rule.action),
                    contentDescription = stringResource(actionLabel(rule.action)),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val level = rule.level
                        if (rule.action == RuleAction.PRIORITIZE && level != null) {
                            val argb = levelColors[level]
                            if (argb != null) {
                                Box(Modifier.size(10.dp).background(Color(argb), CircleShape))
                            }
                        }
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = pluralStringResource(R.plurals.rules_hits, hits, hits),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (invalidRegex) {
                        AssistChip(
                            onClick = onClick,
                            label = { Text(stringResource(R.string.rules_invalid_regex)) },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggle,
                )
            }
        }
    }
}
