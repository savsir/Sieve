@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.presets.displayName
import com.savsir.sieve.ui.components.EmptyState
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.SieveDetailBar
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColors

/** The added starter rules and the ones that can still be added, kept apart from the user's own rules on [RulesScreen]. */
@Composable
fun PresetRulesScreen(
    viewModel: RulesViewModel,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val addable by viewModel.addable.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    DeletedRuleSnackbar(viewModel, snackbarHost)

    Scaffold(
        topBar = {
            SieveDetailBar(
                title = stringResource(R.string.rules_presets_title),
                onBack = onBack,
                actions = {
                    if (ui.presets.isNotEmpty()) SortMenu(selected = ui.sort, onSelect = viewModel::setSort)
                },
            )
        },
        containerColor = pageColor,
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        val available = addable
        if (!ui.loaded || available == null) {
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
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            if (ui.presets.isEmpty() && available.isEmpty()) {
                item("empty") {
                    EmptyState(Icons.AutoMirrored.Filled.List, stringResource(R.string.rules_presets_empty))
                }
            }
            PRESET_SECTIONS.forEach { section -> ruleSection(section, ui, viewModel, onEdit) }
            if (available.isNotEmpty()) {
                item("header_available") { SectionHeader(stringResource(R.string.rules_presets_available)) }
                itemsIndexed(available, key = { _, rule -> "add_${rule.presetId ?: rule.name}" }) { i, rule ->
                    SegmentedListItem(
                        onClick = { viewModel.addPreset(rule) },
                        shapes = ListItemDefaults.segmentedShapes(i, available.size),
                        modifier = Modifier.animateItem(),
                        colors = segmentColors(),
                        leadingContent = { RuleIcon(rule, ui.levelColors) },
                        trailingContent = {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.rules_add))
                        },
                        supportingContent = { Text(stringResource(actionLabel(rule.action))) },
                    ) {
                        Text(rule.displayName(LocalContext.current.resources), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
