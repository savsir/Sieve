package com.savsir.sieve.ui.onboarding

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.presets.PresetCatalog
import com.savsir.sieve.data.AppContainer
import com.savsir.sieve.notify.ChannelManager
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A suggested starter rule. [key] identifies it in the selection (the preset id, else the name). */
data class PresetItem(val key: String, val rule: Rule, val isFinance: Boolean)

data class OnboardingUiState(
    /** Null until the first permission read. */
    val permissions: PermissionSnapshot? = null,
    val presetsInstalled: Boolean = false,
    val presetsError: Boolean = false,
    val presetsLoading: Boolean = true,
    val presets: List<PresetItem> = emptyList(),
    val selected: Set<String> = emptySet(),
    val skipped: Set<OnboardingStep> = emptySet(),
    val makerConfirmed: Boolean = false,
)

class OnboardingViewModel(
    private val container: AppContainer,
    private val app: Application,
) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    private val channels = ChannelManager(app, container.settings)

    init {
        viewModelScope.launch {
            container.settings.settings.collect { s ->
                _state.update { it.copy(presetsInstalled = s.presetsInstalled) }
            }
        }
        loadPresets()
    }

    /** Re-reads permissions; call on every ON_RESUME. */
    fun refresh() {
        val fresh = readPermissions(app)
        val before = _state.value.permissions
        _state.update { it.copy(permissions = fresh) }
        if (fresh.dndGranted && before != null && !before.dndGranted) {
            // The critical channel may need recreating now that it can bypass DND.
            viewModelScope.launch {
                try {
                    channels.ensureChannels()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "ensureChannels failed: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun loadPresets() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.Default) {
                val installed = try {
                    app.packageManager.getInstalledApplications(0).map { it.packageName }.toSet()
                } catch (e: Exception) {
                    emptySet()
                }
                PresetCatalog.suggestFor(installed).map { r ->
                    PresetItem(
                        key = r.presetId ?: r.name,
                        rule = r,
                        isFinance = r.presetId?.startsWith("noise.") != true,
                    )
                }
            }
            _state.update { st ->
                st.copy(
                    presetsLoading = false,
                    presets = items,
                    selected = items.filter { it.isFinance }.map { it.key }.toSet(),
                )
            }
        }
    }

    fun togglePreset(key: String) {
        _state.update { st ->
            st.copy(selected = if (key in st.selected) st.selected - key else st.selected + key)
        }
    }

    fun installPresets() {
        val st = _state.value
        val chosen = st.presets.filter { it.key in st.selected }.map { it.rule }
        viewModelScope.launch {
            try {
                // A preset the user has since edited is still installed; do not add the default next to it.
                val installed = container.rules.rules.first().mapNotNull { it.presetId }.toSet()
                container.rules.importRules(chosen.filter { it.presetId !in installed })
                container.settings.update { it.copy(presetsInstalled = true) }
                _state.update { it.copy(presetsError = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Installing presets failed: ${e.javaClass.simpleName}")
                _state.update { it.copy(presetsError = true) }
            }
        }
    }

    fun skip(step: OnboardingStep) {
        _state.update { it.copy(skipped = it.skipped + step) }
    }

    fun confirmMaker() {
        _state.update { it.copy(makerConfirmed = true) }
    }

    /** Marks onboarding complete, then runs [onDone] on the main thread. */
    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            container.settings.update { it.copy(onboardingDone = true) }
            onDone()
        }
    }

    private companion object {
        const val TAG = "SieveOnboarding"
    }
}
