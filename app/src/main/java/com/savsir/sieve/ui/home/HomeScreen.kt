@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.home

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.data.history.HistoryRecord
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.history.AppIcon
import com.savsir.sieve.ui.history.DecisionBadge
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
            LargeTopAppBar(
                title = { Text(stringResource(R.string.nav_home)) },
                scrollBehavior = scrollBehavior,
            )
        },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "status") { StatusCard(s, context) }
            items(s.warnings.filter { it.isSecondary() }, key = { it.name }) { w ->
                WarningCard(w, context)
            }
            item(key = "tiles") { StatTiles(s.today) }
            item(key = "recent_header") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.home_recent_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.home_see_all)) }
                }
            }
            if (s.recent.isEmpty()) {
                item(key = "recent_empty") {
                    Text(
                        stringResource(R.string.home_recent_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(s.recent, key = { it.id }) { r ->
                    RecentRow(r, viewModel.appInfo, levelColors, onOpenHistory)
                }
            }
        }
    }
}

private fun HomeWarning.isSecondary(): Boolean =
    this == HomeWarning.POST_PERMISSION_MISSING || this == HomeWarning.DND_MISSING

@Composable
private fun StatusCard(s: HomeState, context: Context) {
    val dark = isSystemInDarkTheme()
    val okContainer = if (dark) Color(0xFF1B3D1F) else Color(0xFFC8E6C9)
    val okContent = if (dark) Color(0xFFB9F6CA) else Color(0xFF1B5E20)
    val container = if (s.listenerOk) okContainer else MaterialTheme.colorScheme.errorContainer
    val content = if (s.listenerOk) okContent else MaterialTheme.colorScheme.onErrorContainer

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (s.listenerOk) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (s.listenerOk) {
                    val n = s.today[DecisionKind.PRIORITIZED] ?: 0
                    Text(stringResource(R.string.home_status_ok), style = MaterialTheme.typography.titleLarge)
                    Text(
                        pluralStringResource(R.plurals.home_status_ok_detail, n, n),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    val missing = HomeWarning.LISTENER_PERMISSION_MISSING in s.warnings
                    Text(
                        stringResource(if (missing) R.string.home_status_no_permission else R.string.home_status_disconnected),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        lastConnectedText(s.lastConnectedAt),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = {
                        startSafely(context, listenerIntent(context), appDetailsIntent(context), generalSettingsIntent())
                    }) {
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
private fun WarningCard(w: HomeWarning, context: Context) {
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(textRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { startSafely(context, *intents) }) {
                Text(stringResource(R.string.home_fix))
            }
        }
    }
}

@Composable
private fun StatTiles(today: Map<DecisionKind, Int>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(R.string.home_tile_prioritized, today[DecisionKind.PRIORITIZED] ?: 0, Modifier.weight(1f))
        StatTile(R.string.home_tile_blocked, today[DecisionKind.BLOCKED] ?: 0, Modifier.weight(1f))
        StatTile(R.string.home_tile_stacked, today[DecisionKind.STACKED] ?: 0, Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(label: Int, count: Int, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun RecentRow(r: HistoryRecord, appInfo: AppInfoCache, levelColors: Map<Level, Int>, onClick: () -> Unit) {
    val levelColor = r.level?.let { levelColors[it] }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(r.snapshot.packageName, appInfo, Modifier.size(36.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    r.snapshot.title.ifBlank { r.snapshot.appLabel },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (r.snapshot.text.isNotBlank()) {
                    Text(
                        r.snapshot.text,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${r.snapshot.appLabel} · ${relativeTime(r.snapshot.postedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DecisionBadge(r.decision, levelColor)
        }
    }
}
