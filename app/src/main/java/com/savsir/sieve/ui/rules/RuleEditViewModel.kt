package com.savsir.sieve.ui.rules

import android.app.Application
import android.util.Log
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
import java.text.Collator
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RuleFormError {
    NAME_EMPTY,
    LEVEL_REQUIRED,
    THROTTLE_WINDOW_REQUIRED,
    INVALID_ANY_TEXT_REGEX,
    INVALID_TITLE_REGEX,
    INVALID_TEXT_REGEX,
    INVALID_SENDER_REGEX,
    INVALID_EXCLUDE_REGEX,
    NO_CONDITION,
    ALLOWLIST_APPS_REQUIRED,
}

/** Editable mirror of [Rule]: strings and booleans only. */
data class RuleForm(
    val id: Long = 0,
    val name: String = "",
    val enabled: Boolean = true,
    val packages: Set<String> = emptySet(),
    val anyTextMode: MatchMode = MatchMode.CONTAINS,
    val anyTextPattern: String = "",
    /** Where [anyTextPattern] is searched; never empty. */
    val anyTextFields: Set<TextField> = TextCondition.DEFAULT_FIELDS,
    /**
     * Shows the separate title, text and sender fields and a regex switch per field. Only set for a
     * rule the single search box cannot show: one using those fields, or mixing regex and plain text.
     */
    val advanced: Boolean = false,
    val titleMode: MatchMode = MatchMode.CONTAINS,
    val titlePattern: String = "",
    val textMode: MatchMode = MatchMode.CONTAINS,
    val textPattern: String = "",
    val senderMode: MatchMode = MatchMode.CONTAINS,
    val senderPattern: String = "",
    val excludeMode: MatchMode = MatchMode.CONTAINS,
    val excludePattern: String = "",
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
    fun validate(matcher: ConditionMatcher): List<RuleFormError> {
        val errors = mutableListOf<RuleFormError>()
        if (name.isBlank()) errors += RuleFormError.NAME_EMPTY
        if (action == RuleAction.PRIORITIZE && level == null) errors += RuleFormError.LEVEL_REQUIRED
        if (action == RuleAction.ALLOWLIST && packages.isEmpty()) errors += RuleFormError.ALLOWLIST_APPS_REQUIRED
        if (action == RuleAction.THROTTLE) {
            val m = throttleMinutes.trim().toLongOrNull()
            if (m == null || m !in 1..MAX_THROTTLE_MINUTES) errors += RuleFormError.THROTTLE_WINDOW_REQUIRED
        }
        fun bad(mode: MatchMode, pattern: String) =
            mode == MatchMode.REGEX && pattern.isNotBlank() && matcher.regexError(pattern) != null
        if (bad(anyTextMode, anyTextPattern)) errors += RuleFormError.INVALID_ANY_TEXT_REGEX
        if (bad(titleMode, titlePattern)) errors += RuleFormError.INVALID_TITLE_REGEX
        if (bad(textMode, textPattern)) errors += RuleFormError.INVALID_TEXT_REGEX
        if (bad(senderMode, senderPattern)) errors += RuleFormError.INVALID_SENDER_REGEX
        if (bad(excludeMode, excludePattern)) errors += RuleFormError.INVALID_EXCLUDE_REGEX
        if (packages.isEmpty() && anyTextPattern.isBlank() && titlePattern.isBlank() &&
            textPattern.isBlank() && senderPattern.isBlank() &&
            !requiresAmount && !requiresRedacted && !timeEnabled
        ) {
            errors += RuleFormError.NO_CONDITION
        }
        return errors
    }

    /** Regex mode of the single search box and its exclusion, in the simple layout. */
    val regex: Boolean get() = anyTextMode == MatchMode.REGEX

    fun toRule(): Rule {
        fun cond(mode: MatchMode, pattern: String) =
            if (pattern.isBlank()) null else TextCondition(mode, pattern)
        val fields = anyTextFields.takeIf { it.isNotEmpty() && it != TextCondition.DEFAULT_FIELDS }
        val prioritize = action == RuleAction.PRIORITIZE
        return Rule(
            id = id,
            name = name.trim(),
            enabled = enabled,
            packages = packages,
            title = cond(titleMode, titlePattern),
            text = cond(textMode, textPattern),
            sender = cond(senderMode, senderPattern),
            anyText = cond(anyTextMode, anyTextPattern)?.copy(fields = fields),
            exclude = cond(excludeMode, excludePattern),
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
    // In the simple layout one regex switch covers both boxes, so an exclusion alone sets it too.
    anyTextMode = rule.anyText?.takeIf { it.pattern.isNotBlank() }?.mode
        ?: rule.exclude?.takeIf { it.pattern.isNotBlank() }?.mode
        ?: MatchMode.CONTAINS,
    anyTextPattern = rule.anyText?.pattern.orEmpty(),
    anyTextFields = rule.anyText?.fields?.takeIf { it.isNotEmpty() } ?: TextCondition.DEFAULT_FIELDS,
    advanced = needsAdvanced(rule),
    titleMode = rule.title?.mode ?: MatchMode.CONTAINS,
    titlePattern = rule.title?.pattern.orEmpty(),
    textMode = rule.text?.mode ?: MatchMode.CONTAINS,
    textPattern = rule.text?.pattern.orEmpty(),
    senderMode = rule.sender?.mode ?: MatchMode.CONTAINS,
    senderPattern = rule.sender?.pattern.orEmpty(),
    excludeMode = rule.exclude?.takeIf { it.pattern.isNotBlank() }?.mode
        ?: rule.anyText?.takeIf { it.pattern.isNotBlank() }?.mode
        ?: MatchMode.CONTAINS,
    excludePattern = rule.exclude?.pattern.orEmpty(),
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

data class AppEntry(val pkg: String, val label: String)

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

@OptIn(FlowPreview::class)
class RuleEditViewModel(
    private val container: AppContainer,
    private val app: Application,
    private val ruleId: Long,
    prefillPackage: String?,
    prefillTitle: String?,
    prefillSender: String?,
    prefillName: String? = null,
    /** Starts a new rule as "stack" instead of the default "prioritize". */
    prefillStack: Boolean = false,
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

    private val _notFound = MutableStateFlow(false)
    val notFound: StateFlow<Boolean> = _notFound

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed

    private val _deleteFailed = MutableStateFlow(false)
    val deleteFailed: StateFlow<Boolean> = _deleteFailed

    private val _errors = MutableStateFlow<Set<RuleFormError>>(emptySet())
    private val showAllErrors = MutableStateFlow(false)

    /** Regex errors are always shown; the rest only after the first failed save. */
    val visibleErrors: StateFlow<Set<RuleFormError>> = combine(_errors, showAllErrors) { e, all ->
        if (all) e else e.filter { it in REGEX_ERRORS }.toSet()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    val apps: StateFlow<List<AppEntry>?> = _apps

    private val _dryRun = MutableStateFlow<DryRunResult?>(null)
    val dryRun: StateFlow<DryRunResult?> = _dryRun

    private val _dryRunning = MutableStateFlow(false)
    val dryRunning: StateFlow<Boolean> = _dryRunning

    /** Level colours from the settings, for the level picker. */
    val levelColors: StateFlow<Map<Level, Int>> = container.settings.settings
        .map { it.levelColors }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LevelColors.DEFAULT)

    init {
        if (ruleId == 0L && duplicateFromId == 0L) {
            // The search box holds one text: the sender says more than a title, which messaging
            // apps often fill with a group or conversation name.
            val senderCond = prefillSender?.takeIf { it.isNotBlank() }
            val titleCond = prefillTitle?.takeIf { it.isNotBlank() }
            val initial = RuleForm(
                name = prefillName.orEmpty(),
                action = if (prefillStack) RuleAction.STACK else RuleAction.PRIORITIZE,
                packages = setOfNotNull(prefillPackage?.takeIf { it.isNotBlank() }),
                anyTextPattern = (senderCond ?: titleCond).orEmpty(),
                anyTextFields = when {
                    senderCond != null -> setOf(TextField.SENDER)
                    titleCond != null -> setOf(TextField.TITLE)
                    else -> TextCondition.DEFAULT_FIELDS
                },
            )
            _initialForm.value = initial
            _form.value = initial
        } else if (ruleId == 0L) {
            viewModelScope.launch {
                try {
                    val sourceRule = container.rules.rules.first().firstOrNull { it.id == duplicateFromId }
                    if (sourceRule == null) {
                        _notFound.value = true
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
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Loading rule failed: ${e.javaClass.simpleName}")
                    _notFound.value = true
                }
            }
        } else {
            viewModelScope.launch {
                try {
                    val rule = container.rules.rules.first().firstOrNull { it.id == ruleId }
                    if (rule == null) {
                        _notFound.value = true
                    } else {
                        storedName = rule.name
                        val initial = RuleForm.from(rule).copy(name = rule.displayName(app.resources))
                        _initialForm.value = initial
                        _form.value = initial
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Loading rule failed: ${e.javaClass.simpleName}")
                    _notFound.value = true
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
            _apps.value = withContext(Dispatchers.IO) { loadInstalledApps() }
        }
    }

    fun update(transform: (RuleForm) -> RuleForm) {
        _form.value = _form.value?.let(transform)
    }

    fun save(onDone: () -> Unit) {
        val f = _form.value ?: return
        if (_saving.value) return
        val errors = f.validate(container.matcher)
        _errors.value = errors.toSet()
        if (errors.isNotEmpty()) {
            showAllErrors.value = true
            return
        }
        _saving.value = true
        _saveFailed.value = false
        _deleteFailed.value = false
        viewModelScope.launch {
            try {
                val rule = f.toRule()
                // An untouched preset name is saved as it was, so it keeps following the app language.
                val original = storedName?.takeIf { rule.name == _initialForm.value?.name?.trim() }
                container.rules.upsert(if (original != null) rule.copy(name = original) else rule)
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Saving rule failed: ${e.javaClass.simpleName}")
                _saveFailed.value = true
            } finally {
                _saving.value = false
            }
        }
    }

    /** Deletes the loaded rule; does nothing for a rule that has not been saved yet. */
    fun delete(onDone: () -> Unit) {
        val f = _form.value ?: return
        if (f.id == 0L || _saving.value) return
        _saving.value = true
        _deleteFailed.value = false
        _saveFailed.value = false
        viewModelScope.launch {
            try {
                container.rules.delete(f.id)
                container.removeRuleThrottle(f.id)
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Deleting rule failed: ${e.javaClass.simpleName}")
                _deleteFailed.value = true
            } finally {
                _saving.value = false
            }
        }
    }

    /** Evaluates the current draft rule against recent history using isolated engines. */
    fun runDryRun() {
        val f = _form.value ?: return
        if (_dryRunning.value) return
        _dryRunning.value = true
        viewModelScope.launch {
            try {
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
                _dryRun.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Dry run failed: ${e.javaClass.simpleName}")
            } finally {
                _dryRunning.value = false
            }
        }
    }

    fun clearDryRun() {
        _dryRun.value = null
    }

    @Suppress("DEPRECATION")
    private fun loadInstalledApps(): List<AppEntry> = try {
        val pm = app.packageManager
        val collator = Collator.getInstance()
        pm.getInstalledApplications(0)
            .map { AppEntry(it.packageName, pm.getApplicationLabel(it).toString().ifBlank { it.packageName }) }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Listing apps failed: ${e.javaClass.simpleName}")
        emptyList()
    }

    private companion object {
        const val TAG = "SieveRuleEdit"
        const val DEBOUNCE_MS = 300L
        const val DRY_RUN_HISTORY_LIMIT = 1000
        const val DRY_RUN_DISPLAY_LIMIT = 100
        val REGEX_ERRORS = setOf(
            RuleFormError.INVALID_ANY_TEXT_REGEX,
            RuleFormError.INVALID_TITLE_REGEX,
            RuleFormError.INVALID_TEXT_REGEX,
            RuleFormError.INVALID_SENDER_REGEX,
            RuleFormError.INVALID_EXCLUDE_REGEX,
        )
    }
}
