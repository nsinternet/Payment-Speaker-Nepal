package np.com.paymentspeak.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NepaliNumberWords {

    private val DEVANAGARI_DIGITS = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

    private val NEPALI_UNITS = arrayOf(
        "शून्य", "एक", "दुई", "तीन", "चार", "पाँच", "छ", "सात", "आठ", "नौ",
        "दस", "एघार", "बाह्र", "तेह्र", "चौध", "पन्ध्र", "सोह्र", "सत्र", "अठार", "उन्नाइस",
        "बीस", "एक्काइस", "बाइस", "तेइस", "चौबीस", "पच्चीस", "छब्बीस", "सत्ताइस", "अठ्ठाइस", "उनन्तीस",
        "तीस", "एकतीस", "बत्तीस", "तेत्तीस", "चौँतीस", "पैंतीस", "छत्तीस", "सैंतीस", "अठतीस", "उनन्चालीस",
        "चालीस", "एकचालीस", "बयालीस", "त्रिचालीस", "चवालीस", "पैंतालीस", "छयालीस", "सच्चालीस", "अठचालीस", "उनन्चास",
        "पचास", "एकाउन्न", "बाउन्न", "त्रिपन्न", "चवन्न", "पचपन्न", "छपन्न", "सन्ताउन्न", "अन्ठाउन्न", "उनन्साठी",
        "साठी", "एकसट्ठी", "बयसट्ठी", "त्रिसट्ठी", "चौंसट्ठी", "पैंसट्ठी", "छयसट्ठी", "सतसट्ठी", "अठसट्ठी", "उनन्सत्तरी",
        "सत्तरी", "एकहत्तर", "बहत्तर", "त्रिहत्तर", "चौहत्तर", "पचहत्तर", "छयहत्तर", "सतहत्तर", "अठहत्तर", "उनासी",
        "असी", "एकासी", "बयासी", "त्रियासी", "चौरासी", "पचासी", "छयासी", "सतासी", "अठासी", "उनान्नब्बे",
        "नब्बे", "एकानब्बे", "बयानब्बे", "त्रियानब्बे", "चौरानब्बे", "पन्चानब्बे", "छयानब्बे", "सन्तानब्बे", "अन्ठानब्बे", "उनान्सय"
    )

    private val EN_ONES = arrayOf(
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"
    )

    private val EN_TENS = arrayOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    fun toDevanagariDigits(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            if (ch in '0'..'9') {
                sb.append(DEVANAGARI_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatNepaliComma(amount: Long): String {
        val raw = kotlin.math.abs(amount).toString()
        if (raw.length <= 3) return if (amount < 0) "-$raw" else raw

        val lastThree = raw.takeLast(3)
        val prefix = raw.dropLast(3)
        val grouped = StringBuilder()
        var count = 0
        for (i in prefix.length - 1 downTo 0) {
            grouped.append(prefix[i])
            count++
            if (count % 2 == 0 && i != 0) {
                grouped.append(',')
            }
        }
        val formatted = "${grouped.reverse()},$lastThree"
        return if (amount < 0) "-$formatted" else formatted
    }

    fun formatNpr(amount: Long, useDevanagari: Boolean): String {
        val numStr = formatNepaliComma(amount)
        return if (useDevanagari) "रु. ${toDevanagariDigits(numStr)}" else "Rs. $numStr"
    }

    fun toNepaliWords(amount: Long): String {
        val whole = kotlin.math.abs(amount)
        if (whole == 0L) return NEPALI_UNITS[0]
        if (whole < 100L) return NEPALI_UNITS[whole.toInt()]

        val parts = mutableListOf<String>()
        var rem = whole

        val crore = rem / 10_000_000L
        if (crore > 0) {
            parts.add("${toNepaliWords(crore)} करोड")
            rem %= 10_000_000L
        }

        val lakh = rem / 100_000L
        if (lakh > 0) {
            parts.add("${NEPALI_UNITS.getOrElse(lakh.toInt()) { toNepaliWords(lakh) }} लाख")
            rem %= 100_000L
        }

        val thousand = rem / 1_000L
        if (thousand > 0) {
            parts.add("${NEPALI_UNITS[thousand.toInt()]} हजार")
            rem %= 1_000L
        }

        val hundred = rem / 100L
        if (hundred > 0) {
            parts.add("${NEPALI_UNITS[hundred.toInt()]} सय")
            rem %= 100L
        }

        if (rem > 0) {
            parts.add(NEPALI_UNITS[rem.toInt()])
        }

        return parts.joinToString(" ")
    }

    private fun enBelow100(n: Int): String {
        if (n < 20) return EN_ONES[n]
        val t = n / 10
        val o = n % 10
        return if (o == 0) EN_TENS[t] else "${EN_TENS[t]} ${EN_ONES[o]}"
    }

    fun toEnglishWords(amount: Long): String {
        val whole = kotlin.math.abs(amount)
        if (whole == 0L) return "zero"

        val parts = mutableListOf<String>()
        var rem = whole

        val crore = rem / 10_000_000L
        if (crore > 0) {
            parts.add("${toEnglishWords(crore)} crore")
            rem %= 10_000_000L
        }

        val lakh = rem / 100_000L
        if (lakh > 0) {
            parts.add("${enBelow100(lakh.toInt())} lakh")
            rem %= 100_000L
        }

        val thousand = rem / 1_000L
        if (thousand > 0) {
            parts.add("${enBelow100(thousand.toInt())} thousand")
            rem %= 1_000L
        }

        val hundred = rem / 100L
        if (hundred > 0) {
            parts.add("${EN_ONES[hundred.toInt()]} hundred")
            rem %= 100L
        }

        if (rem > 0) {
            parts.add(enBelow100(rem.toInt()))
        }

        return parts.joinToString(" ")
    }

    data class SpeechScript(
        val displayNepali: String,
        val displayEnglish: String,
        val speakNepali: String,
        val speakEnglish: String
    )

    fun buildScript(
        amount: Long,
        direction: np.com.paymentspeak.model.PaymentDirection = np.com.paymentspeak.model.PaymentDirection.RECEIVED
    ): SpeechScript {
        val nepDigits = toDevanagariDigits(formatNepaliComma(amount))
        val nepWords = toNepaliWords(amount)
        val enWords = toEnglishWords(amount)
        val isSent = direction == np.com.paymentspeak.model.PaymentDirection.SENT

        return if (isSent) {
            SpeechScript(
                displayNepali = "रु. $nepDigits पठाइयो।",
                displayEnglish = "Rs. ${formatNepaliComma(amount)} sent.",
                speakNepali = "रुपैयाँ $nepWords पठाइयो।",
                speakEnglish = "Rupees $enWords sent."
            )
        } else {
            SpeechScript(
                displayNepali = "रु. $nepDigits प्राप्त भयो। धन्यवाद!",
                displayEnglish = "Rs. ${formatNepaliComma(amount)} received. Thank you.",
                speakNepali = "रुपैयाँ $nepWords प्राप्त भयो। धन्यवाद।",
                speakEnglish = "Rupees $enWords received. Thank you."
            )
        }
    }

    fun formatTime(timestampMillis: Long): String {
        val diffSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
        val clock = SimpleDateFormat("h:mm a", Locale.US).format(Date(timestampMillis))
        val rel = when {
            diffSec < 45 -> "Just now"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            else -> clock
        }
        return "$rel · $clock"
    }
}
