package np.com.paymentspeak.service

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.regex.Pattern

data class IncomingWalletNotification(
    val amount: Long,
    val sourceApp: String
)

/**
 * Listens for real-time Android push notifications from Nepali payment apps
 * (eSewa, Fonepay, Khalti, ConnectIPS, IME Pay, NepalPay) and emits received NPR amounts.
 */
class PaymentNotificationListener : NotificationListenerService() {

    companion object {
        private val _incomingPayments = MutableSharedFlow<IncomingWalletNotification>(extraBufferCapacity = 16)
        val incomingPayments = _incomingPayments.asSharedFlow()

        private val WATCHED_PACKAGES = mapOf(
            "com.f1soft.esewa" to "eSewa",
            "com.fonepay.fonepayapp" to "Fonepay",
            "com.khalti" to "Khalti",
            "com.nchl.connectips" to "ConnectIPS",
            "com.swifttechnology.imepay" to "IME Pay",
            "np.com.nepalpay" to "NepalPay"
        )

        private val AMOUNT_PATTERN = Pattern.compile(
            "(?:NPR|Rs\\.?|रु\\.?)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val sourceName = WATCHED_PACKAGES[pkg] ?: return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combined = "$title $text"

        // Only announce incoming credits / received payments
        val lower = combined.lowercase()
        val isCredit = lower.contains("received") ||
            lower.contains("credited") ||
            lower.contains("प्राप्त") ||
            lower.contains("deposited")

        if (!isCredit) return

        val matcher = AMOUNT_PATTERN.matcher(combined)
        if (matcher.find()) {
            val clean = matcher.group(1)?.replace(",", "") ?: return
            val parsed = clean.toDoubleOrNull()?.toLong() ?: return
            if (parsed > 0L) {
                _incomingPayments.tryEmit(IncomingWalletNotification(amount = parsed, sourceApp = sourceName))
            }
        }
    }

    override fun onBind(intent: Intent?) = super.onBind(intent)
}
