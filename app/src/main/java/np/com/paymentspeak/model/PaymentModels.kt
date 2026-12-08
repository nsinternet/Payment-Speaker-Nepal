package np.com.paymentspeak.model

enum class AnnouncementLanguage(val shortLabel: String) {
    NEPALI("नेपाली"),
    ENGLISH("EN"),
    BILINGUAL("Both")
}

enum class SpeakMode(val label: String) {
    SPEAK_ONLY("Speak Only"),
    CHIME_AND_SPEAK("Chime + Speak")
}

enum class PaymentDirection(val label: String) {
    RECEIVED("Received"),
    SENT("Sent")
}

data class SpokenPaymentRecord(
    val id: String,
    val amount: Long,
    val direction: PaymentDirection,
    val sourceApp: String,
    val nepaliText: String,
    val englishText: String,
    val timestampMillis: Long
)
