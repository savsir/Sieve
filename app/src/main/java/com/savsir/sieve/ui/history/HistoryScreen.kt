@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.history

import android.content.ActivityNotFoundException
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.data.history.HistoryRecord
import com.savsir.sieve.notify.OpenIntents
import com.savsir.sieve.service.AppInfoCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@StringRes
internal fun decisionLabel(kind: DecisionKind): Int = when (kind) {
    DecisionKind.PRIORITIZED -> R.string.decision_prioritized
    DecisionKind.BLOCKED -> R.string.decision_blocked
    DecisionKind.STACKED -> R.string.decision_stacked
    DecisionKind.THROTTLED -> R.string.decision_throttled
    DecisionKind.PASSED -> R.string.decision_passed
    DecisionKind.PASSED_LOW_SCORE -> R.string.decision_passed_low_score
}

internal fun relativeTime(millis: Long): String =
    DateUtils.getRelativeTimeSpanString(millis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

/** App launcher icon, converted to a bitmap off the main thread and cached per package. */
@Composable
internal fun AppIcon(pkg: String, appInfo: AppInfoCache, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, pkg) {
        value = withContext(Dispatchers.Default) {
            try {
                appInfo.icon(pkg)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    } else {
        Box(modifier)
    }
}

private const val ICON_PX = 96

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, onCreateRule: (HistoryRecord) -> Unit) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val message = stringResource(R.string.history_snackbar_important)
    val actionLabel = stringResource(R.string.history_create_rule)

    LaunchedEffect(viewModel) {
        viewModel.suggestRule.collect { record ->
            snackbarHost.currentSnackbarData?.dismiss()
            val result = snackbarHost.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) onCreateRule(record)
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.nav_history)) },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "filters") {
                FilterBar(
                    ui = ui,
                    onFilter = viewModel::setFilter,
                    onPackage = viewModel::setPackage,
                )
            }
            if (!ui.loaded) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                }
            } else if (ui.items.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.history_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            } else {
                items(ui.items, key = { it.id }) { record ->
                    HistoryRow(
                        record = record,
                        ui = ui,
                        appInfo = viewModel.appInfo,
                        onFeedback = { important -> viewModel.markFeedback(record, important) },
                        onCreateRule = { onCreateRule(record) },
                    )
                }
            }
        }
    }
}

/**
 * One horizontally scrolling row: app picker first, then the decision filters. The row bleeds past the
 * page padding to the screen edges and fades out on any side that has more chips, so the cut-off chip
 * reads as "keep scrolling" instead of looking like the end of the list.
 */
@Composable
private fun FilterBar(ui: HistoryUiState, onFilter: (DecisionKind?) -> Unit, onPackage: (String?) -> Unit) {
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        modifier = Modifier
            .bleedHorizontally(PAGE_PADDING)
            .fadingEdges(listState, FADE_WIDTH),
        contentPadding = PaddingValues(horizontal = PAGE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "apps") { AppFilterChip(ui, onPackage) }
        item(key = "divider") {
            VerticalDivider(Modifier.height(24.dp).padding(horizontal = 4.dp))
        }
        item(key = "all") {
            FilterChip(
                selected = ui.filter == null,
                onClick = { onFilter(null) },
                label = { Text(stringResource(R.string.history_filter_all)) },
            )
        }
        items(FILTER_KINDS, key = { it.name }) { kind ->
            FilterChip(
                selected = ui.filter == kind,
                onClick = { onFilter(if (ui.filter == kind) null else kind) },
                label = { Text(stringResource(decisionLabel(kind))) },
            )
        }
    }
}

@Composable
private fun AppFilterChip(ui: HistoryUiState, onPackage: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = ui.packages.firstOrNull { it.first == ui.pkg }?.second
    Box {
        FilterChip(
            selected = ui.pkg != null,
            onClick = { expanded = true },
            label = { Text(selectedLabel ?: stringResource(R.string.history_filter_all_apps)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history_filter_all_apps)) },
                onClick = {
                    expanded = false
                    onPackage(null)
                },
            )
            ui.packages.forEach { (pkg, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onPackage(pkg)
                    },
                )
            }
        }
    }
}

