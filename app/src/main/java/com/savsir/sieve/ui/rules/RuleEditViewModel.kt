package com.savsir.sieve.ui.rules

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.R
import com.savsir.sieve.core.engine.ConditionMatcher
import com.savsir.sieve.core.engine.RuleEngine
import com.savsir.sieve.core.engine.ThrottleTracker
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.LevelColors
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TextField
import com.savsir.sieve.core.model.TimeWindow
import com.savsir.sieve.core.presets.displayName
import com.savsir.sieve.core.presets.withSingleFieldAsSearch
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.data.history.HistoryRecord
import com.savsir.sieve.service.AppInfoCache
import com.savsir.sieve.ui.launchLogged
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

sealed interface RuleFormError {
    data object NameEmpty : RuleFormError
    data object LevelRequired : RuleFormError
    data object ThrottleWindowRequired : RuleFormError
    data object NoCondition : RuleFormError
    data object AllowlistAppsRequired : RuleFormError

    /** The pattern in [slot] is in regex mode and does not compile. */
    data class InvalidRegex(val slot: ConditionSlot) : RuleFormError
}

/** One text condition of a [Rule], with how to read it from and write it into the rule. */
enum class ConditionSlot(
    internal val read: (Rule) -> TextCondition?,
    internal val write: (Rule, TextCondition?) -> Rule,
    /** False for a slot that only narrows a match, so it does not make a rule on its own. */
    val standsAlone: Boolean = true,
) {
    ANY_TEXT({ it.anyText }, { r, c -> r.copy(anyText = c) }),
    TITLE({ it.title }, { r, c -> r.copy(title = c) }),
    TEXT({ it.text }, { r, c -> r.copy(text = c) }),
    SENDER({ it.sender }, { r, c -> r.copy(sender = c) }),
    EXCLUDE({ it.exclude }, { r, c -> r.copy(exclude = c) }, standsAlone = false),
}

/** Editable mirror of a [TextCondition]; a blank pattern means no condition. */
data class ConditionInput(
    val mode: MatchMode = MatchMode.CONTAINS,
    val pattern: String = "",
) {
    val regex: Boolean get() = mode == MatchMode.REGEX

    fun hasRegexError(matcher: ConditionMatcher): Boolean =
        regex && pattern.isNotBlank() && matcher.regexError(pattern) != null

    fun toCondition(): TextCondition? = if (pattern.isBlank()) null else TextCondition(mode, pattern)

    companion object {
        fun from(condition: TextCondition?) =
            ConditionInput(condition?.mode ?: MatchMode.CONTAINS, condition?.pattern.orEmpty())
    }
}

