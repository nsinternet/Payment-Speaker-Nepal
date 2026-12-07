import {
  ChannelMeta,
  MerchantProfile,
  PaymentChannel,
  PaymentTransaction,
  VoiceSettings,
} from '../types';
import { buildAnnouncementScript } from '../utils/nepaliFormatter';

export const MERCHANT_AVATAR_URL = '/src/assets/images/merchant_avatar_1795505151022.jpg';
export const SOUNDBOX_HARDWARE_URL = '/src/assets/images/soundbox_hardware_1795505152147.jpg';

export const PAYMENT_CHANNELS: ChannelMeta[] = [
  {
    id: 'fonepay',
    label: 'Fonepay',
    nepaliLabel: 'फोनपे',
    phoneticNepali: 'Fonepay',
    accentHex: '#C81E38',
    shortCode: 'FP',
  },
  {
    id: 'esewa',
    label: 'eSewa',
    nepaliLabel: 'ईसेवा',
    phoneticNepali: 'eSewa',
    accentHex: '#15803D',
    shortCode: 'ES',
  },
  {
    id: 'khalti',
    label: 'Khalti',
    nepaliLabel: 'खल्ती',
    phoneticNepali: 'Khalti',
    accentHex: '#5B21B6',
    shortCode: 'KH',
  },
  {
    id: 'connectips',
    label: 'ConnectIPS',
    nepaliLabel: 'कनेक्ट आईपीएस',
    phoneticNepali: 'Connect IPS',
    accentHex: '#1D4ED8',
    shortCode: 'CI',
  },
  {
    id: 'imepay',
    label: 'IME Pay',
    nepaliLabel: 'आईएमई पे',
    phoneticNepali: 'IME Pay',
    accentHex: '#B91C1C',
    shortCode: 'IM',
  },
  {
    id: 'nepalpay',
    label: 'NepalPay',
    nepaliLabel: 'नेपालपे',
    phoneticNepali: 'NepalPay',
    accentHex: '#0F766E',
    shortCode: 'NP',
  },
];

export const DEFAULT_MERCHANT_PROFILE: MerchantProfile = {
  shopName: 'Himalayan Roast & Bakery',
  nepaliShopName: 'हिमालयन रोस्ट एण्ड बेकरी',
  ownerName: 'Maya Tamang',
  location: 'Thamel, Kathmandu',
  panNumber: '604829112',
  esewaNumber: '9807290802',
  merchantCode: 'FP-KTM-40928',
  terminalId: 'PSN-BOX-019',
  avatarUrl: MERCHANT_AVATAR_URL,
};

export const DEFAULT_VOICE_SETTINGS: VoiceSettings = {
  enabled: true,
  language: 'nepali',
  chime: 'classic',
  volume: 0.9,
  rate: 0.96,
  includeChannel: true,
  includePayerName: false,
  includeThankYou: true,
  minAlertAmount: 0,
  useDevanagariDigits: false,
  preferredVoiceURI: '',
  enabledChannels: {
    fonepay: true,
    esewa: true,
    khalti: true,
    connectips: true,
    imepay: true,
    nepalpay: true,
  },
};

function minsAgo(mins: number): string {
  return new Date(Date.now() - mins * 60 * 1000).toISOString();
}

function makeSeedTx(
  id: string,
  refNum: string,
  amount: number,
  channel: PaymentChannel,
  payerName: string,
  phone: string,
  remark: string,
  minutesAgo: number
): PaymentTransaction {
  const chMeta = PAYMENT_CHANNELS.find((c) => c.id === channel) ?? PAYMENT_CHANNELS[0];
  const script = buildAnnouncementScript(amount, chMeta, payerName, DEFAULT_VOICE_SETTINGS);
  return {
    id,
    referenceId: refNum,
    amount,
    channel,
    payerName,
    payerPhoneMasked: phone,
    remark,
    timestamp: minsAgo(minutesAgo),
    announced: true,
    announcementText: script.displayEnglish,
    nepaliScript: script.displayNepali,
  };
}

export const INITIAL_TRANSACTIONS: PaymentTransaction[] = [
  makeSeedTx('tx-101', 'FP208308079184', 1250, 'fonepay', 'Aarav Shrestha', '9841****82', '2x Himalayan Latte & Croissant', 4),
  makeSeedTx('tx-102', 'ES904281720411', 450, 'esewa', 'Prakriti Adhikari', '9808****19', 'Cinnamon Roll & Chiya', 18),
  makeSeedTx('tx-103', 'KH773910482910', 2850, 'khalti', 'Suman Gurung', '9860****44', 'Birthday Cake Pickup', 39),
  makeSeedTx('tx-104', 'CI550192837412', 8500, 'connectips', 'Nisha Maharjan', '9851****07', 'Office Coffee Beans (5 kg)', 72),
  makeSeedTx('tx-105', 'FP208308078612', 320, 'fonepay', 'Dipesh Thapa', '9849****63', 'Americano & Muffin', 105),
  makeSeedTx('tx-106', 'ES904281691822', 1680, 'esewa', 'Aarati Poudel', '9813****28', 'Breakfast Platter for 2', 142),
  makeSeedTx('tx-107', 'IM332910448120', 750, 'imepay', 'Rohan Karki', '9843****91', 'Artisan Sourdough Loaf', 189),
  makeSeedTx('tx-108', 'NP881029384715', 1950, 'nepalpay', 'Sabina Basnet', '9861****55', 'Matcha Set & Pastries', 235),
];

export const SIMULATOR_PRESETS = [
  { amount: 50, label: 'Rs. 50' },
  { amount: 150, label: 'Rs. 150' },
  { amount: 450, label: 'Rs. 450' },
  { amount: 1250, label: 'Rs. 1,250' },
  { amount: 3800, label: 'Rs. 3,800' },
  { amount: 12500, label: 'Rs. 12,500' },
];

export const DEMO_PAYMENT_POOL: Array<{
  payerName: string;
  phone: string;
  amount: number;
  channel: PaymentChannel;
  remark: string;
}> = [
  { payerName: 'Bikash Rai', phone: '9842****15', amount: 640, channel: 'fonepay', remark: '2x Iced Mocha' },
  { payerName: 'Sunita Lama', phone: '9803****77', amount: 1500, channel: 'esewa', remark: 'Whole Wheat Bread & Coffee' },
  { payerName: 'Prashant Joshi', phone: '9861****30', amount: 350, channel: 'khalti', remark: 'Masala Chiya & Samosa' },
  { payerName: 'Kiran Bajracharya', phone: '9851****94', amount: 4200, channel: 'connectips', remark: 'Catering Pastry Box' },
  { payerName: 'Manisha Bhandari', phone: '9840****62', amount: 890, channel: 'nepalpay', remark: 'Cappuccino & Cheesecake' },
  { payerName: 'Nabin Magar', phone: '9818****41', amount: 225, channel: 'imepay', remark: 'Espresso Double Shot' },
  { payerName: 'Ritu Shakya', phone: '9841****09', amount: 2450, channel: 'fonepay', remark: 'Roast Coffee Gift Pack' },
];
