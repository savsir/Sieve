@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlaylistRemove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.savsir.sieve.R
import com.savsir.sieve.ui.components.AppIcon
import com.savsir.sieve.ui.components.EmptyState
import com.savsir.sieve.ui.components.SegmentCard
import com.savsir.sieve.ui.components.segmentShape
import com.savsir.sieve.ui.rules.AppEntry

/** Apps the user took off the noisiest apps on the home screen, to bring them back. */
@Composable
fun IgnoredAppsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.settings_ignored_title), viewModel, onBack) { settings ->
        val apps = remember(settings.ignoredNoisyPackages) {
            settings.ignoredNoisyPackages
                .map { AppEntry(it, viewModel.appInfo.label(it)) }
                .sortedBy { it.label.lowercase() }
        }
        if (apps.isEmpty()) {
            EmptyState(Icons.Filled.PlaylistRemove, stringResource(R.string.settings_ignored_empty))
        } else {
            SectionBody(R.string.settings_ignored_hint)
        }
        apps.forEachIndexed { i, app ->
            key(app.pkg) {
                SegmentCard(shape = segmentShape(i, apps.size)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(app.pkg, viewModel.appInfo, Modifier.size(40.dp))
                        Text(
                            app.label,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        val description = stringResource(R.string.settings_ignored_restore_desc, app.label)
                        FilledTonalButton(
                            onClick = { viewModel.restoreIgnoredApp(app.pkg) },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(
                                stringResource(R.string.settings_ignored_restore),
                                modifier = Modifier.semantics { contentDescription = description },
                            )
                        }
                    }
                }
            }
        }
    }
}
