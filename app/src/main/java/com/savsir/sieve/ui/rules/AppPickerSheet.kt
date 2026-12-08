@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savsir.sieve.R
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.components.AppIcon
import com.savsir.sieve.ui.components.segmentColors

@Composable
internal fun AppAvatar(pkg: String, appInfo: AppInfoCache, modifier: Modifier = Modifier) {
    if (pkg == SMS_PACKAGE_TOKEN) {
        Icon(Icons.Filled.Sms, contentDescription = null, modifier = modifier)
    } else {
        AppIcon(pkg, appInfo, modifier)
    }
}

@Composable
internal fun AppPickerSheet(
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
