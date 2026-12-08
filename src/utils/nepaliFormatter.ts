import { ChannelMeta, PaymentChannel, VoiceSettings } from '../types';

const DEVANAGARI_DIGITS = ['०', '१', '२', '३', '४', '५', '६', '७', '८', '९'];

export function toDevanagariDigits(value: string | number): string {
  return String(value).replace(/\d/g, (d) => DEVANAGARI_DIGITS[Number(d)] ?? d);
}

/**
 * Formats NPR numbers using the authentic Nepali / South Asian comma grouping:
 * e.g., 1250 -> "1,250", 125000 -> "1,25,000", 12500000 -> "1,25,00,000"
 */
export function formatNepaliNumber(amount: number, showDecimals = false): string {
  const isNegative = amount < 0;
  const abs = Math.abs(amount);
  const fixed = showDecimals ? abs.toFixed(2) : Math.round(abs).toString();
  const [intPart, decPart] = fixed.split('.');

  let formattedInt = intPart;
  if (intPart.length > 3) {
    const lastThree = intPart.slice(-3);
    const rest = intPart.slice(0, -3);
    const groupedRest = rest.replace(/\B(?=(\d{2})+(?!\d))/g, ',');
    formattedInt = `${groupedRest},${lastThree}`;
  }

  const combined = decPart ? `${formattedInt}.${decPart}` : formattedInt;
  return isNegative ? `-${combined}` : combined;
}

export function formatNPR(
  amount: number,
  options: { useDevanagari?: boolean; showDecimals?: boolean } = {}
): string {
  const { useDevanagari = false, showDecimals = false } = options;
  const numStr = formatNepaliNumber(amount, showDecimals);
  if (useDevanagari) {
    return `रु. ${toDevanagariDigits(numStr)}`;
  }
  return `Rs. ${numStr}`;
}

// Authentic Nepali number words 0 - 99
const NEPALI_UNITS: string[] = [
  'शून्य', 'एक', 'दुई', 'तीन', 'चार', 'पाँच', 'छ', 'सात', 'आठ', 'नौ',
  'दस', 'एघार', 'बाह्र', 'तेह्र', 'चौध', 'पन्ध्र', 'सोह्र', 'सत्र', 'अठार', 'उन्नाइस',
  'बीस', 'एक्काइस', 'बाइस', 'तेइस', 'चौबीस', 'पच्चीस', 'छब्बीस', 'सत्ताइस', 'अठ्ठाइस', 'उनन्तीस',
  'तीस', 'एकतीस', 'बत्तीस', 'तेत्तीस', 'चौँतीस', 'पैंतीस', 'छत्तीस', 'सैंतीस', 'अठतीस', 'उनन्चालीस',
  'चालीस', 'एकचालीस', 'बयालीस', 'त्रिचालीस', 'चवालीस', 'पैंतालीस', 'छयालीस', 'सच्चालीस', 'अठचालीस', 'उनन्चास',
  'पचास', 'एकाउन्न', 'बाउन्न', 'त्रिपन्न', 'चवन्न', 'पचपन्न', 'छपन्न', 'सन्ताउन्न', 'अन्ठाउन्न', 'उनन्साठी',
  'साठी', 'एकसट्ठी', 'बयसट्ठी', 'त्रिसट्ठी', 'चौंसट्ठी', 'पैंसट्ठी', 'छयसट्ठी', 'सतसट्ठी', 'अठसट्ठी', 'उनन्सत्तरी',
  'सत्तरी', 'एकहत्तर', 'बहत्तर', 'त्रिहत्तर', 'चौहत्तर', 'पचहत्तर', 'छयहत्तर', 'सतहत्तर', 'अठहत्तर', 'उनासी',
  'असी', 'एकासी', 'बयासी', 'त्रियासी', 'चौरासी', 'पचासी', 'छयासी', 'सतासी', 'अठासी', 'उनान्नब्बे',
  'नब्बे', 'एकानब्बे', 'बयानब्बे', 'त्रियानब्बे', 'चौरानब्बे', 'पन्चानब्बे', 'छयानब्बे', 'सन्तानब्बे', 'अन्ठानब्बे', 'उनान्सय',
];

