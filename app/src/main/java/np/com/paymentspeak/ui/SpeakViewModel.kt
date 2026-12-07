package np.com.paymentspeak.ui

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import np.com.paymentspeak.model.AnnouncementLanguage
import np.com.paymentspeak.model.SpeakMode
import np.com.paymentspeak.model.SpokenPaymentRecord
import np.com.paymentspeak.service.PaymentNotificationListener
import np.com.paymentspeak.util.NepaliNumberWords
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class SpeakUiState(
    val amountInput: String = "500",
    val errorMsg: String? = null,
    val language: AnnouncementLanguage = AnnouncementLanguage.NEPALI,
    val speakMode: SpeakMode = SpeakMode.SPEAK_ONLY,
    val speakerEnabled: Boolean = true,
    val volume: Float = 0.95f,
    val isSpeaking: Boolean = false,
    val speakingId: String? = null,
    val history: List<SpokenPaymentRecord> = emptyList()
)

class SpeakViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val prefs = application.getSharedPreferences("payment_speak_prefs", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(SpeakUiState(history = loadHistory()))
    val uiState: StateFlow<SpeakUiState> = _uiState.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(application, this)
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _uiState.update { it.copy(isSpeaking = true) }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == "final") {
                    _uiState.update { it.copy(isSpeaking = false, speakingId = null) }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _uiState.update { it.copy(isSpeaking = false, speakingId = null) }
            }
        })

        // Automatically speak incoming eSewa / Fonepay / Khalti / ConnectIPS notifications
        viewModelScope.launch {
            PaymentNotificationListener.incomingPayments.collect { incoming ->
                recordAndSpeak(incoming.amount, sourceApp = incoming.sourceApp)
            }
        }
    }

    override fun onInit(status: Int) {
        ttsReady = (status == TextToSpeech.SUCCESS)
    }

    fun onAmountInputChange(value: String) {
        _uiState.update { it.copy(amountInput = value.filter { ch -> ch.isDigit() }.take(7), errorMsg = null) }
    }

    fun submitAmount() {
        val amount = _uiState.value.amountInput.toLongOrNull()
        if (amount == null || amount <= 0L || amount > 9_999_999L) {
            _uiState.update { it.copy(errorMsg = "Enter an amount between Rs. 1 and Rs. 99,99,999.") }
            return
        }
        recordAndSpeak(amount)
    }

    fun recordAndSpeak(amount: Long, sourceApp: String = "Manual") {
        val script = NepaliNumberWords.buildScript(amount)
        val record = SpokenPaymentRecord(
            id = "tx-${System.currentTimeMillis()}-${(100..999).random()}",
            amount = amount,
            sourceApp = sourceApp,
            nepaliText = script.displayNepali,
            englishText = script.displayEnglish,
            timestampMillis = System.currentTimeMillis()
        )
        _uiState.update { state ->
            val updated = (listOf(record) + state.history).take(100)
            saveHistory(updated)
            state.copy(amountInput = amount.toString(), errorMsg = null, history = updated)
        }
        speakAmount(amount, record.id)
    }

    fun speakAmount(amount: Long, recordId: String) {
        val state = _uiState.value
        if (!state.speakerEnabled || !ttsReady) return

        val engine = tts ?: return
        engine.stop()
        _uiState.update { it.copy(isSpeaking = true, speakingId = recordId) }

        viewModelScope.launch {
            if (state.speakMode == SpeakMode.CHIME_AND_SPEAK) {
                playChime((state.volume * 100).toInt().coerceIn(10, 100))
                delay(320)
            }

            val script = NepaliNumberWords.buildScript(amount)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, state.volume)
            }

            when (state.language) {
                AnnouncementLanguage.NEPALI -> {
                    selectLocale(engine, Locale("ne", "NP"), Locale("hi", "IN"))
                    engine.speak(script.speakNepali, TextToSpeech.QUEUE_FLUSH, params, "final")
                }
                AnnouncementLanguage.ENGLISH -> {
                    selectLocale(engine, Locale("en", "IN"), Locale.UK)
                    engine.speak(script.speakEnglish, TextToSpeech.QUEUE_FLUSH, params, "final")
                }
                AnnouncementLanguage.BILINGUAL -> {
                    selectLocale(engine, Locale("ne", "NP"), Locale("hi", "IN"))
                    engine.speak(script.speakNepali, TextToSpeech.QUEUE_FLUSH, params, "part1")
                    selectLocale(engine, Locale("en", "IN"), Locale.UK)
                    engine.speak(script.speakEnglish, TextToSpeech.QUEUE_ADD, params, "final")
                }
            }
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        _uiState.update { it.copy(isSpeaking = false, speakingId = null) }
    }

    fun setLanguage(language: AnnouncementLanguage) {
        _uiState.update { it.copy(language = language) }
        val latest = _uiState.value.history.firstOrNull()
        if (latest != null && _uiState.value.speakerEnabled) {
            speakAmount(latest.amount, latest.id)
        }
    }

    fun toggleSpeaker() {
        _uiState.update { it.copy(speakerEnabled = !it.speakerEnabled) }
    }

    fun toggleSpeakMode() {
        _uiState.update { state ->
            val next = if (state.speakMode == SpeakMode.SPEAK_ONLY) {
                SpeakMode.CHIME_AND_SPEAK
            } else {
                SpeakMode.SPEAK_ONLY
            }
            state.copy(speakMode = next)
        }
    }

    fun setVolume(volume: Float) {
        _uiState.update { it.copy(volume = volume.coerceIn(0.1f, 1.0f)) }
    }

    fun clearHistory() {
        stopSpeaking()
        saveHistory(emptyList())
        _uiState.update { it.copy(history = emptyList()) }
    }

    private fun selectLocale(engine: TextToSpeech, primary: Locale, fallback: Locale) {
        val result = engine.setLanguage(primary)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(fallback)
        }
    }

    private fun playChime(volumePercent: Int) {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, volumePercent)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 260)
        } catch (_: Exception) {
        }
    }

    private fun saveHistory(items: List<SpokenPaymentRecord>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("amount", item.amount)
                    put("sourceApp", item.sourceApp)
                    put("nepaliText", item.nepaliText)
                    put("englishText", item.englishText)
                    put("timestampMillis", item.timestampMillis)
                }
            )
        }
        prefs.edit().putString("history_json", arr.toString()).apply()
    }

    private fun loadHistory(): List<SpokenPaymentRecord> {
        val raw = prefs.getString("history_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                SpokenPaymentRecord(
                    id = obj.getString("id"),
                    amount = obj.getLong("amount"),
                    sourceApp = obj.optString("sourceApp", "Manual"),
                    nepaliText = obj.getString("nepaliText"),
                    englishText = obj.getString("englishText"),
                    timestampMillis = obj.getLong("timestampMillis")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun onCleared() {
        tts?.stop()
        tts?.shutdown()
        super.onCleared()
    }
}
