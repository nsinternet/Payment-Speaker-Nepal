package np.com.paymentspeak.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import np.com.paymentspeak.model.AnnouncementLanguage
import np.com.paymentspeak.model.PaymentDirection
import np.com.paymentspeak.model.SpeakMode
import np.com.paymentspeak.model.SpokenPaymentRecord
import np.com.paymentspeak.util.NepaliNumberWords
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class SpeechEngineState(
    val language: AnnouncementLanguage = AnnouncementLanguage.NEPALI,
    val speakMode: SpeakMode = SpeakMode.SPEAK_ONLY,
    val speakerEnabled: Boolean = true,
    val volume: Float = 0.95f,
    val isSpeaking: Boolean = false,
    val speakingId: String? = null,
    val history: List<SpokenPaymentRecord> = emptyList()
)

/**
 * Shared singleton speech engine so both foreground Compose UI and background
 * PaymentNotificationListener speak incoming received/sent alerts immediately.
 */
class PaymentSpeechEngine private constructor(context: Context) : TextToSpeech.OnInitListener {

    companion object {
        @Volatile
        private var INSTANCE: PaymentSpeechEngine? = null

        fun getInstance(context: Context): PaymentSpeechEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PaymentSpeechEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("payment_speak_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(
        SpeechEngineState(
            language = loadLanguage(),
            speakMode = loadSpeakMode(),
            speakerEnabled = prefs.getBoolean("speaker_enabled", true),
            volume = prefs.getFloat("volume", 0.95f),
            history = loadHistory()
        )
    )
    val state: StateFlow<SpeechEngineState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: (() -> Unit)? = null
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private var wakeLock: PowerManager.WakeLock? = null

    init {
        tts = TextToSpeech(appContext, this).apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.update { it.copy(isSpeaking = true) }
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "final") {
                        releaseWakeLock()
                        _state.update { it.copy(isSpeaking = false, speakingId = null) }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    releaseWakeLock()
                    _state.update { it.copy(isSpeaking = false, speakingId = null) }
                }
            })
        }
    }

    override fun onInit(status: Int) {
        ttsReady = (status == TextToSpeech.SUCCESS)
        if (ttsReady) {
            pendingSpeech?.invoke()
            pendingSpeech = null
        }
    }

    fun recordAndSpeak(
        amount: Long,
        direction: PaymentDirection,
        sourceApp: String = "Manual"
    ) {
        val script = NepaliNumberWords.buildScript(amount, direction)
        val record = SpokenPaymentRecord(
            id = "tx-${System.currentTimeMillis()}-${(100..999).random()}",
            amount = amount,
            direction = direction,
            sourceApp = sourceApp,
            nepaliText = script.displayNepali,
            englishText = script.displayEnglish,
            timestampMillis = System.currentTimeMillis()
        )
        _state.update { current ->
            val updated = (listOf(record) + current.history).take(100)
            saveHistory(updated)
            current.copy(history = updated)
        }
        speakAmount(amount, direction, record.id)
    }

    fun speakAmount(amount: Long, direction: PaymentDirection, recordId: String) {
        val current = _state.value
        if (!current.speakerEnabled) return

        val executeSpeak = {
            val engine = tts
            if (engine != null && ttsReady) {
                acquireWakeLock()
                engine.stop()
                _state.update { it.copy(isSpeaking = true, speakingId = recordId) }

                scope.launch {
                    if (current.speakMode == SpeakMode.CHIME_AND_SPEAK) {
                        playChime((current.volume * 100).toInt().coerceIn(10, 100))
                        delay(300)
                    }

                    val script = NepaliNumberWords.buildScript(amount, direction)
                    val params = Bundle().apply {
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, current.volume)
                    }

                    when (current.language) {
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
        }

        if (ttsReady) {
            executeSpeak()
        } else {
            pendingSpeech = executeSpeak
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        releaseWakeLock()
        _state.update { it.copy(isSpeaking = false, speakingId = null) }
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock == null) {
                wakeLock = powerManager?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "PaymentSpeak:AlertWakeLock"
                )?.apply { setReferenceCounted(false) }
            }
            wakeLock?.acquire(6_000L)
        } catch (_: Exception) {
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    fun setLanguage(language: AnnouncementLanguage) {
        prefs.edit().putString("language", language.name).apply()
        _state.update { it.copy(language = language) }
        val latest = _state.value.history.firstOrNull()
        if (latest != null && _state.value.speakerEnabled) {
            speakAmount(latest.amount, latest.direction, latest.id)
        }
    }

    fun toggleSpeaker() {
        val next = !_state.value.speakerEnabled
        prefs.edit().putBoolean("speaker_enabled", next).apply()
        if (!next) tts?.stop()
        _state.update { it.copy(speakerEnabled = next, isSpeaking = if (next) it.isSpeaking else false) }
    }

    fun toggleSpeakMode() {
        val next = if (_state.value.speakMode == SpeakMode.SPEAK_ONLY) {
            SpeakMode.CHIME_AND_SPEAK
        } else {
            SpeakMode.SPEAK_ONLY
        }
        prefs.edit().putString("speak_mode", next.name).apply()
        _state.update { it.copy(speakMode = next) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0.1f, 1.0f)
        prefs.edit().putFloat("volume", clamped).apply()
        _state.update { it.copy(volume = clamped) }
    }

    fun clearHistory() {
        stopSpeaking()
        saveHistory(emptyList())
        _state.update { it.copy(history = emptyList()) }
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

    private fun loadLanguage(): AnnouncementLanguage {
        val saved = prefs.getString("language", AnnouncementLanguage.NEPALI.name)
        return AnnouncementLanguage.entries.firstOrNull { it.name == saved } ?: AnnouncementLanguage.NEPALI
    }

    private fun loadSpeakMode(): SpeakMode {
        val saved = prefs.getString("speak_mode", SpeakMode.SPEAK_ONLY.name)
        return SpeakMode.entries.firstOrNull { it.name == saved } ?: SpeakMode.SPEAK_ONLY
    }

    private fun saveHistory(items: List<SpokenPaymentRecord>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("amount", item.amount)
                    put("direction", item.direction.name)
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
                val dirName = obj.optString("direction", PaymentDirection.RECEIVED.name)
                val dir = PaymentDirection.entries.firstOrNull { it.name == dirName }
                    ?: PaymentDirection.RECEIVED
                SpokenPaymentRecord(
                    id = obj.getString("id"),
                    amount = obj.getLong("amount"),
                    direction = dir,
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
}