/** Editable mirror of [Rule]: strings and booleans only. */
data class RuleForm(
    val id: Long = 0,
    val name: String = "",
    val enabled: Boolean = true,
    val packages: Set<String> = emptySet(),
    /** Text conditions by slot; a missing slot reads as an empty [ConditionInput]. */
    val conditions: Map<ConditionSlot, ConditionInput> = emptyMap(),
    /** Where the [ConditionSlot.ANY_TEXT] pattern is searched; never empty. */
    val anyTextFields: Set<TextField> = TextCondition.DEFAULT_FIELDS,
    /**
     * Shows the separate title, text and sender fields and a regex switch per field. Set on load for a
     * rule the single search box cannot show (one using those fields, or mixing regex and plain text),
     * and by the user through [RuleEditViewModel.setAdvanced].
     */
    val advanced: Boolean = false,
    val requiresAmount: Boolean = false,
    /** Minimum amount in whole units, as typed; blank or zero means any amount. */
    val minAmount: String = "",
    val requiresRedacted: Boolean = false,
    val timeEnabled: Boolean = false,
    val startMinute: Int = DEFAULT_START,
    val endMinute: Int = DEFAULT_END,
    val days: Set<DayOfWeek> = emptySet(),
    val action: RuleAction = RuleAction.PRIORITIZE,
    val level: Level? = Level.HIGH,
    /** Throttle window in minutes, as typed. */
    val throttleMinutes: String = "",
    val throttlePerApp: Boolean = false,
    val source: RuleSource = RuleSource.USER,
    val presetId: String? = null,
    val hitCount: Long = 0,
    val lastHitAt: Long? = null,
) {
    operator fun get(slot: ConditionSlot): ConditionInput = conditions[slot] ?: ConditionInput()

    /** This form with the condition in [slot] replaced by [transform] of it. */
    fun withCondition(slot: ConditionSlot, transform: (ConditionInput) -> ConditionInput): RuleForm =
        copy(conditions = conditions + (slot to transform(this[slot])))

    fun validate(matcher: ConditionMatcher): List<RuleFormError> {
        val errors = mutableListOf<RuleFormError>()
        if (name.isBlank()) errors += RuleFormError.NameEmpty
        if (action == RuleAction.PRIORITIZE && level == null) errors += RuleFormError.LevelRequired
        if (action == RuleAction.ALLOWLIST && packages.isEmpty()) errors += RuleFormError.AllowlistAppsRequired
        if (action == RuleAction.THROTTLE) {
            val m = throttleMinutes.trim().toLongOrNull()
            if (m == null || m !in 1..MAX_THROTTLE_MINUTES) errors += RuleFormError.ThrottleWindowRequired
        }
        ConditionSlot.entries.filter { this[it].hasRegexError(matcher) }
            .mapTo(errors) { RuleFormError.InvalidRegex(it) }
        val hasText = ConditionSlot.entries.any { it.standsAlone && this[it].pattern.isNotBlank() }
        if (packages.isEmpty() && !hasText && !requiresAmount && !requiresRedacted && !timeEnabled) {
            errors += RuleFormError.NoCondition
        }
        return errors
    }

    /** Regex mode of the single search box and its exclusion, in the simple layout. */
    val regex: Boolean get() = this[ConditionSlot.ANY_TEXT].regex

    /** Sets the mode of the search box and its exclusion together, as the simple layout's switch does. */
    fun withSharedMode(mode: MatchMode): RuleForm =
        withCondition(ConditionSlot.ANY_TEXT) { it.copy(mode = mode) }.withCondition(ConditionSlot.EXCLUDE) { it.copy(mode = mode) }

    fun toRule(): Rule {
        val fields = anyTextFields.takeIf { it.isNotEmpty() && it != TextCondition.DEFAULT_FIELDS }
        val prioritize = action == RuleAction.PRIORITIZE
        val base = Rule(
            id = id,
            name = name.trim(),
            enabled = enabled,
            packages = packages,
            requiresAmount = requiresAmount,
            minAmount = if (requiresAmount) minAmount.trim().toLongOrNull()?.takeIf { it > 0 } else null,
            requiresRedacted = requiresRedacted,
            timeWindow = if (timeEnabled) TimeWindow(startMinute, endMinute, days) else null,
            action = action,
            level = if (prioritize) level else null,
            throttleWindowMs = if (action == RuleAction.THROTTLE) {
                throttleMinutes.trim().toLongOrNull()?.times(60_000L)
            } else {
                null
            },
            throttlePerApp = action == RuleAction.THROTTLE && throttlePerApp,
            source = source,
            presetId = presetId,
            hitCount = hitCount,
            lastHitAt = lastHitAt,
        )
        val withConditions = ConditionSlot.entries.fold(base) { rule, slot -> slot.write(rule, this[slot].toCondition()) }
        return withConditions.copy(anyText = withConditions.anyText?.copy(fields = fields))
    }

    companion object {
        const val DEFAULT_START = 9 * 60
        const val DEFAULT_END = 17 * 60
        const val MAX_THROTTLE_MINUTES = 525_600L
    }
}

/** Whether [rule] needs [RuleForm.advanced]: the single search box cannot show it. */
internal fun needsAdvanced(original: Rule): Boolean {
    val rule = original.withSingleFieldAsSearch()
    fun used(c: TextCondition?) = c != null && c.pattern.isNotBlank()
    if (used(rule.title) || used(rule.text) || used(rule.sender)) return true
    val any = rule.anyText
    val exclude = rule.exclude
    return used(any) && used(exclude) && any!!.mode != exclude!!.mode
}

