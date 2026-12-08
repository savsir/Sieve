@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.savsir.sieve.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.notify.ChannelSpecs
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.SegmentCard
import com.savsir.sieve.ui.components.ShapedIcon
import com.savsir.sieve.ui.components.formatMinute
import com.savsir.sieve.ui.components.segmentColors
import com.savsir.sieve.ui.onboarding.appNotificationSettingsIntent
import com.savsir.sieve.ui.onboarding.startSafely

private sealed interface DigestTimeDialogMode {
    data object Add : DigestTimeDialogMode

    data class Edit(val index: Int, val minute: Int) : DigestTimeDialogMode
}

/** Scheduled digest delivery times, pending queue actions, and channel settings. */
@Composable
fun DigestSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val pendingCount by viewModel.pendingDigestCount.collectAsStateWithLifecycle()
    var dialogMode by remember { mutableStateOf<DigestTimeDialogMode?>(null) }

    SettingsPage(stringResource(R.string.settings_digest_title), viewModel, onBack) { settings ->
        val times = settings.digestTimesMinutes

        dialogMode?.let { mode ->
            val initialMinute = when (mode) {
                DigestTimeDialogMode.Add -> if (DEFAULT_ADD_MINUTE !in times) DEFAULT_ADD_MINUTE else FALLBACK_ADD_MINUTE
                is DigestTimeDialogMode.Edit -> mode.minute
            }
            DigestTimePickerDialog(
                initialMinute = initialMinute,
                onConfirm = { pickedMinute ->
                    val updated = when (mode) {
                        DigestTimeDialogMode.Add -> times + pickedMinute
                        is DigestTimeDialogMode.Edit -> times.mapIndexed { i, v ->
                            if (i == mode.index) pickedMinute else v
                        }
                    }
                    viewModel.setDigestTimes(updated)
                    dialogMode = null
                },
                onDismiss = { dialogMode = null },
            )
        }

        SectionHeader(stringResource(R.string.settings_digest_times_title))
        SectionBody(R.string.settings_digest_times_body)
        times.forEachIndexed { index, minute ->
            SegmentedListItem(
                onClick = { dialogMode = DigestTimeDialogMode.Edit(index, minute) },
                shapes = ListItemDefaults.segmentedShapes(index, times.size),
                colors = segmentColors(),
                leadingContent = { ShapedIcon(Icons.Filled.Schedule) },
                trailingContent = if (times.size > 1) {
                    {
                        IconButton(
                            onClick = {
                                viewModel.setDigestTimes(times.filterIndexed { i, _ -> i != index })
                            },
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.settings_digest_remove_time),
                            )
                        }
                    }
                } else {
                    null
                },
            ) {
                Text(formatMinute(minute))
            }
        }
        if (times.size < MAX_DIGEST_TIMES) {
            FilledTonalButton(
                onClick = { dialogMode = DigestTimeDialogMode.Add },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Text(stringResource(R.string.settings_digest_add_time))
            }
        }

        SectionHeader(stringResource(R.string.settings_digest_pending_title))
        SegmentCard {
            Text(
                pluralStringResource(R.plurals.settings_digest_pending_count, pendingCount, pendingCount),
                style = MaterialTheme.typography.bodyLarge,
            )
            FilledTonalButton(
                onClick = viewModel::deliverDigestNow,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_digest_deliver_now))
            }
        }
        LinkItem(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            title = stringResource(R.string.settings_digest_channel),
            index = 0,
            count = 1,
            onClick = {
                startSafely(
                    context,
                    channelSettingsIntent(context, ChannelSpecs.DIGEST_ID),
                    appNotificationSettingsIntent(context),
                )
            },
        )
    }
}

@Composable
private fun DigestTimePickerDialog(
    initialMinute: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = initialMinute / 60,
        initialMinute = initialMinute % 60,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.settings_digest_pick_time),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(bottom = 20.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text(stringResource(R.string.rule_time_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.rule_time_cancel))
            }
        },
    ) {
        TimePicker(state = state)
    }
}

private const val MAX_DIGEST_TIMES = 4
private const val DEFAULT_ADD_MINUTE = 12 * 60
private const val FALLBACK_ADD_MINUTE = 8 * 60
