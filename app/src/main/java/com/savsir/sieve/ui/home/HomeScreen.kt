@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.home

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.data.history.HistoryRecord
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.components.AppIcon
import com.savsir.sieve.ui.components.DecisionBadge
import com.savsir.sieve.ui.components.EmptyState
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.ShapedIcon
import com.savsir.sieve.ui.components.SieveTopBar
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColor
import com.savsir.sieve.ui.components.segmentColors
import com.savsir.sieve.ui.history.relativeTime
import com.savsir.sieve.ui.onboarding.appDetailsIntent
import com.savsir.sieve.ui.onboarding.appNotificationSettingsIntent
import com.savsir.sieve.ui.onboarding.generalSettingsIntent
import com.savsir.sieve.ui.onboarding.listenerIntent
import com.savsir.sieve.ui.onboarding.startSafely

@Composable
fun HomeScreen(viewModel: HomeViewModel, onOpenHistory: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val levelColors by viewModel.levelColors.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SieveTopBar(title = stringResource(R.string.app_name), scrollBehavior = scrollBehavior)
        },
        containerColor = pageColor,
    ) { padding ->
        val s = state
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LoadingIndicator()
            }
            return@Scaffold
        }
        val context = LocalContext.current
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            // The recent rows form one segmented group; the blocks above bring their own spacing.
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item(key = "status") { StatusCard(s, context, Modifier.padding(bottom = BLOCK_GAP)) }
            items(s.warnings.filter { it.isSecondary() }, key = { it.name }) { w ->
                WarningCard(w, context, Modifier.animateItem().padding(bottom = BLOCK_GAP))
            }
            item(key = "tiles") { StatTiles(s.today) }
            item(key = "recent_header") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    SectionHeader(stringResource(R.string.home_recent_title), Modifier.weight(1f))
                    TextButton(onClick = onOpenHistory, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.home_see_all))
                    }
                }
            }
            if (s.recent.isEmpty()) {
                item(key = "recent_empty") {
                    EmptyState(Icons.Filled.History, stringResource(R.string.home_recent_empty))
                }
            } else {
                itemsIndexed(s.recent, key = { _, r -> r.id }) { i, r ->
                    RecentRow(
                        r = r,
                        index = i,
                        count = s.recent.size,
                        appInfo = viewModel.appInfo,
                        levelColors = levelColors,
                        onClick = onOpenHistory,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

private val BLOCK_GAP = 10.dp

private fun HomeWarning.isSecondary(): Boolean =
    this == HomeWarning.POST_PERMISSION_MISSING || this == HomeWarning.DND_MISSING

@Composable
private fun StatusCard(s: HomeState, context: Context, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = if (s.listenerOk) scheme.primaryContainer else scheme.errorContainer,
        contentColor = if (s.listenerOk) scheme.onPrimaryContainer else scheme.onErrorContainer,
    ) {
        Row(
            Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIcon(
                icon = if (s.listenerOk) Icons.Filled.Check else Icons.Filled.PriorityHigh,
                polygon = if (s.listenerOk) MaterialShapes.Cookie9Sided else MaterialShapes.SoftBurst,
                container = if (s.listenerOk) scheme.primary else scheme.error,
                content = if (s.listenerOk) scheme.onPrimary else scheme.onError,
                size = 72.dp,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (s.listenerOk) {
                    Text(stringResource(R.string.home_status_ok), style = MaterialTheme.typography.headlineSmallEmphasized)
                } else {
                    val missing = HomeWarning.LISTENER_PERMISSION_MISSING in s.warnings
                    Text(
                        stringResource(if (missing) R.string.home_status_no_permission else R.string.home_status_disconnected),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    Text(
                        lastConnectedText(s.lastConnectedAt),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = {
                            startSafely(context, listenerIntent(context), appDetailsIntent(context), generalSettingsIntent())
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(stringResource(R.string.home_fix))
                    }
                }
            }
        }
    }
}

@Composable
private fun lastConnectedText(at: Long?): String =
    if (at == null) {
        stringResource(R.string.home_never_connected)
    } else {
        stringResource(
            R.string.home_last_connected,
            DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
        )
    }

@Composable
private fun WarningCard(w: HomeWarning, context: Context, modifier: Modifier = Modifier) {
    val (textRes, intents) = when (w) {
        HomeWarning.POST_PERMISSION_MISSING -> R.string.home_warning_post to
            arrayOf(appNotificationSettingsIntent(context), appDetailsIntent(context), generalSettingsIntent())
        else -> R.string.home_warning_dnd to
            arrayOf(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                appDetailsIntent(context),
                generalSettingsIntent(),
            )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            Modifier.padding(start = 20.dp, top = 12.dp, bottom = 12.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(textRes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = { startSafely(context, *intents) },
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
            ) {
                Text(stringResource(R.string.home_fix))
            }
        }
    }
}

@Composable
private fun StatTiles(today: Map<DecisionKind, Int>) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = MaterialTheme.shapes.extraLargeIncreased,
            color = scheme.tertiaryContainer,
            contentColor = scheme.onTertiaryContainer,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                Column {
                    AnimatedCount(
                        today[DecisionKind.PRIORITIZED] ?: 0,
                        MaterialTheme.typography.displayMediumEmphasized,
                    )
                    Text(
                        stringResource(R.string.home_tile_prioritized),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                    )
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallStatTile(
                icon = Icons.Filled.Block,
                label = R.string.home_tile_blocked,
                count = today[DecisionKind.BLOCKED] ?: 0,
                container = scheme.secondaryContainer,
                content = scheme.onSecondaryContainer,
            )
            SmallStatTile(
                icon = Icons.Filled.Layers,
                label = R.string.home_tile_stacked,
                count = today[DecisionKind.STACKED] ?: 0,
                container = segmentColor,
                content = scheme.onSurface,
            )
        }
    }
}

@Composable
private fun RecentRow(
    r: HistoryRecord,
    index: Int,
    count: Int,
    appInfo: AppInfoCache,
    levelColors: Map<Level, Int>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = modifier,
        colors = segmentColors(),
        leadingContent = { AppIcon(r.snapshot.packageName, appInfo, Modifier.size(40.dp)) },
        trailingContent = { DecisionBadge(r.decision, r.level?.let { levelColors[it] }) },
        supportingContent = {
            Column {
                if (r.snapshot.text.isNotBlank()) {
                    Text(r.snapshot.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    "${r.snapshot.appLabel} · ${relativeTime(r.snapshot.postedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(r.snapshot.title.ifBlank { r.snapshot.appLabel }, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SmallStatTile(icon: ImageVector, label: Int, count: Int, container: Color, content: Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = content,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                AnimatedCount(count, MaterialTheme.typography.headlineMediumEmphasized)
                Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
            }
            Icon(icon, contentDescription = null)
        }
    }
}

/** Rolls up when the count grows and down when it drops (a new day). */
@Composable
private fun AnimatedCount(count: Int, style: TextStyle) {
    val slide: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.defaultSpatialSpec()
    val fade: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultEffectsSpec()
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInVertically(slide) { direction * it / 2 } + fadeIn(fade)) togetherWith
                (slideOutVertically(slide) { -direction * it / 2 } + fadeOut(fade)) using
                SizeTransform(clip = false)
        },
        label = "count",
    ) { value -> Text(value.toString(), style = style, maxLines = 1) }
}
