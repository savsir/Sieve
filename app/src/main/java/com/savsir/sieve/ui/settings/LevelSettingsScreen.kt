@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.savsir.sieve.R
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.ui.components.SectionHeader
import com.savsir.sieve.ui.components.contentColorOn
import com.savsir.sieve.ui.components.segmentColor
import com.savsir.sieve.ui.components.segmentShape
import com.savsir.sieve.ui.onboarding.appNotificationSettingsIntent
import com.savsir.sieve.ui.onboarding.startSafely
import com.savsir.sieve.ui.rules.levelLabel

/** Color, sound and vibration of each level. */
@Composable
fun LevelSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsPage(stringResource(R.string.settings_levels_title), viewModel, onBack) { settings ->
        SectionHeader(stringResource(R.string.settings_colors_title))
        val levels = Level.entries.reversed()
        levels.forEachIndexed { i, level ->
            LevelColorCard(
                level = level,
                selected = settings.levelColors[level] ?: LevelColors.DEFAULT.getValue(level),
                shape = segmentShape(i, levels.size),
                onSelect = { color -> viewModel.setLevelColor(level, color) },
            )
        }
        TextButton(onClick = viewModel::resetColors, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.settings_colors_reset))
        }

        SectionHeader(stringResource(R.string.settings_channels_title))
        SectionBody(R.string.settings_channels_body)
        levels.forEachIndexed { i, level ->
            LinkItem(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = stringResource(R.string.settings_channel_open, stringResource(levelLabel(level))),
                index = i,
                count = levels.size,
                onClick = {
                    viewModel.resolveChannelId(level) { id ->
                        startSafely(
                            context,
                            channelSettingsIntent(context, id),
                            appNotificationSettingsIntent(context),
                        )
                    }
                },
            )
        }
    }
}

@StringRes
private fun colorName(color: Int): Int = when (LEVEL_COLOR_PALETTE.indexOf(color)) {
    0 -> R.string.color_red
    1 -> R.string.color_orange
    2 -> R.string.color_amber
    3 -> R.string.color_green
    4 -> R.string.color_teal
    5 -> R.string.color_blue
    6 -> R.string.color_purple
    else -> R.string.color_brown
}

private fun channelSettingsIntent(context: Context, channelId: String): Intent =
    Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(AndroidSettings.EXTRA_CHANNEL_ID, channelId)

@Composable
private fun LevelColorCard(level: Level, selected: Int, shape: Shape, onSelect: (Int) -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = shape, color = segmentColor) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(levelLabel(level)),
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.weight(1f),
            )
            FlowRow(modifier = Modifier.selectableGroup(), maxItemsInEachRow = SWATCHES_PER_ROW) {
                LEVEL_COLOR_PALETTE.forEach { color ->
                    Swatch(
                        color = color,
                        name = stringResource(colorName(color)),
                        selected = color == selected,
                        onClick = { onSelect(color) },
                    )
                }
            }
        }
    }
}

/** 48 dp touch target around a color dot that grows into a cookie shape when selected. */
@Composable
private fun Swatch(color: Int, name: String, selected: Boolean, onClick: () -> Unit) {
    val dotSize by animateDpAsState(
        targetValue = if (selected) 42.dp else 32.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "swatch",
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .background(Color(color), if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = contentColorOn(Color(color)),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private const val SWATCHES_PER_ROW = 4
