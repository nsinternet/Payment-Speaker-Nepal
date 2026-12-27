package np.com.paymentspeak.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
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
            "received", "receive", "credited", "credit", "cr.", "cr ",
            "deposited", "deposit", "added", "cashback", "loaded", "refund",
            "remit", "transferred to your", "प्राप्त", "जम्मा", "आयो"
        )

        private val SENT_KEYWORDS = listOf(
            "sent", "send", "debited", "debit", "dr.", "dr ",
            "paid", "payment", "transferred", "transfer", "withdrawn", "withdraw",
            "deducted", "recharged", "topup", "top-up", "purchase",
            "पठाइयो", "भुक्तानी", "खर्च", "गयो"
        )

        private val PREFIX_AMOUNT_PATTERN = Pattern.compile(
            "(?:NPR|NRs|NRP|Rs|रु|रू)\\.?\\s*:?\\s*([0-9०-९,]{1,14}(?:\\.[0-9०-९]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        )

        private val SUFFIX_AMOUNT_PATTERN = Pattern.compile(
            "([0-9०-९,]{1,14}(?:\\.[0-9०-९]{1,2})?)\\s*(?:NPR|NRs|NRP|Rs|रु|रू)\\.?",
            Pattern.CASE_INSENSITIVE
        )

        fun rebindIfNeeded(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    requestRebind(
                        ComponentName(context.applicationContext, PaymentNotificationListener::class.java)
                    )
                } catch (_: Exception) {
                }
            }
        }
    }

    @Volatile
    private var lastSignature: String = ""
    @Volatile
    private var lastEventTimeMillis: Long = 0L
    private val dedupeLock = Any()

    override fun onListenerConnected() {
        super.onListenerConnected()
        // Warm up TTS immediately so the very first incoming notification speaks without delay
        PaymentSpeechEngine.getInstance(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString(" ") { it.toString() }
            .orEmpty()

        val combined = "$title $text $bigText $subText $summaryText $textLines".trim().take(600)
        if (combined.isBlank()) return

        val lower = combined.lowercase()
        val isReceived = RECEIVED_KEYWORDS.any { lower.contains(it) }
        val isSent = SENT_KEYWORDS.any { lower.contains(it) }

        if (!isReceived && !isSent) return

        val amount = extractAmount(combined) ?: return
        if (amount !in 1L..9_999_999L) return

        // Avoid duplicate announcements when an app updates the same notification
        val signature = "$pkg|$amount|$isReceived|$isSent"
        val now = System.currentTimeMillis()
        synchronized(dedupeLock) {
            if (signature == lastSignature && (now - lastEventTimeMillis) < 3500L) {
                return
            }
            lastSignature = signature
            lastEventTimeMillis = now
        }

        val sourceApp = WATCHED_WALLET_PACKAGES[pkg] ?: inferSourceLabel(pkg, lower)
        val direction = if (isReceived && !isSent) {
            PaymentDirection.RECEIVED
        } else if (isSent && !isReceived) {
            PaymentDirection.SENT
        } else if (
            lower.contains("received") ||
            lower.contains("credited") ||
            lower.contains("deposited") ||
            lower.contains("प्राप्त") ||
            lower.contains("जम्मा")
        ) {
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

    private fun extractAmount(text: String): Long? {
        val prefixMatcher = PREFIX_AMOUNT_PATTERN.matcher(text)
        val raw = if (prefixMatcher.find()) {
            prefixMatcher.group(1)
        } else {
            val suffixMatcher = SUFFIX_AMOUNT_PATTERN.matcher(text)
            if (suffixMatcher.find()) suffixMatcher.group(1) else null
        } ?: return null

        val normalized = normalizeDevanagariDigits(raw).replace(",", "")
        return normalized.toDoubleOrNull()?.toLong()
    }

    private fun normalizeDevanagariDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '०'..'९') {
                sb.append(('0'.code + (ch.code - '०'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun inferSourceLabel(pkg: String, lowerText: String): String {
        return when {
            lowerText.contains("esewa") -> "eSewa"
            lowerText.contains("fonepay") -> "Fonepay"
            lowerText.contains("khalti") -> "Khalti"
            lowerText.contains("connectips") -> "ConnectIPS"
            lowerText.contains("ime pay") || lowerText.contains("imepay") -> "IME Pay"
            lowerText.contains("nepalpay") -> "NepalPay"
            pkg.contains("messaging") || pkg.contains("sms") || pkg.contains("mms") -> "Bank SMS"
            else -> "Bank Alert"
        }
    }

    override fun onBind(intent: Intent?) = super.onBind(intent)
}
