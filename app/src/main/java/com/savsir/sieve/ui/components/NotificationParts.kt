package com.savsir.sieve.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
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
    DecisionKind.PASSED -> R.string.decision_passed
    DecisionKind.PASSED_LOW_SCORE -> R.string.decision_passed_low_score
}

/** App launcher icon, converted to a bitmap off the main thread and cached per package. */
@Composable
internal fun AppIcon(pkg: String, appInfo: AppInfoCache, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, pkg) {
        value = withContext(Dispatchers.Default) {
            try {
                appInfo.icon(pkg)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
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

/** Decision label; a prioritized row takes its level's color so it stands out from the rest. */
@Composable
internal fun DecisionBadge(decision: DecisionKind, levelColor: Int?) {
    val container: Color
    val content: Color
    if (decision == DecisionKind.PRIORITIZED && levelColor != null) {
        container = Color(levelColor)
        content = contentColorOn(container)
    } else {
        container = MaterialTheme.colorScheme.secondaryContainer
        content = MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Text(
            stringResource(decisionLabel(decision)),
            style = MaterialTheme.typography.labelSmallEmphasized,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
