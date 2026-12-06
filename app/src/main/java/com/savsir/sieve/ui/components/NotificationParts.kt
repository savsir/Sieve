package com.savsir.sieve.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.savsir.sieve.R
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.service.AppInfoCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@StringRes
internal fun decisionLabel(kind: DecisionKind): Int = when (kind) {
    DecisionKind.PRIORITIZED -> R.string.decision_prioritized
    DecisionKind.BLOCKED -> R.string.decision_blocked
    DecisionKind.STACKED -> R.string.decision_stacked
    DecisionKind.THROTTLED -> R.string.decision_throttled
    DecisionKind.DIGESTED -> R.string.decision_digested
    DecisionKind.PASSED -> R.string.decision_passed
}

/** App launcher icon, converted to a bitmap off the main thread and cached per package. */
@Composable
internal fun AppIcon(pkg: String, appInfo: AppInfoCache, modifier: Modifier = Modifier) {
    val cached = remember(pkg) { appInfo.cachedBitmap(pkg)?.asImageBitmap() }
    if (cached != null) {
        Image(bitmap = cached, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
        return
    }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, pkg) {
        value = withContext(Dispatchers.Default) {
            appInfo.bitmap(pkg, ICON_PX)?.asImageBitmap()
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

/**
 * Container and content color of a decision badge. Fixed hues rather than theme roles, since a dynamic
 * scheme can make the roles look alike; soft tones keep them apart from the saturated level colors.
 */
@Composable
private fun decisionColors(decision: DecisionKind, levelColor: Int?): Pair<Color, Color> {
    val dark = isSystemInDarkTheme()
    return when (decision) {
        DecisionKind.PRIORITIZED ->
            if (levelColor != null) {
                val container = Color(levelColor)
                container to contentColorOn(container)
            } else {
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
            }
        // Gray, not red: red is the default color of the critical level, which means the opposite.
        DecisionKind.BLOCKED ->
            if (dark) Color(0xFF5A5A5A) to Color(0xFFEEEEEE) else Color(0xFFE0E0E0) to Color(0xFF424242)
        // Purple
        DecisionKind.STACKED ->
            if (dark) Color(0xFF51378A) to Color(0xFFEADDFF) else Color(0xFFEADDFF) to Color(0xFF51378A)
        // Amber
        DecisionKind.THROTTLED ->
            if (dark) Color(0xFF5C4300) to Color(0xFFFFDF9E) else Color(0xFFFFDF9E) to Color(0xFF5C4300)
        // Soft indigo/teal-blue
        DecisionKind.DIGESTED ->
            if (dark) Color(0xFF28436E) to Color(0xFFD6E3FF) else Color(0xFFD6E3FF) to Color(0xFF1A345B)
        // Green
        DecisionKind.PASSED ->
            if (dark) Color(0xFF1B5127) to Color(0xFFC4EFC6) else Color(0xFFC4EFC6) to Color(0xFF1B5127)
    }
}

/** Decision label in the decision's own color; a prioritized row takes its level's color. */
@Composable
internal fun DecisionBadge(decision: DecisionKind, levelColor: Int?) {
    val (container, content) = decisionColors(decision, levelColor)
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Text(
            stringResource(decisionLabel(decision)),
            style = MaterialTheme.typography.labelSmallEmphasized,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
