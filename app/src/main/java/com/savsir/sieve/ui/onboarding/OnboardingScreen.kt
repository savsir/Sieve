@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.savsir.sieve.ui.onboarding

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.savsir.sieve.R
import com.savsir.sieve.core.presets.displayName
import com.savsir.sieve.service.SieveListenerService
import com.savsir.sieve.ui.components.SieveTopBar
import com.savsir.sieve.ui.components.pageColor
import com.savsir.sieve.ui.components.segmentColor

private enum class StepStatus { DONE, PENDING, SKIPPED }

@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SieveTopBar(title = stringResource(R.string.onboarding_title), scrollBehavior = scrollBehavior)
        },
        containerColor = pageColor,
    ) { padding ->
        val permissions = state.permissions
        if (permissions == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LoadingIndicator()
            }
            return@Scaffold
        }
        val steps = applicableSteps(permissions)
        val handled = steps.count { isDone(it, permissions, state.presetsInstalled) || it in state.skipped }
        val progress by animateFloatAsState(
            targetValue = if (steps.isEmpty()) 1f else handled.toFloat() / steps.size,
            animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
            label = "progress",
        )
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
            item {
                Text(
                    stringResource(R.string.onboarding_intro),
                    style = MaterialTheme.typography.bodyLarge,
                )
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                )
            }
            itemsIndexed(steps, key = { _, step -> step.name }) { i, step ->
                val done = isDone(step, permissions, state.presetsInstalled)
                val status = when {
                    done -> StepStatus.DONE
                    step in state.skipped -> StepStatus.SKIPPED
                    else -> StepStatus.PENDING
                }
                StepCard(
                    number = i + 1,
                    modifier = Modifier.animateItem(),
                    title = stringResource(stepTitle(step)),
                    status = status,
                    skippable = step != OnboardingStep.LISTENER_ACCESS && !done,
                    onSkip = { viewModel.skip(step) },
                ) {
                    StepBody(step, state, viewModel)
                }
            }
            item {
                val listenerOk = permissions.listenerGranted
                Button(
                    onClick = { viewModel.finish(onFinished) },
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                    enabled = listenerOk,
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                    modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
                ) {
                    Text(
                        stringResource(R.string.onboarding_finish),
                        style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                    )
                }
                if (!listenerOk) {
                    Text(
                        stringResource(R.string.onboarding_finish_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@StringRes
private fun stepTitle(step: OnboardingStep): Int = when (step) {
    OnboardingStep.RESTRICTED_SETTINGS -> R.string.onboarding_step_restricted_title
    OnboardingStep.LISTENER_ACCESS -> R.string.onboarding_step_listener_title
    OnboardingStep.POST_NOTIFICATIONS -> R.string.onboarding_step_post_title
    OnboardingStep.DND_ACCESS -> R.string.onboarding_step_dnd_title
    OnboardingStep.BATTERY -> R.string.onboarding_step_battery_title
    OnboardingStep.PRESETS -> R.string.onboarding_step_presets_title
}

/** A step that still needs the user stays open and prominent; a handled one folds down to its header. */
@Composable
private fun StepCard(
    number: Int,
    title: String,
    status: StepStatus,
    skippable: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pending = status == StepStatus.PENDING
    var expanded by rememberSaveable(status) { mutableStateOf(pending) }
    val toggleLabel = stringResource(
        if (expanded) R.string.onboarding_hide_details else R.string.onboarding_show_details,
    )
    val container by animateColorAsState(
        targetValue = if (pending) segmentColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "step",
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = if (pending) MaterialTheme.shapes.extraLargeIncreased else MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (pending) Modifier else Modifier.clickable(onClickLabel = toggleLabel) { expanded = !expanded })
                    .padding(horizontal = 20.dp, vertical = if (pending) 20.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepNumber(number, status)
                Text(
                    title,
                    style = if (pending) {
                        MaterialTheme.typography.titleLargeEmphasized
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    modifier = Modifier.weight(1f),
                )
                StatusBadge(status)
                if (!pending) {
                    Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    content()
                    if (skippable && status != StepStatus.SKIPPED) {
                        TextButton(onClick = onSkip, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.onboarding_skip))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: StepStatus) {
    val (label, container, onContainer) = when (status) {
        StepStatus.DONE -> Triple(
            R.string.onboarding_status_done,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        StepStatus.PENDING -> Triple(
            R.string.onboarding_status_pending,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StepStatus.SKIPPED -> Triple(
            R.string.onboarding_status_skipped,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    Surface(color = container, contentColor = onContainer, shape = CircleShape) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun StepBody(step: OnboardingStep, state: OnboardingUiState, vm: OnboardingViewModel) {
    val context = LocalContext.current
    when (step) {
        OnboardingStep.RESTRICTED_SETTINGS -> {
            Text(stringResource(R.string.onboarding_step_restricted_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { startSafely(context, appDetailsIntent(context), generalSettingsIntent()) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.onboarding_open_settings))
            }
        }
        OnboardingStep.LISTENER_ACCESS -> {
            Text(stringResource(R.string.onboarding_step_listener_body), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.onboarding_required),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Button(onClick = { startSafely(context, listenerIntent(context), appDetailsIntent(context), generalSettingsIntent()) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.onboarding_open_settings))
            }
        }
        OnboardingStep.POST_NOTIFICATIONS -> {
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                vm.refresh()
                if (!granted) startSafely(context, appNotificationSettingsIntent(context), appDetailsIntent(context), generalSettingsIntent())
            }
            Text(stringResource(R.string.onboarding_step_post_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.onboarding_grant))
            }
        }
        OnboardingStep.DND_ACCESS -> {
            Text(stringResource(R.string.onboarding_step_dnd_body), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = {
                    startSafely(
                        context,
                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                        appDetailsIntent(context),
                        generalSettingsIntent(),
                    )
                },
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(R.string.onboarding_open_settings)) }
        }
        OnboardingStep.BATTERY -> {
            var hintsOpen by rememberSaveable { mutableStateOf(false) }
            Text(stringResource(R.string.onboarding_step_battery_body), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        startSafely(
                            context,
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                            appDetailsIntent(context),
                            generalSettingsIntent(),
                        )
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.onboarding_grant)) }
                FilledTonalButton(onClick = { hintsOpen = !hintsOpen }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.onboarding_battery_oem_toggle))
                }
            }
            AnimatedVisibility(visible = hintsOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        R.string.onboarding_oem_honor,
                        R.string.onboarding_oem_xiaomi,
                        R.string.onboarding_oem_huawei,
                        R.string.onboarding_oem_oppo,
                        R.string.onboarding_oem_samsung,
                        R.string.onboarding_oem_vivo,
                    ).forEach { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        OnboardingStep.PRESETS -> PresetsBody(state, vm)
    }
}

@Composable
private fun PresetsBody(state: OnboardingUiState, vm: OnboardingViewModel) {
    Text(stringResource(R.string.onboarding_step_presets_body), style = MaterialTheme.typography.bodyMedium)
    if (state.presetsLoading) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { LoadingIndicator() }
        return
    }
    if (state.presets.isEmpty()) {
        Text(stringResource(R.string.onboarding_presets_empty), style = MaterialTheme.typography.bodyMedium)
        return
    }
    val finance = state.presets.filter { it.isFinance }
    val noise = state.presets.filterNot { it.isFinance }
    PresetSection(R.string.onboarding_presets_finance, finance, state, vm)
    PresetSection(R.string.onboarding_presets_noise, noise, state, vm)
    if (state.presetsError) {
        Text(
            stringResource(R.string.onboarding_presets_error),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Button(
        onClick = { vm.installPresets() },
        shapes = ButtonDefaults.shapes(),
        enabled = !state.presetsInstalled && state.selected.isNotEmpty(),
    ) {
        Text(stringResource(if (state.presetsInstalled) R.string.onboarding_presets_installed else R.string.onboarding_presets_install))
    }
}

@Composable
private fun PresetSection(@StringRes title: Int, items: List<PresetItem>, state: OnboardingUiState, vm: OnboardingViewModel) {
    if (items.isEmpty()) return
    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    items.forEach { item ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .toggleable(
                    value = item.key in state.selected,
                    enabled = !state.presetsInstalled,
                    role = Role.Checkbox,
                    onValueChange = { vm.togglePreset(item.key) },
                )
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.key in state.selected,
                onCheckedChange = null,
                enabled = !state.presetsInstalled,
            )
            Text(item.rule.displayName(LocalContext.current.resources), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

internal fun appDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

internal fun appNotificationSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

internal fun generalSettingsIntent(): Intent = Intent(Settings.ACTION_SETTINGS)

internal fun listenerIntent(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= 30) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(context, SieveListenerService::class.java).flattenToString(),
        )
    } else {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

/** Starts the first intent that resolves; later ones are fallbacks. */
internal fun startSafely(context: Context, vararg intents: Intent) {
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: ActivityNotFoundException) {
            // try the next fallback
        }
    }
}

/** Step number, replaced by a check mark once done. */
@Composable
private fun StepNumber(number: Int, status: StepStatus) {
    val scheme = MaterialTheme.colorScheme
    val pending = status == StepStatus.PENDING
    Surface(
        modifier = Modifier.size(if (pending) 48.dp else 36.dp),
        shape = if (status == StepStatus.DONE) MaterialShapes.Cookie9Sided.toShape() else MaterialShapes.Cookie4Sided.toShape(),
        color = if (status == StepStatus.SKIPPED) scheme.secondaryContainer else scheme.primary,
        contentColor = if (status == StepStatus.SKIPPED) scheme.onSecondaryContainer else scheme.onPrimary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (status == StepStatus.DONE) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
            } else {
                Text(number.toString(), style = MaterialTheme.typography.titleMediumEmphasized)
            }
        }
    }
}
