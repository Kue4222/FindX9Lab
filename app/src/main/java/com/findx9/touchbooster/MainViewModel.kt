package com.findx9.touchbooster

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RootStatus {
    CHECKING,
    GRANTED,
    DENIED
}

enum class HbpStatus {
    CHECKING,
    SUPPORTED,
    UNSUPPORTED,
    NEEDS_ROOT
}

data class SnackbarMessage(
    val text: String,
    val isError: Boolean = false
)

data class MainUiState(
    val language: AppLanguage = AppLanguage.TH,
    val isDarkGlass: Boolean = false,
    val rootStatus: RootStatus = RootStatus.CHECKING,
    val hbpStatus: HbpStatus = HbpStatus.CHECKING,
    val featuresOutput: String = "-",
    val commands: List<RootCommand> = RootCommands.items,
    val proCategories: List<ProTweakCategory> = ProTweaksEngine.categories,
    val appliedProTweakIds: Set<String> = emptySet(),
    val proLogsByCategory: Map<String, ProTweakRunResult> = emptyMap(),
    val proMasterLog: ProTweakRunResult? = null,
    val runningCommandId: String? = null,
    val runningProTaskId: String? = null,
    val tuning: HbpTuningConfig = HbpTuningConfig(),
    val keepAliveEnabled: Boolean = true,
    val bootAutoStartEnabled: Boolean = false,
    val bootAutoStartProTweaks: Boolean = false,
    val lastActiveCommandId: String? = null,
    val keepAliveStatus: KeepAliveStatus = KeepAliveStatus(),
    val overlayStatus: OverlayStatus = OverlayStatus(),
    val proUnlockedUntilMs: Long = 0L,
    val isOnline: Boolean = false,
    val rewardedAdState: RewardedAdState = RewardedAdState(),
    val liveHz: Double = 0.0,
    val peakHz: Double = 0.0,
    val touchResetSignal: Int = 0
) {
    val isBusy: Boolean
        get() = rootStatus == RootStatus.CHECKING || runningCommandId != null || runningProTaskId != null

    fun isProTweaksUnlocked(nowMs: Long = System.currentTimeMillis()): Boolean =
        !RewardedAdManager.ADS_ENABLED || proUnlockedUntilMs > nowMs

    val lastActiveProfileLabel: String?
        get() = lastActiveCommandId?.let { RootCommands.findById(it)?.hzLabel }

    val selectedPillIndex: Int
        get() {
            val activeId = keepAliveStatus.activeCommandId ?: lastActiveCommandId
            val idx = commands.indexOfFirst { it.id == activeId }
            return if (idx >= 0) idx else commands.lastIndex.coerceAtLeast(0)
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        MainUiState(
            language = TouchBoosterPrefs.getLanguage(application),
            isDarkGlass = TouchBoosterPrefs.isDarkGlassTheme(application),
            tuning = TouchBoosterPrefs.loadTuning(application),
            keepAliveEnabled = TouchBoosterPrefs.isKeepAliveEnabled(application),
            bootAutoStartEnabled = TouchBoosterPrefs.isBootAutoStartEnabled(application),
            bootAutoStartProTweaks = TouchBoosterPrefs.isBootAutoStartProTweaksEnabled(application),
            lastActiveCommandId = TouchBoosterPrefs.getLastActiveCommandId(application),
            appliedProTweakIds = TouchBoosterPrefs.getEnabledProTweakIds(application),
            keepAliveStatus = TouchBoosterState.status.value,
            overlayStatus = TouchBoosterState.overlayStatus.value,
            proUnlockedUntilMs = 0L,
            isOnline = NetworkUtils.isOnline(application),
            rewardedAdState = RewardedAdManager.state.value
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 1)
    val snackbarEvents: SharedFlow<SnackbarMessage> = _snackbarEvents.asSharedFlow()

    private fun s(): AppStrings = stringsFor(_uiState.value.language)

    init {
        viewModelScope.launch {
            TouchBoosterState.status.collect { serviceStatus ->
                _uiState.update { it.copy(keepAliveStatus = serviceStatus) }
            }
        }
        viewModelScope.launch {
            TouchBoosterState.overlayStatus.collect { overlay ->
                _uiState.update { it.copy(overlayStatus = overlay) }
            }
        }
        viewModelScope.launch {
            RewardedAdManager.state.collect { adState ->
                _uiState.update { it.copy(rewardedAdState = adState) }
            }
        }
        viewModelScope.launch {
            NetworkUtils.observeOnline(getApplication()).collect { online ->
                _uiState.update { it.copy(isOnline = online) }
                if (online && !RewardedAdManager.state.value.isReady && !RewardedAdManager.state.value.isLoading) {
                    RewardedAdManager.loadAd(getApplication())
                }
            }
        }
        checkEnvironment(showDeniedSnackbar = true)
    }

    fun onProTweaksUnlocked24h() {
        val unlockedUntil = TouchBoosterPrefs.unlockProTweaksFor24Hours(getApplication())
        _uiState.update { it.copy(proUnlockedUntilMs = unlockedUntil) }
        notifyMessage(s().msgProUnlocked24h, isError = false)
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.language == AppLanguage.TH) AppLanguage.EN else AppLanguage.TH
        TouchBoosterPrefs.setLanguage(getApplication(), next)
        _uiState.update { it.copy(language = next) }
    }

    fun toggleDarkGlassTheme() {
        val next = !_uiState.value.isDarkGlass
        TouchBoosterPrefs.setDarkGlassTheme(getApplication(), next)
        _uiState.update { it.copy(isDarkGlass = next) }
    }

    fun notifyMessage(text: String, isError: Boolean = false) {
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarMessage(text = text, isError = isError))
        }
    }

    fun checkEnvironment(showDeniedSnackbar: Boolean = true) {
        if (_uiState.value.runningCommandId != null || _uiState.value.runningProTaskId != null) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    rootStatus = RootStatus.CHECKING,
                    hbpStatus = HbpStatus.CHECKING
                )
            }

            val envResult = withContext(Dispatchers.IO) {
                val hasRoot = HbpShell.isRootAvailable()
                if (!hasRoot) {
                    Triple(RootStatus.DENIED, HbpStatus.NEEDS_ROOT, "-")
                } else {
                    val hasHbp = HbpShell.isHbpSupported()
                    val features = if (hasHbp) HbpShell.dumpFeatures() else "-"
                    Triple(
                        RootStatus.GRANTED,
                        if (hasHbp) HbpStatus.SUPPORTED else HbpStatus.UNSUPPORTED,
                        features
                    )
                }
            }

            _uiState.update {
                it.copy(
                    rootStatus = envResult.first,
                    hbpStatus = envResult.second,
                    featuresOutput = envResult.third
                )
            }

            if (envResult.first == RootStatus.DENIED && showDeniedSnackbar) {
                _snackbarEvents.emit(SnackbarMessage(text = s().msgNoRoot, isError = true))
            }
        }
    }

    fun updateSmoothLevel(value: Int) {
        val clamped = value.coerceIn(HbpTuningConfig.MIN_SMOOTH, HbpTuningConfig.MAX_SMOOTH)
        saveAndSyncTuning(_uiState.value.tuning.copy(smooth = clamped))
    }

    fun updateSensitiveLevel(value: Int) {
        val clamped = value.coerceIn(HbpTuningConfig.MIN_SENSITIVE, HbpTuningConfig.MAX_SENSITIVE)
        saveAndSyncTuning(_uiState.value.tuning.copy(sensitive = clamped))
    }

    fun updateKeepAliveIntervalSec(seconds: Int) {
        if (seconds !in HbpTuningConfig.ALLOWED_INTERVALS_SEC) return
        saveAndSyncTuning(_uiState.value.tuning.copy(keepAliveIntervalSec = seconds))
    }

    fun resetRecommendedTuning() {
        saveAndSyncTuning(HbpTuningConfig())
        notifyMessage(s().msgRecommendedRestored)
    }

    private fun saveAndSyncTuning(tuning: HbpTuningConfig) {
        val app = getApplication<Application>()
        TouchBoosterPrefs.saveTuning(app, tuning)
        _uiState.update { it.copy(tuning = tuning) }
        TouchBoosterService.notifyTuningUpdated(app)
    }

    fun setKeepAliveEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        TouchBoosterPrefs.setKeepAliveEnabled(app, enabled)
        _uiState.update { it.copy(keepAliveEnabled = enabled) }
        if (!enabled && _uiState.value.keepAliveStatus.isRunning) {
            TouchBoosterService.stop(app)
            notifyMessage(s().msgKeepAliveStopped)
        }
    }

    fun setBootAutoStartEnabled(enabled: Boolean) {
        TouchBoosterPrefs.setBootAutoStartEnabled(getApplication(), enabled)
        _uiState.update { it.copy(bootAutoStartEnabled = enabled) }
    }

    fun setBootAutoStartProTweaks(enabled: Boolean) {
        TouchBoosterPrefs.setBootAutoStartProTweaksEnabled(getApplication(), enabled)
        _uiState.update { it.copy(bootAutoStartProTweaks = enabled) }
    }

    fun setFloatingMonitorEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        val strings = s()
        if (enabled) {
            if (!Settings.canDrawOverlays(app)) {
                notifyMessage(strings.msgOverlayNeedPerm, isError = true)
                return
            }
            FloatingMonitorService.start(app, dragUnlocked = false)
            notifyMessage(strings.msgOverlayOn)
        } else {
            FloatingMonitorService.stop(app)
            notifyMessage(strings.msgOverlayOff)
        }
    }

    fun setFloatingMonitorDragUnlocked(unlocked: Boolean) {
        FloatingMonitorService.setDragUnlocked(getApplication(), unlocked)
        val strings = s()
        notifyMessage(if (unlocked) strings.msgOverlayUnlocked else strings.msgOverlayLocked)
    }

    fun onTouchHzUpdated(currentHz: Double, peakHz: Double) {
        _uiState.update { it.copy(liveHz = currentHz, peakHz = peakHz) }
    }

    fun resetTouchMeter() {
        _uiState.update {
            it.copy(liveHz = 0.0, peakHz = 0.0, touchResetSignal = it.touchResetSignal + 1)
        }
    }

    fun executeCommand(command: RootCommand) {
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            _uiState.update { it.copy(runningCommandId = command.id) }
            val strings = s()
            try {
                val context = getApplication<Application>()
                val tuning = _uiState.value.tuning

                if (command.isReset) {
                    TouchBoosterService.stop(context)
                    TouchBoosterPrefs.setLastActiveCommandId(context, null)
                    _uiState.update { it.copy(lastActiveCommandId = null) }
                    resetTouchMeter()
                }

                val feedback = withContext(Dispatchers.IO) {
                    val hasRoot = HbpShell.isRootAvailable()
                    if (!hasRoot) {
                        _uiState.update { it.copy(rootStatus = RootStatus.DENIED, hbpStatus = HbpStatus.NEEDS_ROOT) }
                        return@withContext SnackbarMessage(text = strings.msgNoRoot, isError = true)
                    }

                    val hasHbp = HbpShell.isHbpSupported()
                    _uiState.update {
                        it.copy(
                            rootStatus = RootStatus.GRANTED,
                            hbpStatus = if (hasHbp) HbpStatus.SUPPORTED else HbpStatus.UNSUPPORTED
                        )
                    }

                    if (command.requiresHbpDriver && !hasHbp) {
                        return@withContext SnackbarMessage(
                            text = "${strings.msgFailed} (${strings.msgNoHbp})",
                            isError = true
                        )
                    }

                    val result = HbpShell.execCommand(command.resolveCommand(tuning))
                    if (!result.isRootGranted) {
                        _uiState.update { it.copy(rootStatus = RootStatus.DENIED) }
                        return@withContext SnackbarMessage(text = strings.msgNoRoot, isError = true)
                    }

                    val latestFeatures = if (hasHbp) HbpShell.dumpFeatures() else _uiState.value.featuresOutput
                    _uiState.update { it.copy(featuresOutput = latestFeatures) }

                    if (result.isSuccess) {
                        if (command.hzLabel != null) {
                            TouchBoosterPrefs.setLastActiveCommandId(context, command.id)
                            _uiState.update { it.copy(lastActiveCommandId = command.id) }

                            if (_uiState.value.keepAliveEnabled) {
                                TouchBoosterService.start(context, command, skipInitialApply = true)
                            } else {
                                TouchBoosterService.stop(context)
                            }
                            resetTouchMeter()

                            val modeText = if (_uiState.value.keepAliveEnabled) {
                                "${command.hzLabel} + Keep-Alive ${tuning.keepAliveIntervalSec}${strings.secSuffix}"
                            } else {
                                command.hzLabel
                            }
                            SnackbarMessage(text = "${strings.msgSuccess} ($modeText)", isError = false)
                        } else if (command.isReset) {
                            SnackbarMessage(text = "${strings.msgSuccess} (${strings.msgResetDone})", isError = false)
                        } else {
                            val outPreview = result.stdoutText.replace("\n", " ").take(60)
                            val msg = if (outPreview.isNotEmpty()) "${strings.msgSuccess} ($outPreview)" else strings.msgSuccess
                            SnackbarMessage(text = msg, isError = false)
                        }
                    } else {
                        val err = result.firstErrorLine?.take(80)
                        val detail = if (!err.isNullOrEmpty()) "exit code ${result.exitCode}: $err" else "exit code ${result.exitCode}"
                        SnackbarMessage(text = "${strings.msgFailed} ($detail)", isError = true)
                    }
                }
                _snackbarEvents.emit(feedback)
            } catch (e: Exception) {
                val detail = e.localizedMessage?.take(80) ?: "Error"
                _snackbarEvents.emit(SnackbarMessage(text = "${strings.msgFailed} ($detail)", isError = true))
            } finally {
                _uiState.update { it.copy(runningCommandId = null) }
            }
        }
    }

    fun applySingleProTweak(category: ProTweakCategory) {
        if (_uiState.value.isBusy) return
        if (!_uiState.value.isProTweaksUnlocked()) {
            notifyMessage(s().msgProLockedWatchAd, isError = true)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(runningProTaskId = category.id) }
            val lang = _uiState.value.language
            val strings = stringsFor(lang)
            try {
                val res = withContext(Dispatchers.IO) {
                    ProTweaksEngine.applyCategory(category.id, lang)
                }
                _uiState.update { it.copy(proLogsByCategory = it.proLogsByCategory + (category.id to res)) }

                if (!res.isRootGranted) {
                    _uiState.update { it.copy(rootStatus = RootStatus.DENIED) }
                    _snackbarEvents.emit(SnackbarMessage(text = strings.msgNoRoot, isError = true))
                } else {
                    _uiState.update { it.copy(rootStatus = RootStatus.GRANTED) }
                    if (res.isSuccess) {
                        val updatedSet = _uiState.value.appliedProTweakIds + category.id
                        TouchBoosterPrefs.setEnabledProTweakIds(getApplication(), updatedSet)
                        _uiState.update { it.copy(appliedProTweakIds = updatedSet) }
                        _snackbarEvents.emit(
                            SnackbarMessage(text = "${strings.msgSuccess}: ${res.message}", isError = false)
                        )
                    } else {
                        val updatedSet = _uiState.value.appliedProTweakIds - category.id
                        TouchBoosterPrefs.setEnabledProTweakIds(getApplication(), updatedSet)
                        _uiState.update { it.copy(appliedProTweakIds = updatedSet) }
                        _snackbarEvents.emit(
                            SnackbarMessage(text = "${strings.msgFailed}: ${res.message}", isError = true)
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(runningProTaskId = null) }
            }
        }
    }

    fun applyAllProTweaks() {
        if (_uiState.value.isBusy) return
        if (!_uiState.value.isProTweaksUnlocked()) {
            notifyMessage(s().msgProLockedWatchAd, isError = true)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(runningProTaskId = TASK_APPLY_ALL_PRO) }
            val lang = _uiState.value.language
            val strings = stringsFor(lang)
            try {
                val allIds = ProTweaksEngine.categories.map { it.id }
                val (overall, perCategory) = withContext(Dispatchers.IO) {
                    ProTweaksEngine.applyCategories(allIds, lang)
                }

                _uiState.update {
                    it.copy(
                        proMasterLog = overall,
                        proLogsByCategory = it.proLogsByCategory + perCategory
                    )
                }

                if (!overall.isRootGranted) {
                    _uiState.update { it.copy(rootStatus = RootStatus.DENIED) }
                    _snackbarEvents.emit(SnackbarMessage(text = strings.msgNoRoot, isError = true))
                } else {
                    _uiState.update { it.copy(rootStatus = RootStatus.GRANTED) }
                    val succeededIds = perCategory.filterValues { it.isSuccess }.keys
                    val failedIds = perCategory.filterValues { !it.isSuccess }.keys
                    val updatedSet = (_uiState.value.appliedProTweakIds + succeededIds) - failedIds
                    TouchBoosterPrefs.setEnabledProTweakIds(getApplication(), updatedSet)
                    _uiState.update { it.copy(appliedProTweakIds = updatedSet) }

                    val hasFailures = failedIds.isNotEmpty()
                    _snackbarEvents.emit(
                        SnackbarMessage(
                            text = if (overall.isSuccess) "${strings.msgSuccess} (${overall.message})" else "${strings.msgFailed} (${overall.message})",
                            isError = !overall.isSuccess || hasFailures
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(runningProTaskId = null) }
            }
        }
    }

    fun revertAllProTweaks() {
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            _uiState.update { it.copy(runningProTaskId = TASK_REVERT_ALL_PRO) }
            val lang = _uiState.value.language
            val strings = stringsFor(lang)
            try {
                val res = withContext(Dispatchers.IO) {
                    ProTweaksEngine.revertAll(lang)
                }
                _uiState.update { it.copy(proMasterLog = res) }

                if (!res.isRootGranted) {
                    _uiState.update { it.copy(rootStatus = RootStatus.DENIED) }
                    _snackbarEvents.emit(SnackbarMessage(text = strings.msgNoRoot, isError = true))
                } else {
                    TouchBoosterPrefs.setEnabledProTweakIds(getApplication(), emptySet())
                    _uiState.update { it.copy(appliedProTweakIds = emptySet()) }
                    _snackbarEvents.emit(
                        SnackbarMessage(
                            text = if (res.isSuccess) "${strings.msgSuccess} (${res.message})" else "${strings.msgFailed} (${res.message})",
                            isError = !res.isSuccess
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(runningProTaskId = null) }
            }
        }
    }

    companion object {
        const val TASK_APPLY_ALL_PRO = "__apply_all_pro__"
        const val TASK_REVERT_ALL_PRO = "__revert_all_pro__"
    }
}
