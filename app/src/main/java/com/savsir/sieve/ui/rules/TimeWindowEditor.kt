@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.rules

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.savsir.sieve.R
import java.time.DayOfWeek
import java.time.format.TextStyle

private fun formatMinute(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

@Composable
internal fun TimeWindowEditor(
    startMinute: Int,
    endMinute: Int,
    days: Set<DayOfWeek>,
    onStart: (Int) -> Unit,
    onEnd: (Int) -> Unit,
    onToggleDay: (DayOfWeek) -> Unit,
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeTile(R.string.rule_time_from, startMinute, Modifier.weight(1f)) { pickStart = true }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TimeTile(R.string.rule_time_to, endMinute, Modifier.weight(1f)) { pickEnd = true }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DayOfWeek.values().forEach { d ->
                ToggleButton(
                    checked = d in days,
                    onCheckedChange = { onToggleDay(d) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) { Text(d.getDisplayName(TextStyle.SHORT, LocalLocale.current.platformLocale)) }
            }
        }
        Text(
            stringResource(R.string.rule_days_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (pickStart) {
        RuleTimePickerDialog(R.string.rule_time_from, startMinute, onConfirm = { onStart(it); pickStart = false }, onDismiss = { pickStart = false })
    }
    if (pickEnd) {
        RuleTimePickerDialog(R.string.rule_time_to, endMinute, onConfirm = { onEnd(it); pickEnd = false }, onDismiss = { pickEnd = false })
    }
}

@Composable
private fun TimeTile(@StringRes label: Int, minute: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
            Text(formatMinute(minute), style = MaterialTheme.typography.headlineMediumEmphasized)
        }
    }
}

@Composable
private fun RuleTimePickerDialog(
    @StringRes title: Int,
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
                stringResource(title),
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
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.rule_time_cancel)) }
        },
    ) { TimePicker(state = state) }
}