/** Widens the element by [bleed] on both sides, cancelling the parent's horizontal padding. */
private fun Modifier.bleedHorizontally(bleed: Dp): Modifier = layout { measurable, constraints ->
    val extra = bleed.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + extra,
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
        ),
    )
    layout(placeable.width - extra, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** Fades the content out at whichever edge still has items scrolled out of view. */
private fun Modifier.fadingEdges(state: LazyListState, width: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = width.toPx()
        if (state.canScrollBackward) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = 0f, endX = w),
                size = Size(w, size.height),
                blendMode = BlendMode.DstOut,
            )
        }
        if (state.canScrollForward) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.Black),
                    startX = size.width - w,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - w, 0f),
                size = Size(w, size.height),
                blendMode = BlendMode.DstOut,
            )
        }
    }

private val PAGE_PADDING = 16.dp
private val FADE_WIDTH = 32.dp

@Composable
private fun HistoryRow(
    record: HistoryRecord,
    ui: HistoryUiState,
    appInfo: AppInfoCache,
    onFeedback: (Boolean) -> Unit,
    onCreateRule: () -> Unit,
) {
    val context = LocalContext.current
    val snap = record.snapshot
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                AppIcon(snap.packageName, appInfo, Modifier.size(40.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        snap.title.ifBlank { snap.appLabel },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (snap.text.isNotBlank()) {
                        Text(
                            snap.text,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "${snap.appLabel} · ${relativeTime(snap.postedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DecisionBadge(record, ui)
            }
            Text(
                reasonText(record, ui),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FeedbackButton(
                    selected = record.feedback == true,
                    label = stringResource(R.string.history_important),
                    onClick = { onFeedback(true) },
                )
                FeedbackButton(
                    selected = record.feedback == false,
                    label = stringResource(R.string.history_not_important),
                    onClick = { onFeedback(false) },
                )
                TextButton(onClick = onCreateRule) { Text(stringResource(R.string.history_create_rule)) }
                TextButton(
                    onClick = {
                        try {
                            context.startActivity(OpenIntents.openOriginalIntent(context, snap.key, snap.packageName))
                        } catch (e: ActivityNotFoundException) {
                            // OpenOriginalActivity is our own component; nothing to fall back to.
                        }
                    },
                ) { Text(stringResource(R.string.history_open)) }
            }
        }
    }
}

@Composable
private fun FeedbackButton(selected: Boolean, label: String, onClick: () -> Unit) {
    if (selected) {
        FilledTonalButton(onClick = onClick) { Text(label) }
    } else {
        TextButton(onClick = onClick) { Text(label) }
    }
}

@Composable
private fun DecisionBadge(record: HistoryRecord, ui: HistoryUiState) {
    DecisionBadge(record.decision, record.level?.let { ui.levelColors[it] })
}

/** Decision label; a prioritized row takes its level's color so it stands out from the rest. */
@Composable
internal fun DecisionBadge(decision: DecisionKind, levelColor: Int?) {
    val container: Color
    val content: Color
    if (decision == DecisionKind.PRIORITIZED && levelColor != null) {
        container = Color(levelColor)
        content = if (container.luminance() > 0.5f) Color.Black else Color.White
    } else {
        container = MaterialTheme.colorScheme.secondaryContainer
        content = MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
        Text(
            stringResource(decisionLabel(decision)),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun reasonText(record: HistoryRecord, ui: HistoryUiState): String {
    val names = record.matchedRuleIds.mapNotNull { ui.ruleNames[it] }
    if (names.isNotEmpty()) {
        val shown = names.take(MAX_RULE_NAMES).joinToString(", ")
        val extra = names.size - MAX_RULE_NAMES
        val joined = if (extra > 0) "$shown +$extra" else shown
        return stringResource(R.string.history_reason_rules, joined)
    }
    return stringResource(R.string.history_reason_none)
}

private const val MAX_RULE_NAMES = 2

/** PASSED_LOW_SCORE is no longer produced, so it gets no filter chip; old rows still show unfiltered. */
private val FILTER_KINDS = DecisionKind.entries.filter { it != DecisionKind.PASSED_LOW_SCORE }
