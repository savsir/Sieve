@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.ui.components.AppIcon
import com.savsir.sieve.ui.components.EmptyState
import com.savsir.sieve.ui.components.SieveDetailBar
import com.savsir.sieve.ui.components.SieveSwitch
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColors

@Composable
fun UnmonitoredAppsScreen(viewModel: UnmonitoredAppsViewModel, onBack: () -> Unit) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            SieveDetailBar(title = stringResource(R.string.settings_unmonitored_title), onBack = onBack)
        },
        containerColor = pageColor,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            if (!ui.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    item(key = "search") {
                        OutlinedTextField(
                            value = ui.query,
                            onValueChange = viewModel::setQuery,
                            label = { Text(stringResource(R.string.settings_unmonitored_search)) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
                        )
                    }
                    if (ui.items.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(Icons.Filled.SearchOff, stringResource(R.string.settings_unmonitored_empty))
                        }
                    }
                    itemsIndexed(ui.items, key = { _, entry -> entry.pkg }) { i, entry ->
                        val unmonitored = entry.pkg in ui.unmonitored
                        SegmentedListItem(
                            checked = unmonitored,
                            onCheckedChange = { viewModel.setUnmonitored(entry.pkg, it) },
                            shapes = ListItemDefaults.segmentedShapes(i, ui.items.size),
                            modifier = Modifier.animateItem(),
                            colors = segmentColors(),
                            leadingContent = { AppIcon(entry.pkg, viewModel.appInfo, Modifier.size(40.dp)) },
                            trailingContent = { SieveSwitch(checked = unmonitored, onCheckedChange = null) },
                            supportingContent = { Text(entry.pkg, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        ) {
                            Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
