export type PaymentChannel =
  | 'fonepay'
  | 'esewa'
  | 'khalti'
  | 'connectips'
  | 'imepay'
  | 'nepalpay';

export type AnnouncementLanguage = 'nepali' | 'english' | 'bilingual';

export type ChimeProfile = 'classic' | 'bell' | 'digital' | 'silent';

export type NavTab = 'home' | 'payments' | 'qr' | 'settings';

export type PaymentDirection = 'received' | 'sent';

export interface PaymentTransaction {
  id: string;
  referenceId: string;
  amount: number;
  channel: PaymentChannel;
  payerName: string;
  payerPhoneMasked: string;
  remark: string;
  timestamp: string; // ISO string
  announced: boolean;
  announcementText: string;
  nepaliScript: string;
}

export interface ChannelMeta {
  id: PaymentChannel;
  label: string;
  nepaliLabel: string;
  phoneticNepali: string;
  accentHex: string;
  shortCode: string;
}

export interface VoiceSettings {
  enabled: boolean;
  language: AnnouncementLanguage;
  chime: ChimeProfile;
  volume: number; // 0 to 1
  rate: number; // 0.8 to 1.25
  includeChannel: boolean;
  includePayerName: boolean;
  includeThankYou: boolean;
  minAlertAmount: number;
  useDevanagariDigits: boolean;
  preferredVoiceURI: string;
  enabledChannels: Record<PaymentChannel, boolean>;
}

export interface MerchantProfile {
  shopName: string;
  nepaliShopName: string;
  ownerName: string;
  location: string;
  panNumber: string;
  esewaNumber: string;
  merchantCode: string;
  terminalId: string;
  avatarUrl: string;
}