const NEPALI_PHONETIC_UNITS: string[] = [
  'shunya', 'ek', 'dui', 'teen', 'chaar', 'paanch', 'chha', 'saat', 'aath', 'nau',
  'das', 'eghaara', 'baahra', 'tehra', 'chaudha', 'pandhra', 'sohra', 'satra', 'athaara', 'unnais',
  'bees', 'ekkais', 'baais', 'teis', 'chaubees', 'pachchees', 'chhabbees', 'sattais', 'atthais', 'unantees',
  'tees', 'ektees', 'battees', 'tettees', 'chautees', 'paintees', 'chhattees', 'saintees', 'athtees', 'unanchalees',
  'chaalees', 'ekchaalees', 'bayaalees', 'trichaalees', 'chawaalees', 'paintaalees', 'chhayaalees', 'sattaalees', 'athchaalees', 'unanchaas',
  'pachaas', 'ekaaunna', 'baaunna', 'tripanna', 'chawanna', 'pachpanna', 'chhappanna', 'santaaunna', 'anthaaunna', 'unansaathi',
  'saathi', 'eksatthi', 'bayasatthi', 'trisatthi', 'chausatthi', 'painsatthi', 'chhayasatthi', 'satsatthi', 'athsatthi', 'unansattari',
  'sattari', 'ekhattar', 'bahattar', 'trihattar', 'chauhattar', 'pachhattar', 'chhayahattar', 'satahattar', 'athhattar', 'unaasi',
  'assi', 'ekaasi', 'bayaasi', 'triyaasi', 'chauraasi', 'pachaasi', 'chhayaasi', 'sataasi', 'athaasi', 'unaannabbe',
  'nabbe', 'ekaanabbe', 'bayaanabbe', 'triyaanabbe', 'chauraanabbe', 'panchaanabbe', 'chhayaanabbe', 'santaanabbe', 'anthaanabbe', 'unaansaya',
];

export function numberToNepaliWords(num: number): string {
  const whole = Math.floor(Math.abs(num));
  if (whole === 0) return NEPALI_UNITS[0];
  if (whole < 100) return NEPALI_UNITS[whole];

  const parts: string[] = [];
  let rem = whole;

  const crore = Math.floor(rem / 10000000);
  if (crore > 0) {
    parts.push(`${numberToNepaliWords(crore)} करोड`);
    rem %= 10000000;
  }

  const lakh = Math.floor(rem / 100000);
  if (lakh > 0) {
    parts.push(`${NEPALI_UNITS[lakh] ?? numberToNepaliWords(lakh)} लाख`);
    rem %= 100000;
  }

  const thousand = Math.floor(rem / 1000);
  if (thousand > 0) {
    parts.push(`${NEPALI_UNITS[thousand]} हजार`);
    rem %= 1000;
  }

  const hundred = Math.floor(rem / 100);
  if (hundred > 0) {
    parts.push(`${NEPALI_UNITS[hundred]} सय`);
    rem %= 100;
  }

  if (rem > 0) {
    parts.push(NEPALI_UNITS[rem]);
  }

  return parts.join(' ');
}

export function numberToNepaliPhonetic(num: number): string {
  const whole = Math.floor(Math.abs(num));
  if (whole === 0) return NEPALI_PHONETIC_UNITS[0];
  if (whole < 100) return NEPALI_PHONETIC_UNITS[whole];

  const parts: string[] = [];
  let rem = whole;

  const crore = Math.floor(rem / 10000000);
  if (crore > 0) {
    parts.push(`${numberToNepaliPhonetic(crore)} crore`);
    rem %= 10000000;
  }

  const lakh = Math.floor(rem / 100000);
  if (lakh > 0) {
    parts.push(`${NEPALI_PHONETIC_UNITS[lakh] ?? numberToNepaliPhonetic(lakh)} laakh`);
    rem %= 100000;
  }

  const thousand = Math.floor(rem / 1000);
  if (thousand > 0) {
    parts.push(`${NEPALI_PHONETIC_UNITS[thousand]} hajaar`);
    rem %= 1000;
  }

  const hundred = Math.floor(rem / 100);
  if (hundred > 0) {
    parts.push(`${NEPALI_PHONETIC_UNITS[hundred]} saya`);
    rem %= 100;
  }

  if (rem > 0) {
    parts.push(NEPALI_PHONETIC_UNITS[rem]);
  }

  return parts.join(' ');
}

const EN_ONES = [
  '', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine',
  'ten', 'eleven', 'twelve', 'thirteen', 'fourteen', 'fifteen', 'sixteen', 'seventeen', 'eighteen', 'nineteen',
];
const EN_TENS = ['', '', 'twenty', 'thirty', 'forty', 'fifty', 'sixty', 'seventy', 'eighty', 'ninety'];

function enBelow100(n: number): string {
  if (n < 20) return EN_ONES[n];
  const t = Math.floor(n / 10);
  const o = n % 10;
  return o ? `${EN_TENS[t]} ${EN_ONES[o]}` : EN_TENS[t];
}

export function numberToEnglishWords(num: number): string {
  const whole = Math.floor(Math.abs(num));
  if (whole === 0) return 'zero';

  const parts: string[] = [];
  let rem = whole;

  const crore = Math.floor(rem / 10000000);
  if (crore > 0) {
    parts.push(`${numberToEnglishWords(crore)} crore`);
    rem %= 10000000;
  }

  const lakh = Math.floor(rem / 100000);
  if (lakh > 0) {
    parts.push(`${enBelow100(lakh)} lakh`);
    rem %= 100000;
  }

  const thousand = Math.floor(rem / 1000);
  if (thousand > 0) {
    parts.push(`${enBelow100(thousand)} thousand`);
    rem %= 1000;
  }

  const hundred = Math.floor(rem / 100);
  if (hundred > 0) {
    parts.push(`${EN_ONES[hundred]} hundred`);
    rem %= 100;
  }

  if (rem > 0) {
    parts.push(enBelow100(rem));
  }

  return parts.join(' ');
}

