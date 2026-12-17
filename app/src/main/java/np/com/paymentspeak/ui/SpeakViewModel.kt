package np.com.paymentspeak.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import np.com.paymentspeak.BuildConfig
import np.com.paymentspeak.audio.PaymentSpeechEngine
import np.com.paymentspeak.model.AnnouncementLanguage
import np.com.paymentspeak.model.PaymentDirection
import np.com.paymentspeak.model.SpeakMode
import np.com.paymentspeak.model.SpokenPaymentRecord
import np.com.paymentspeak.util.AppUpdateChecker
import np.com.paymentspeak.util.AppUpdateInfo
import np.com.paymentspeak.util.UpdateCheckOutcome
import java.io.File

data class SpeakUiState(
    val amountInput: String = "500",
    val direction: PaymentDirection = PaymentDirection.RECEIVED,
    val errorMsg: String? = null,
    val language: AnnouncementLanguage = AnnouncementLanguage.NEPALI,
    val speakMode: SpeakMode = SpeakMode.SPEAK_ONLY,
    val speakerEnabled: Boolean = true,
    val volume: Float = 0.95f,
    val isSpeaking: Boolean = false,
    val speakingId: String? = null,
    val history: List<SpokenPaymentRecord> = emptyList(),
    val currentVersion: String = "v${BuildConfig.VERSION_NAME}",
    val updateInfo: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val updateStatusMessage: String? = null,
    val isUpdatingApp: Boolean = false
)

private data class UpdateUiState(
    val info: AppUpdateInfo? = null,
    val isChecking: Boolean = false,
    val statusMessage: String? = null,
    val isUpdating: Boolean = false
)

class SpeakViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = PaymentSpeechEngine.getInstance(application)
    private val amountInput = MutableStateFlow("500")
    private val direction = MutableStateFlow(PaymentDirection.RECEIVED)
    private val errorMsg = MutableStateFlow<String?>(null)
    private val updateState = MutableStateFlow(UpdateUiState())
    private var lastUpdateCheckMs = 0L

    val uiState: StateFlow<SpeakUiState> = combine(
        amountInput,
        direction,
        errorMsg,
        engine.state,
        updateState
    ) { input, dir, err, engineState, upd ->
        SpeakUiState(
            amountInput = input,
            direction = dir,
            errorMsg = err,
            language = engineState.language,
            speakMode = engineState.speakMode,
            speakerEnabled = engineState.speakerEnabled,
            volume = engineState.volume,
            isSpeaking = engineState.isSpeaking,
            speakingId = engineState.speakingId,
            history = engineState.history,
            currentVersion = "v${BuildConfig.VERSION_NAME}",
            updateInfo = upd.info,
            isCheckingUpdate = upd.isChecking,
            updateStatusMessage = upd.statusMessage,
            isUpdatingApp = upd.isUpdating
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SpeakUiState(
            language = engine.state.value.language,
            speakMode = engine.state.value.speakMode,
            speakerEnabled = engine.state.value.speakerEnabled,
            volume = engine.state.value.volume,
            isSpeaking = engine.state.value.isSpeaking,
            speakingId = engine.state.value.speakingId,
            history = engine.state.value.history
        )
    )

    init {
        checkForUpdates(force = true)
    }

    fun checkForUpdates(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastUpdateCheckMs) < 180_000L) return
        if (updateState.value.isChecking || updateState.value.isUpdating) return

        lastUpdateCheckMs = now
        viewModelScope.launch {
            updateState.value = updateState.value.copy(
                isChecking = true,
                statusMessage = null
            )
            when (val outcome = AppUpdateChecker.checkForUpdateOutcome(BuildConfig.VERSION_NAME)) {
                is UpdateCheckOutcome.UpdateAvailable -> {
                    updateState.value = updateState.value.copy(
                        info = outcome.info,
                        isChecking = false,
                        statusMessage = "Version ${outcome.info.latestVersion} is ready to install."
                    )
                }
                is UpdateCheckOutcome.UpToDate -> {
                    AppUpdateChecker.cleanStaleUpdates(getApplication())
                    updateState.value = updateState.value.copy(
                        info = null,
                        isChecking = false,
                        statusMessage = "You are on the latest version (${outcome.latestVersion})."
                    )
                }
                UpdateCheckOutcome.RepoOrReleaseNotFound -> {
                    AppUpdateChecker.cleanStaleUpdates(getApplication())
                    updateState.value = updateState.value.copy(
                        info = null,
                        isChecking = false,
                        statusMessage = "No public APK release found on GitHub yet. Make sure the GitHub repository is Public and Sync / Push has finished building the release."
                    )
                }
                is UpdateCheckOutcome.Error -> {
                    updateState.value = updateState.value.copy(
                        isChecking = false,
                        statusMessage = outcome.reason
                    )
                }
            }
        }
    }

    fun startInAppUpdate(onReadyToInstall: (File) -> Unit, onFailed: () -> Unit) {
        val info = updateState.value.info ?: return
        if (updateState.value.isUpdating) return

        viewModelScope.launch {
            updateState.value = updateState.value.copy(isUpdating = true)
            val apkFile = AppUpdateChecker.fetchUpdatePackage(
                getApplication(),
                info.apkDownloadUrl
            )
            updateState.value = updateState.value.copy(isUpdating = false)
            if (apkFile != null) {
                onReadyToInstall(apkFile)
            } else {
                updateState.value = updateState.value.copy(
                    statusMessage = "Failed to download APK package. Try downloading from Releases."
                )
                onFailed()
            }
        }
    }

    fun onAmountInputChange(value: String) {
        amountInput.value = value.filter { ch -> ch.isDigit() }.take(7)
        errorMsg.value = null
    }

    fun setDirection(nextDirection: PaymentDirection) {
        direction.value = nextDirection
    }

    fun submitAmount() {
        val amount = amountInput.value.toLongOrNull()
        if (amount == null || amount <= 0L || amount > 9_999_999L) {
            errorMsg.value = "Enter an amount between Rs. 1 and Rs. 99,99,999."
            return
        }
        recordAndSpeak(amount, direction.value)
    }

    fun recordAndSpeak(
        amount: Long,
        paymentDirection: PaymentDirection = direction.value,
        sourceApp: String = "Manual"
    ) {
        amountInput.value = amount.toString()
        direction.value = paymentDirection
        errorMsg.value = null
        engine.recordAndSpeak(amount = amount, direction = paymentDirection, sourceApp = sourceApp)
    }

    fun speakAmount(amount: Long, paymentDirection: PaymentDirection, recordId: String) {
        engine.speakAmount(amount = amount, direction = paymentDirection, recordId = recordId)
    }

    fun stopSpeaking() {
        engine.stopSpeaking()
    }

    fun setLanguage(language: AnnouncementLanguage) {
        engine.setLanguage(language)
    }

    fun toggleSpeaker() {
        engine.toggleSpeaker()
    }

    fun toggleSpeakMode() {
        engine.toggleSpeakMode()
    }

    fun setVolume(volume: Float) {
        engine.setVolume(volume)
    }

    fun clearHistory() {
        engine.clearHistory()
    }
}
