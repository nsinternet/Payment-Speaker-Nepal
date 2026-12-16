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
    val isUpdatingApp: Boolean = false
)

private data class UpdateUiState(
    val info: AppUpdateInfo? = null,
    val isUpdating: Boolean = false
)

class SpeakViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = PaymentSpeechEngine.getInstance(application)
    private val amountInput = MutableStateFlow("500")
    private val direction = MutableStateFlow(PaymentDirection.RECEIVED)
    private val errorMsg = MutableStateFlow<String?>(null)
    private val updateState = MutableStateFlow(UpdateUiState())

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
        viewModelScope.launch {
            val result = AppUpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
            if (result == null) {
                AppUpdateChecker.cleanStaleUpdates(getApplication())
            }
            updateState.value = UpdateUiState(info = result, isUpdating = false)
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