/** A rule using one of title, text or sender alone is shown as a search in that field. */
fun RuleForm.Companion.from(original: Rule): RuleForm = original.withSingleFieldAsSearch().let { rule -> RuleForm(
    id = rule.id,
    name = rule.name,
    enabled = rule.enabled,
    packages = rule.packages,
    conditions = ConditionSlot.entries.associateWith { ConditionInput.from(it.read(rule)) }
        .let { c ->
            // In the simple layout one regex switch covers both boxes, so either one alone sets it.
            val any = rule.anyText?.takeIf { it.pattern.isNotBlank() }
            val exclude = rule.exclude?.takeIf { it.pattern.isNotBlank() }
            c + mapOf(
                ConditionSlot.ANY_TEXT to c.getValue(ConditionSlot.ANY_TEXT)
                    .copy(mode = (any ?: exclude)?.mode ?: MatchMode.CONTAINS),
                ConditionSlot.EXCLUDE to c.getValue(ConditionSlot.EXCLUDE)
                    .copy(mode = (exclude ?: any)?.mode ?: MatchMode.CONTAINS),
            )
        },
    anyTextFields = rule.anyText?.fields?.takeIf { it.isNotEmpty() } ?: TextCondition.DEFAULT_FIELDS,
    advanced = needsAdvanced(rule),
    requiresAmount = rule.requiresAmount,
    minAmount = rule.minAmount?.toString().orEmpty(),
    requiresRedacted = rule.requiresRedacted,
    timeEnabled = rule.timeWindow != null,
    startMinute = rule.timeWindow?.startMinute ?: RuleForm.DEFAULT_START,
    endMinute = rule.timeWindow?.endMinute ?: RuleForm.DEFAULT_END,
    days = rule.timeWindow?.days ?: emptySet(),
    action = rule.action,
    level = rule.level,
    throttleMinutes = rule.throttleWindowMs?.let { (it / 60_000L).toString() }.orEmpty(),
    throttlePerApp = rule.throttlePerApp,
    source = rule.source,
    presetId = rule.presetId,
    hitCount = rule.hitCount,
    lastHitAt = rule.lastHitAt,
) }

data class DryRunItem(
    val record: HistoryRecord,
    val oldDecision: DecisionKind,
    val newDecision: DecisionKind,
    val changed: Boolean,
)

data class DryRunResult(
    val totalChecked: Int,
    val matchedCount: Int,
    val changedCount: Int,
    val items: List<DryRunItem>,
)

/** Values a new rule starts with, e.g. when created from a notification or a quieted app. */
@Serializable
data class RulePrefill(
    val packageName: String? = null,
    val title: String? = null,
    val sender: String? = null,
    val name: String? = null,
    /** Starts the rule as "stack" instead of the default "prioritize". */
    val stack: Boolean = false,
)

/** Everything on the rule editor besides the form itself. */
data class RuleEditStatus(
    /** The rule to edit or duplicate is gone, or could not be read. */
    val notFound: Boolean = false,
    /** A save or delete is running. */
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val deleteFailed: Boolean = false,
    /** Installed apps for the picker; null while loading. */
    val apps: List<AppEntry>? = null,
    val dryRunning: Boolean = false,
    /** The last dry run's result while its sheet is open. */
    val dryRun: DryRunResult? = null,
)

