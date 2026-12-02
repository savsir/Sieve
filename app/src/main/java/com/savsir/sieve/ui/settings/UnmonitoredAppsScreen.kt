@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.ui.history.AppIcon

@Composable
fun UnmonitoredAppsScreen(viewModel: UnmonitoredAppsViewModel, onBack: () -> Unit) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_unmonitored_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.rule_back))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (!ui.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    item(key = "search") {
                        OutlinedTextField(
                            value = ui.query,
                            onValueChange = viewModel::setQuery,
                            label = { Text(stringResource(R.string.settings_unmonitored_search)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                        )
                    }
                    if (ui.items.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(R.string.settings_unmonitored_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                            )
                        }
                    }
                    items(ui.items, key = { it.pkg }) { entry ->
                        ListItem(
                            leadingContent = {
                                AppIcon(entry.pkg, viewModel.appInfo, Modifier.size(40.dp))
                            },
                            headlineContent = { Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(entry.pkg, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                Switch(
                                    checked = entry.pkg in ui.unmonitored,
                                    onCheckedChange = { viewModel.setUnmonitored(entry.pkg, it) },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
