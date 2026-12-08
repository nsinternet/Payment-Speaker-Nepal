package np.com.paymentspeak.service

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import np.com.paymentspeak.audio.PaymentSpeechEngine
import np.com.paymentspeak.model.PaymentDirection
import java.util.regex.Pattern

/**
 * Automatically listens for incoming Android notifications when money is RECEIVED or SENT
 * (eSewa, Fonepay, Khalti, ConnectIPS, IME Pay, NepalPay, and bank/SMS alerts)
 * and speaks the amount aloud via PaymentSpeechEngine—even in the background.
 */
class PaymentNotificationListener : NotificationListenerService() {

    companion object {
        private val WATCHED_WALLET_PACKAGES = mapOf(
            "com.f1soft.esewa" to "eSewa",
            "com.fonepay.fonepayapp" to "Fonepay",
            "com.khalti" to "Khalti",
            "com.nchl.connectips" to "ConnectIPS",
            "com.swifttechnology.imepay" to "IME Pay",
            "np.com.nepalpay" to "NepalPay"
        )

        private val RECEIVED_KEYWORDS = listOf(
            "received", "credited", "deposited", "added", "cashback",
            "loaded", "transferred to your", "प्राप्त", "जम्मा"
        )

        private val SENT_KEYWORDS = listOf(
            "sent", "debited", "paid", "payment of", "transferred",
            "withdrawn", "deducted", "recharged", "topup", "top-up",
            "पठाइयो", "भुक्तानी", "खर्च"
        )

        private val AMOUNT_PATTERN = Pattern.compile(
            "(?:NPR|NRs|Rs\\.?|रु\\.?)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        )
    }

    private var lastSignature: String = ""
    private var lastEventTimeMillis: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == packageName) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = "$title $text $bigText".trim()
        if (combined.isBlank()) return

        val lower = combined.lowercase()
        val isReceived = RECEIVED_KEYWORDS.any { lower.contains(it) }
        val isSent = SENT_KEYWORDS.any { lower.contains(it) }

        if (!isReceived && !isSent) return

        val matcher = AMOUNT_PATTERN.matcher(combined)
        if (!matcher.find()) return

        val cleanAmount = matcher.group(1)?.replace(",", "") ?: return
        val amount = cleanAmount.toDoubleOrNull()?.toLong() ?: return
        if (amount <= 0L) return

        // Avoid duplicate announcements when an app updates the same notification
        val signature = "$pkg|$amount|$isReceived|$isSent"
        val now = System.currentTimeMillis()
        if (signature == lastSignature && (now - lastEventTimeMillis) < 3500L) {
            return
        }
        lastSignature = signature
        lastEventTimeMillis = now

        val sourceApp = WATCHED_WALLET_PACKAGES[pkg] ?: inferSourceLabel(pkg, lower)
        val direction = if (isReceived && !isSent) {
            PaymentDirection.RECEIVED
        } else if (isSent && !isReceived) {
            PaymentDirection.SENT
        } else if (lower.contains("received") || lower.contains("credited") || lower.contains("प्राप्त")) {
            PaymentDirection.RECEIVED
        } else {
            PaymentDirection.SENT
        }

        PaymentSpeechEngine.getInstance(applicationContext).recordAndSpeak(
            amount = amount,
            direction = direction,
            sourceApp = sourceApp
        )
    }

    private fun inferSourceLabel(pkg: String, lowerText: String): String {
        return when {
            lowerText.contains("esewa") -> "eSewa"
            lowerText.contains("fonepay") -> "Fonepay"
            lowerText.contains("khalti") -> "Khalti"
            lowerText.contains("connectips") -> "ConnectIPS"
            lowerText.contains("ime pay") || lowerText.contains("imepay") -> "IME Pay"
            lowerText.contains("nepalpay") -> "NepalPay"
            pkg.contains("messaging") || pkg.contains("sms") -> "Bank SMS"
            else -> "Bank Alert"
        }
    }

    override fun onBind(intent: Intent?) = super.onBind(intent)
}