@OptIn(FlowPreview::class)
class RuleEditViewModel(
    private val container: AppContainer,
    private val app: Application,
    private val ruleId: Long,
    prefill: RulePrefill? = null,
    duplicateFromId: Long = 0L,
) : ViewModel() {
    val appInfo = AppInfoCache(app.packageManager)

    /** Null while an existing rule is loading. */
    private val _form = MutableStateFlow<RuleForm?>(null)
    val form: StateFlow<RuleForm?> = _form

    /** Stored name of the loaded rule; the form shows a preset's localized name instead. */
    private var storedName: String? = null

    /** The form as loaded (or prefilled), to detect unsaved changes. */
    private val _initialForm = MutableStateFlow<RuleForm?>(null)

    /** True when the form differs from what was loaded, ignoring edits that do not change the saved rule. */
    val hasUnsavedChanges: StateFlow<Boolean> = combine(_form, _initialForm) { current, initial ->
        current != null && initial != null && current.toRule() != initial.toRule()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _status = MutableStateFlow(RuleEditStatus())
    val status: StateFlow<RuleEditStatus> = _status.asStateFlow()

    private val _errors = MutableStateFlow<Set<RuleFormError>>(emptySet())
    private val showAllErrors = MutableStateFlow(false)

    /** Regex errors are always shown; the rest only after the first failed save. */
    val visibleErrors: StateFlow<Set<RuleFormError>> = combine(_errors, showAllErrors) { e, all ->
        if (all) e else e.filter { it is RuleFormError.InvalidRegex }.toSet()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Level colours from the settings, for the level picker. */
    val levelColors: StateFlow<Map<Level, Int>> = container.settings.settings
        .map { it.levelColors }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LevelColors.DEFAULT)

    init {
        if (ruleId == 0L && duplicateFromId == 0L) {
            // The search box holds one text: the sender says more than a title, which messaging
            // apps often fill with a group or conversation name.
            val p = prefill ?: RulePrefill()
            val senderCond = p.sender?.takeIf { it.isNotBlank() }
            val titleCond = p.title?.takeIf { it.isNotBlank() }
            val initial = RuleForm(
                name = p.name.orEmpty(),
                action = if (p.stack) RuleAction.STACK else RuleAction.PRIORITIZE,
                packages = setOfNotNull(p.packageName?.takeIf { it.isNotBlank() }),
                conditions = mapOf(ConditionSlot.ANY_TEXT to ConditionInput(pattern = (senderCond ?: titleCond).orEmpty())),
                anyTextFields = when {
                    senderCond != null -> setOf(TextField.SENDER)
                    titleCond != null -> setOf(TextField.TITLE)
                    else -> TextCondition.DEFAULT_FIELDS
                },
            )
            _initialForm.value = initial
            _form.value = initial
        } else if (ruleId == 0L) {
            launchLogged(TAG, "Loading rule", onError = { _status.update { it.copy(notFound = true) } }) {
                val sourceRule = container.rules.rules.first().firstOrNull { it.id == duplicateFromId }
                if (sourceRule == null) {
                    _status.update { it.copy(notFound = true) }
                } else {
                    val copyName = app.getString(R.string.rule_copy_suffix, sourceRule.displayName(app.resources))
                    val initial = RuleForm.from(sourceRule).copy(
                        id = 0L,
                        name = copyName,
                        source = RuleSource.USER,
                        presetId = null,
                        hitCount = 0L,
                        lastHitAt = null,
                    )
                    _initialForm.value = initial
                    _form.value = initial
                }
            }
        } else {
            launchLogged(TAG, "Loading rule", onError = { _status.update { it.copy(notFound = true) } }) {
                val rule = container.rules.rules.first().firstOrNull { it.id == ruleId }
                if (rule == null) {
                    _status.update { it.copy(notFound = true) }
                } else {
                    storedName = rule.name
                    val initial = RuleForm.from(rule).copy(name = rule.displayName(app.resources))
                    _initialForm.value = initial
                    _form.value = initial
                }
            }
        }
        // Debounced validation, so the matcher's regex cache does not grow on every keystroke.
        viewModelScope.launch {
            _form.filterNotNull().debounce(DEBOUNCE_MS).collect { f ->
                _errors.value = withContext(Dispatchers.Default) { f.validate(container.matcher).toSet() }
            }
        }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) { loadInstalledApps(app.packageManager) }
            _status.update { it.copy(apps = apps) }
        }
    }

    /**
     * Switches between the single search box and separate title, text and sender fields. Going back
     * is skipped while the form holds a rule the search box cannot show (see [needsAdvanced]).
     */
    fun setAdvanced(advanced: Boolean) {
        val f = _form.value ?: return
        if (advanced == f.advanced) return
        if (advanced) {
            _form.value = f.copy(advanced = true)
            return
        }
        val rule = f.toRule()
        if (needsAdvanced(rule)) return
        // A lone title, text or sender condition becomes a search in that field.
        val simple = RuleForm.from(rule)
        _form.value = f.copy(advanced = false, conditions = simple.conditions, anyTextFields = simple.anyTextFields)
    }

    fun update(transform: (RuleForm) -> RuleForm) {
        _form.value = _form.value?.let(transform)
    }

    fun save(onDone: () -> Unit) {
        val f = _form.value ?: return
        if (_status.value.saving) return
        val errors = f.validate(container.matcher)
        _errors.value = errors.toSet()
        if (errors.isNotEmpty()) {
            showAllErrors.value = true
            return
        }
        _status.update { it.copy(saving = true, saveFailed = false, deleteFailed = false) }
        launchLogged(TAG, "Saving rule", onError = { _status.update { it.copy(saveFailed = true) } }) {
            val rule = f.toRule()
            // An untouched preset name is saved as it was, so it keeps following the app language.
            val original = storedName?.takeIf { rule.name == _initialForm.value?.name?.trim() }
            container.rules.upsert(if (original != null) rule.copy(name = original) else rule)
            onDone()
        }.invokeOnCompletion { _status.update { it.copy(saving = false) } }
    }

    /** Deletes the loaded rule; does nothing for a rule that has not been saved yet. */
    fun delete(onDone: () -> Unit) {
        val f = _form.value ?: return
        if (f.id == 0L || _status.value.saving) return
        _status.update { it.copy(saving = true, saveFailed = false, deleteFailed = false) }
        launchLogged(TAG, "Deleting rule", onError = { _status.update { it.copy(deleteFailed = true) } }) {
            container.rules.delete(f.id)
            container.removeRuleThrottle(f.id)
            onDone()
        }.invokeOnCompletion { _status.update { it.copy(saving = false) } }
    }

    /** Evaluates the current draft rule against recent history using isolated engines. */
    fun runDryRun() {
        val f = _form.value ?: return
        if (_status.value.dryRunning) return
        _status.update { it.copy(dryRunning = true) }
        launchLogged(TAG, "Dry run") {
            val result = withContext(Dispatchers.Default) {
                val history = container.history.observe(null, null, DRY_RUN_HISTORY_LIMIT).first().asReversed()
                val existingRules = container.rules.rules.first()
                val draftRule = f.toRule().copy(id = if (f.id != 0L) f.id else -1L, enabled = true)
                val draftRules = if (f.id != 0L && existingRules.any { it.id == f.id }) {
                    existingRules.map { if (it.id == f.id) draftRule else it }
                } else {
                    existingRules + draftRule
                }
                var currentTime = 0L
                val baselineEngine = RuleEngine(container.matcher, ThrottleTracker { currentTime })
                val draftEngine = RuleEngine(container.matcher, ThrottleTracker { currentTime })
                val zone = ZoneId.systemDefault()
                var matchedCount = 0
                var changedCount = 0
                val collected = ArrayList<DryRunItem>()
                for (record in history) {
                    currentTime = record.snapshot.postedAt
                    val now = Instant.ofEpochMilli(currentTime).atZone(zone)
                    val oldDecision = baselineEngine.evaluate(record.snapshot, existingRules, now)
                    val newDecision = draftEngine.evaluate(record.snapshot, draftRules, now)
                    val matched = draftRule.id in newDecision.matchedRuleIds ||
                        container.matcher.matches(draftRule, record.snapshot, now)
                    val changed = oldDecision.kind != newDecision.kind
                    if (matched) matchedCount++
                    if (changed) changedCount++
                    if (matched || changed) {
                        collected.add(DryRunItem(record, oldDecision.kind, newDecision.kind, changed))
                    }
                }
                DryRunResult(
                    totalChecked = history.size,
                    matchedCount = matchedCount,
                    changedCount = changedCount,
                    items = collected.asReversed().take(DRY_RUN_DISPLAY_LIMIT),
                )
            }
            _status.update { it.copy(dryRun = result) }
        }.invokeOnCompletion { _status.update { it.copy(dryRunning = false) } }
    }

    fun clearDryRun() {
        _status.update { it.copy(dryRun = null) }
    }

    private companion object {
        const val TAG = "SieveRuleEdit"
        const val DEBOUNCE_MS = 300L
        const val DRY_RUN_HISTORY_LIMIT = 1000
        const val DRY_RUN_DISPLAY_LIMIT = 100
    }
}