export interface BuiltAnnouncement {
  displayNepali: string;
  displayEnglish: string;
  speakNepaliDevanagari: string;
  speakNepaliPhonetic: string;
  speakEnglish: string;
}

export function buildAnnouncementScript(
  amount: number,
  channelMeta: ChannelMeta,
  payerName: string,
  settings: Pick<VoiceSettings, 'includeChannel' | 'includePayerName' | 'includeThankYou'>,
  direction: 'received' | 'sent' = 'received'
): BuiltAnnouncement {
  const wholeAmount = Math.round(amount);
  const nepWords = numberToNepaliWords(wholeAmount);
  const nepPhonetic = numberToNepaliPhonetic(wholeAmount);
  const enWords = numberToEnglishWords(wholeAmount);

  const nepDisplayDigits = toDevanagariDigits(formatNepaliNumber(wholeAmount));
  const isSent = direction === 'sent';
  const nepVerb = isSent ? 'पठाइयो।' : 'प्राप्त भयो।';
  const nepPhoneticVerb = isSent ? 'pathaaiyo.' : 'praapta bhayo.';
  const enVerb = isSent ? 'sent' : 'received';

  // Display Nepali (clean Devanagari banner)
  const displayNepParts: string[] = [];
  if (settings.includeChannel) {
    displayNepParts.push(isSent ? `${channelMeta.nepaliLabel} बाट` : `${channelMeta.nepaliLabel} बाट`);
  }
  displayNepParts.push(`रु. ${nepDisplayDigits} ${nepVerb}`);
  if (settings.includePayerName && payerName.trim()) {
    displayNepParts.push(`(${payerName.trim()})`);
  }
  if (!isSent && settings.includeThankYou) {
    displayNepParts.push('धन्यवाद!');
  }

  // Spoken Devanagari Nepali (for ne-NP / hi-IN TTS voices)
  const speakNepParts: string[] = [];
  if (settings.includeChannel) {
    speakNepParts.push(`${channelMeta.nepaliLabel} बाट`);
  }
  speakNepParts.push(`रुपैयाँ ${nepWords} ${nepVerb}`);
  if (settings.includePayerName && payerName.trim()) {
    speakNepParts.push(isSent ? `${payerName.trim()} लाई।` : `${payerName.trim()} बाट।`);
  }
  if (!isSent && settings.includeThankYou) {
    speakNepParts.push('धन्यवाद।');
  }

  // Phonetic Nepali (fallback for browsers that only have English voices)
  const phoneticParts: string[] = [];
  if (settings.includeChannel) {
    phoneticParts.push(`${channelMeta.phoneticNepali} baata`);
  }
  phoneticParts.push(`rupayaa ${nepPhonetic} ${nepPhoneticVerb}`);
  if (settings.includePayerName && payerName.trim()) {
    phoneticParts.push(isSent ? `${payerName.trim()} laai.` : `${payerName.trim()} baata.`);
  }
  if (!isSent && settings.includeThankYou) {
    phoneticParts.push('Dhanyabaad.');
  }

  // English announcement
  const enDisplayParts: string[] = [`Rs. ${formatNepaliNumber(wholeAmount)} ${enVerb}`];
  const enSpeakParts: string[] = [`Rupees ${enWords} ${enVerb}`];
  if (settings.includeChannel) {
    enDisplayParts.push(`via ${channelMeta.label}`);
    enSpeakParts.push(`via ${channelMeta.label}`);
  }
  if (settings.includePayerName && payerName.trim()) {
    const prep = isSent ? 'to' : 'from';
    enDisplayParts.push(`${prep} ${payerName.trim()}`);
    enSpeakParts.push(`${prep} ${payerName.trim()}`);
  }
  const addThanks = !isSent && settings.includeThankYou;
  const displayEnglish = `${enDisplayParts.join(' ')}.${addThanks ? ' Thank you.' : ''}`;
  const speakEnglish = `${enSpeakParts.join(' ')}.${addThanks ? ' Thank you.' : ''}`;

  return {
    displayNepali: displayNepParts.join(' '),
    displayEnglish,
    speakNepaliDevanagari: speakNepParts.join(' '),
    speakNepaliPhonetic: phoneticParts.join(' '),
    speakEnglish,
  };
}

export function formatRelativeTime(isoTimestamp: string): string {
  const diffSec = Math.max(0, Math.floor((Date.now() - new Date(isoTimestamp).getTime()) / 1000));
  if (diffSec < 45) return 'Just now';
  if (diffSec < 3600) {
    const mins = Math.floor(diffSec / 60);
    return `${mins} min${mins === 1 ? '' : 's'} ago`;
  }
  return new Date(isoTimestamp).toLocaleTimeString('en-US', {
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  });
}

export function formatClockTime(isoTimestamp: string): string {
  return new Date(isoTimestamp).toLocaleTimeString('en-US', {
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  });
}

export function getChannelById(channels: ChannelMeta[], id: PaymentChannel): ChannelMeta {
  return channels.find((c) => c.id === id) ?? channels[0];
}
