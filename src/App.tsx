import React, { useCallback, useEffect, useState } from 'react';
import {
  Volume2,
  VolumeX,
  RotateCcw,
  Square,
  Sun,
  Moon,
  Trash2,
  History,
  Mic,
  X,
  Code2,
  BellRing,
  RefreshCw,
} from 'lucide-react';
import {
  AnnouncementLanguage,
  ChimeProfile,
  PaymentDirection,
  VoiceSettings,
} from './types';
import { PAYMENT_CHANNELS } from './data/initialData';
import {
  buildAnnouncementScript,
  formatClockTime,
  formatNPR,
  formatRelativeTime,
  getChannelById,
} from './utils/nepaliFormatter';
import { announcePaymentVoice, stopSpeaking } from './utils/audioEngine';
import { AdBanner } from './components/AdBanner';
import { KotlinProjectViewer } from './components/KotlinProjectViewer';
import { OfflineIndicator, PWAInstallButton } from './components/PWAInstallButton';
import { useLatestApkRelease, usePWAUpdate } from './hooks/usePWA';

type MobileTab = 'speak' | 'history' | 'kotlin';
type HistoryFilter = 'all' | 'received' | 'sent';

const PRESET_AMOUNTS = [50, 100, 250, 500, 1000, 5000];
const WAVE_BARS = [36, 68, 92, 50, 88, 64, 96, 44, 78, 56, 86, 40];
const HISTORY_STORAGE_KEY = 'psn_spoken_history_v1';
const VOICE_SETTINGS_STORAGE_KEY = 'psn_voice_settings_v1';

const DEFAULT_SPEAK_SETTINGS: VoiceSettings = {
  enabled: true,
  language: 'nepali',
  chime: 'silent',
  volume: 0.95,
  rate: 0.96,
  includeChannel: false,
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

function loadVoiceSettings(): VoiceSettings {
  try {
    const raw = localStorage.getItem(VOICE_SETTINGS_STORAGE_KEY);
    if (!raw || raw.length > 4096) return DEFAULT_SPEAK_SETTINGS;
    const parsed = JSON.parse(raw) as Record<string, unknown>;
    if (!parsed || typeof parsed !== 'object') return DEFAULT_SPEAK_SETTINGS;

    const language: AnnouncementLanguage =
      parsed.language === 'english' || parsed.language === 'bilingual'
        ? parsed.language
        : 'nepali';
    const chime: ChimeProfile =
      parsed.chime === 'classic' || parsed.chime === 'bell' || parsed.chime === 'digital'
        ? parsed.chime
        : 'silent';
    const rawVol = Number(parsed.volume);
    const volume = Number.isFinite(rawVol) ? Math.min(1, Math.max(0.1, rawVol)) : 0.95;
    const rawRate = Number(parsed.rate);
    const rate = Number.isFinite(rawRate) ? Math.min(1.4, Math.max(0.6, rawRate)) : 0.96;

    return {
      ...DEFAULT_SPEAK_SETTINGS,
      enabled: typeof parsed.enabled === 'boolean' ? parsed.enabled : true,
      language,
      chime,
      volume,
      rate,
    };
  } catch {
    return DEFAULT_SPEAK_SETTINGS;
  }
}

interface SpokenRecord {
  id: string;
  amount: number;
  direction: PaymentDirection;
  sourceApp: string;
  nepaliText: string;
  englishText: string;
  timestamp: string;
}

function loadHistory(): SpokenRecord[] {
  try {
    const raw = localStorage.getItem(HISTORY_STORAGE_KEY);
    if (!raw || raw.length > 200_000) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
      .map((item) => {
        const amount = Number(item.amount);
        if (!Number.isFinite(amount) || amount <= 0 || amount > 9_999_999) return null;
        const id = typeof item.id === 'string' ? item.id.slice(0, 64) : '';
        const nepaliText = typeof item.nepaliText === 'string' ? item.nepaliText.slice(0, 240) : '';
        const englishText = typeof item.englishText === 'string' ? item.englishText.slice(0, 240) : '';
        const timestamp = typeof item.timestamp === 'string' ? item.timestamp.slice(0, 48) : '';
        if (!id || !nepaliText || !englishText || !timestamp) return null;
        return {
          id,
          amount: Math.round(amount),
          direction: item.direction === 'sent' ? ('sent' as const) : ('received' as const),
          sourceApp: typeof item.sourceApp === 'string' ? item.sourceApp.slice(0, 40) : 'Manual',
          nepaliText,
          englishText,
          timestamp,
        };
      })
      .filter((entry): entry is SpokenRecord => entry !== null)
      .slice(0, 100);
  } catch {
    return [];
  }
}

export default function App() {
  const [activeTab, setActiveTab] = useState<MobileTab>('speak');
  const [historyFilter, setHistoryFilter] = useState<HistoryFilter>('all');
  const [confirmClearOpen, setConfirmClearOpen] = useState<boolean>(false);
  const [amountInput, setAmountInput] = useState<string>('500');
  const [direction, setDirection] = useState<PaymentDirection>('received');
  const [errorMsg, setErrorMsg] = useState<string>('');
  const [voiceSettings, setVoiceSettings] = useState<VoiceSettings>(loadVoiceSettings);
  const [isSpeaking, setIsSpeaking] = useState<boolean>(false);
  const [speakingId, setSpeakingId] = useState<string | null>(null);
  const [history, setHistory] = useState<SpokenRecord[]>(loadHistory);
  const [privacyOpen, setPrivacyOpen] = useState<boolean>(false);
  const latestApk = useLatestApkRelease();
  const { updateReady, applyUpdate } = usePWAUpdate();
  const [updateDialogOpen, setUpdateDialogOpen] = useState<boolean>(false);

  useEffect(() => {
    if (updateReady) {
      setUpdateDialogOpen(true);
      return;
    }
    if (latestApk.version !== 'Latest') {
      try {
        const dismissed = localStorage.getItem('psn_dismissed_apk_tag');
        if (dismissed !== latestApk.version) {
          setUpdateDialogOpen(true);
        }
      } catch {
        setUpdateDialogOpen(true);
      }
    }
  }, [updateReady, latestApk.version]);

  const dismissUpdateDialog = () => {
    setUpdateDialogOpen(false);
    if (!updateReady && latestApk.version !== 'Latest') {
      try {
        localStorage.setItem('psn_dismissed_apk_tag', latestApk.version);
      } catch {
        // Ignore storage errors
      }
    }
  };
  const [isDark, setIsDark] = useState<boolean>(() => {
    try {
      const saved = localStorage.getItem('psn_theme_v1');
      if (saved === 'dark') return true;
      if (saved === 'light') return false;
      return window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
    } catch {
      return false;
    }
  });

  useEffect(() => {
    const root = document.documentElement;
    if (isDark) {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    root.style.colorScheme = isDark ? 'dark' : 'light';
    try {
      localStorage.setItem('psn_theme_v1', isDark ? 'dark' : 'light');
    } catch {
      // Ignore storage errors
    }
  }, [isDark]);

  useEffect(() => {
    try {
      localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(history));
    } catch {
      // Ignore storage errors
    }
  }, [history]);

  useEffect(() => {
    try {
      localStorage.setItem(
        VOICE_SETTINGS_STORAGE_KEY,
        JSON.stringify({
          enabled: voiceSettings.enabled,
          language: voiceSettings.language,
          chime: voiceSettings.chime,
          volume: voiceSettings.volume,
          rate: voiceSettings.rate,
        })
      );
    } catch {
      // Ignore storage errors
    }
  }, [
    voiceSettings.enabled,
    voiceSettings.language,
    voiceSettings.chime,
    voiceSettings.volume,
    voiceSettings.rate,
  ]);

  const channelMeta = getChannelById(PAYMENT_CHANNELS, 'esewa');

  const playVoiceForAmount = useCallback(
    (
      amount: number,
      paymentDirection: PaymentDirection,
      recordId: string,
      overrideSettings?: VoiceSettings
    ) => {
      const cfg = overrideSettings ?? voiceSettings;
      const script = buildAnnouncementScript(
        amount,
        channelMeta,
        '',
        cfg,
        paymentDirection
      );

      if (!cfg.enabled) {
        return;
      }

      announcePaymentVoice(script, cfg, {
        onStart: () => {
          setIsSpeaking(true);
          setSpeakingId(recordId);
        },
        onEnd: () => {
          setIsSpeaking(false);
          setSpeakingId(null);
        },
      });
    },
    [voiceSettings, channelMeta]
  );

  const recordAndSpeakPayment = useCallback(
    (
      amount: number,
      paymentDirection: PaymentDirection = direction,
      sourceApp = 'Manual'
    ) => {
      const script = buildAnnouncementScript(
        amount,
        channelMeta,
        '',
        voiceSettings,
        paymentDirection
      );
      const entry: SpokenRecord = {
        id: `tx-${Date.now()}-${Math.floor(Math.random() * 1000)}`,
        amount,
        direction: paymentDirection,
        sourceApp,
        nepaliText: script.displayNepali,
        englishText: script.displayEnglish,
        timestamp: new Date().toISOString(),
      };

      setHistory((prev) => [entry, ...prev].slice(0, 100));
      playVoiceForAmount(amount, paymentDirection, entry.id);
    },
    [channelMeta, direction, voiceSettings, playVoiceForAmount]
  );

  const handlePaymentSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const numeric = Number(amountInput);
    if (
      amountInput.trim() === '' ||
      Number.isNaN(numeric) ||
      numeric <= 0 ||
      numeric > 9999999
    ) {
      setErrorMsg('Enter an amount between Rs. 1 and Rs. 99,99,999.');
      return;
    }
    setErrorMsg('');
    recordAndSpeakPayment(Math.round(numeric), direction, 'Manual');
  };

  const handleStop = () => {
    stopSpeaking();
    setIsSpeaking(false);
    setSpeakingId(null);
  };

  const handleLanguageChange = (language: AnnouncementLanguage) => {
    const next = { ...voiceSettings, language };
    setVoiceSettings(next);
    if (history[0] && next.enabled) {
      playVoiceForAmount(history[0].amount, history[0].direction, history[0].id, next);
    }
  };

  const handleToggleChime = () => {
    const nextChime: ChimeProfile = voiceSettings.chime === 'silent' ? 'classic' : 'silent';
    setVoiceSettings((prev) => ({ ...prev, chime: nextChime }));
  };

  const handleClearHistory = () => {
    handleStop();
    setHistory([]);
    setConfirmClearOpen(false);
  };

  const totalReceived = history
    .filter((item) => item.direction === 'received')
    .reduce((sum, item) => sum + item.amount, 0);
  const totalSent = history
    .filter((item) => item.direction === 'sent')
    .reduce((sum, item) => sum + item.amount, 0);
  const filteredHistory =
    historyFilter === 'all'
      ? history
      : history.filter((item) => item.direction === historyFilter);

  const parsedPreviewAmount = Number(amountInput);
  const validPreviewAmount =
    amountInput.trim() !== '' &&
    !Number.isNaN(parsedPreviewAmount) &&
    parsedPreviewAmount > 0 &&
    parsedPreviewAmount <= 9999999
      ? Math.round(parsedPreviewAmount)
      : null;

  const lastRecord = history[0] ?? null;
  const previewDirection: PaymentDirection = lastRecord?.direction ?? direction;

  const previewScript = buildAnnouncementScript(
    lastRecord?.amount ?? validPreviewAmount ?? 500,
    channelMeta,
    '',
    voiceSettings,
    previewDirection
  );

  const displayAmount = lastRecord?.amount ?? validPreviewAmount ?? 0;

  return (
    <div className="min-h-[100dvh] bg-[#F7F8FA] dark:bg-[#0B0F17] text-slate-900 dark:text-slate-100 flex flex-col w-full max-w-md lg:max-w-5xl mx-auto sm:border-x sm:border-slate-200 dark:sm:border-slate-800 relative">
      {/* Compact Sticky App Header (52px) */}
      <header className="sticky top-0 z-30 h-[52px] px-4 bg-white/95 dark:bg-[#111827]/95 backdrop-blur-md border-b border-slate-200 dark:border-slate-800 flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 min-w-0">
          <img
            src="/assets/aistudio/file_000000007e1c8210ba77ce88195bd71d_5e591c9d.png"
            alt="Payment Speak Nepal icon"
            referrerPolicy="no-referrer"
            className="w-8 h-8 rounded-lg object-cover shrink-0"
          />
          <h1 className="text-sm font-bold tracking-tight text-slate-900 dark:text-white truncate">
            Payment Speak
          </h1>
        </div>

        <div className="flex items-center gap-1.5 shrink-0">
          <PWAInstallButton />

          <div
            role="group"
            aria-label="Spoken language"
            className="inline-flex items-center p-0.5 rounded-lg bg-slate-100 dark:bg-slate-800"
          >
            {(
              [
                { id: 'nepali', label: 'नेपाली' },
                { id: 'english', label: 'EN' },
                { id: 'bilingual', label: 'Both' },
              ] as Array<{ id: AnnouncementLanguage; label: string }>
            ).map((lang) => {
              const active = voiceSettings.language === lang.id;
              return (
                <button
                  key={lang.id}
                  type="button"
                  onClick={() => handleLanguageChange(lang.id)}
                  className={`min-h-[32px] px-2.5 py-1 rounded-md text-[11px] font-semibold transition-colors whitespace-nowrap focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
                    active
                      ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                      : 'text-slate-600 dark:text-slate-400'
                  }`}
                >
                  {lang.label}
                </button>
              );
            })}
          </div>

          <button
            type="button"
            onClick={() => setIsDark((prev) => !prev)}
            aria-label={isDark ? 'Switch to light theme' : 'Switch to dark theme'}
            className="min-h-[44px] min-w-[44px] -mr-2 rounded-xl flex items-center justify-center text-slate-600 dark:text-slate-300 active:bg-slate-100 dark:active:bg-slate-800 focus-visible:outline-2 focus-visible:outline-[#C81E38]"
          >
            {isDark ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
          </button>
        </div>
      </header>

      <OfflineIndicator />

      {/* Scrollable Viewport (pb-24 clears bottom bar) */}
      <main className="flex-1 flex flex-col px-4 lg:px-6 pt-4 pb-24 gap-4">
        {activeTab === 'speak' ? (
          <div className="flex-1 flex flex-col gap-4">
            {(updateReady || latestApk.version !== 'Latest') && (
              <section
                aria-label="App Update Available"
                className="bg-white dark:bg-[#111827] border-2 border-[#C81E38] rounded-2xl px-4 py-3 flex items-center justify-between gap-3"
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  <RefreshCw className="w-4 h-4 text-[#C81E38] dark:text-rose-400 shrink-0" />
                  <div className="min-w-0">
                    <p className="text-xs font-bold text-slate-900 dark:text-white truncate">
                      {updateReady
                        ? 'Web App Update Ready'
                        : `APK Update Ready (${latestApk.version})`}
                    </p>
                    <p className="text-[11px] text-slate-500 dark:text-slate-400 truncate">
                      Tap to apply the latest Payment Speak Nepal update
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setUpdateDialogOpen(true)}
                  className="min-h-[44px] px-3.5 rounded-xl bg-[#C81E38] text-white text-xs font-semibold whitespace-nowrap shrink-0 active:scale-95 transition-transform focus-visible:outline-2 focus-visible:outline-[#C81E38]"
                >
                  Update App
                </button>
              </section>
            )}

            <div className="flex-1 grid grid-cols-1 lg:grid-cols-12 gap-4 lg:gap-6 items-start">
            <div className="lg:col-span-7 flex flex-col gap-4">
              {/* Auto-Speak Notification Listener Preview & Simulator */}
              <section
                aria-label="Notification Auto-Speak"
                className="bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl px-4 py-3.5 flex flex-col gap-2.5"
              >
                <div className="flex items-start gap-2.5">
                  <BellRing className="w-4 h-4 text-[#C81E38] dark:text-rose-400 shrink-0 mt-0.5" />
                  <div className="min-w-0">
                    <p className="text-xs font-semibold text-slate-900 dark:text-white">
                      Auto-Speak Received & Sent Alerts
                    </p>
                    <p className="text-[11px] text-slate-500 dark:text-slate-400 leading-snug mt-0.5">
                      Android APK automatically speaks eSewa, Fonepay, Khalti & bank notifications. Test both alerts below:
                    </p>
                  </div>
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      setDirection('received');
                      setAmountInput('500');
                      setErrorMsg('');
                      recordAndSpeakPayment(500, 'received', 'eSewa Alert');
                    }}
                    className="min-h-[44px] px-3 rounded-xl border border-emerald-200 dark:border-emerald-900/60 bg-emerald-50/70 dark:bg-emerald-950/30 text-emerald-800 dark:text-emerald-300 text-xs font-semibold whitespace-nowrap active:scale-[0.98] transition-transform focus-visible:outline-2 focus-visible:outline-emerald-600"
                  >
                    Alert: +Rs. 500
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setDirection('sent');
                      setAmountInput('250');
                      setErrorMsg('');
                      recordAndSpeakPayment(250, 'sent', 'Fonepay Alert');
                    }}
                    className="min-h-[44px] px-3 rounded-xl border border-rose-200 dark:border-rose-900/60 bg-rose-50/70 dark:bg-rose-950/30 text-[#C81E38] dark:text-rose-300 text-xs font-semibold whitespace-nowrap active:scale-[0.98] transition-transform focus-visible:outline-2 focus-visible:outline-[#C81E38]"
                  >
                    Alert: -Rs. 250
                  </button>
                </div>
              </section>

            {/* Stretch Zone: Live Voice Status & Spoken Phrase */}
            <section
              aria-label="Live Voice Display"
              className="bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl p-5 space-y-4"
            >
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
                    {isSpeaking
                      ? `Speaking ${previewDirection} alert`
                      : lastRecord
                        ? `Last ${lastRecord.direction} · ${lastRecord.sourceApp}`
                        : 'Ready to speak'}
                  </p>
                  <div
                    className={`text-4xl font-bold tracking-tight font-mono-tabular mt-1 ${
                      displayAmount > 0
                        ? previewDirection === 'sent'
                          ? 'text-[#C81E38] dark:text-rose-400'
                          : 'text-emerald-700 dark:text-emerald-400'
                        : 'text-slate-900 dark:text-white'
                    }`}
                  >
                    {displayAmount > 0
                      ? `${previewDirection === 'sent' ? '-' : '+'}${formatNPR(displayAmount, {
                          useDevanagari: voiceSettings.language === 'nepali',
                        })}`
                      : 'Rs. 0'}
                  </div>
                </div>

                <div aria-hidden="true" className="flex items-center gap-1 h-9 shrink-0 pt-2">
                  {WAVE_BARS.map((heightPct, idx) => (
                    <span
                      key={idx}
                      style={{
                        height: `${isSpeaking ? heightPct : 18}%`,
                        animationDelay: `${idx * 45}ms`,
                      }}
                      className={`w-1 rounded-full transition-colors ${
                        isSpeaking
                          ? 'bg-[#C81E38] dark:bg-rose-400 voice-bar-active'
                          : 'bg-slate-200 dark:bg-slate-700'
                      }`}
                    />
                  ))}
                </div>
              </div>

              <div className="rounded-xl bg-slate-50 dark:bg-slate-900/70 p-3.5 flex items-center justify-between gap-3">
                <div className="min-w-0 space-y-0.5">
                  {(voiceSettings.language === 'nepali' ||
                    voiceSettings.language === 'bilingual') && (
                    <p className="text-sm font-semibold text-slate-900 dark:text-white font-nepali leading-snug">
                      “{previewScript.displayNepali}”
                    </p>
                  )}
                  {(voiceSettings.language === 'english' ||
                    voiceSettings.language === 'bilingual') && (
                    <p className="text-xs font-medium text-slate-600 dark:text-slate-300 leading-snug">
                      “{previewScript.displayEnglish}”
                    </p>
                  )}
                </div>

                {isSpeaking ? (
                  <button
                    type="button"
                    onClick={handleStop}
                    className="min-h-[44px] px-3.5 py-2 rounded-xl bg-slate-900 dark:bg-white text-white dark:text-slate-900 text-xs font-semibold flex items-center gap-1.5 shrink-0 whitespace-nowrap"
                  >
                    <Square className="w-3.5 h-3.5 fill-current" />
                    <span>Stop</span>
                  </button>
                ) : (
                  lastRecord && (
                    <button
                      type="button"
                      onClick={() =>
                        playVoiceForAmount(
                          lastRecord.amount,
                          lastRecord.direction,
                          lastRecord.id
                        )
                      }
                      aria-label="Replay last payment"
                      className="min-h-[44px] min-w-[44px] px-3 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-800 text-slate-800 dark:text-slate-100 text-xs font-semibold flex items-center justify-center gap-1.5 active:scale-95 transition-transform shrink-0"
                    >
                      <RotateCcw className="w-3.5 h-3.5" />
                      <span>Replay</span>
                    </button>
                  )
                )}
              </div>

              <div className="flex items-center justify-between gap-2 pt-1 border-t border-slate-100 dark:border-slate-800">
                <button
                  type="button"
                  onClick={() =>
                    setVoiceSettings((prev) => ({ ...prev, enabled: !prev.enabled }))
                  }
                  aria-pressed={voiceSettings.enabled}
                  className="min-h-[44px] px-2.5 rounded-lg text-xs font-semibold text-slate-700 dark:text-slate-300 flex items-center gap-1.5 whitespace-nowrap"
                >
                  {voiceSettings.enabled ? (
                    <>
                      <Volume2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />
                      <span>Speaker On</span>
                    </>
                  ) : (
                    <>
                      <VolumeX className="w-4 h-4 text-slate-400" />
                      <span>Muted</span>
                    </>
                  )}
                </button>

                <button
                  type="button"
                  onClick={handleToggleChime}
                  className="min-h-[44px] px-2.5 rounded-lg text-xs font-medium text-slate-600 dark:text-slate-400 whitespace-nowrap"
                >
                  {voiceSettings.chime === 'silent' ? 'Speak Only' : 'Chime + Speak'}
                </button>

                <label className="flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400 pr-1">
                  <span className="sr-only">Volume</span>
                  <input
                    type="range"
                    min={0.1}
                    max={1}
                    step={0.05}
                    value={voiceSettings.volume}
                    onChange={(e) =>
                      setVoiceSettings((prev) => ({
                        ...prev,
                        volume: parseFloat(e.target.value),
                      }))
                    }
                    className="w-16 accent-[#C81E38]"
                  />
                  <span className="font-mono-tabular w-8 text-right">
                    {Math.round(voiceSettings.volume * 100)}%
                  </span>
                </label>
              </div>
            </section>

            {/* Sponsored Banner */}
            <AdBanner format="horizontal" />
            </div>

            {/* Natural Thumb Zone / Right Column: Amount Input + Presets + Speak CTA */}
            <form
              onSubmit={handlePaymentSubmit}
              className="lg:col-span-5 bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl p-5 space-y-4"
            >
              <div>
                <div className="flex items-center justify-between gap-2 mb-2">
                  <label
                    htmlFor="mobile-payment-amount"
                    className="block text-xs font-medium text-slate-600 dark:text-slate-300"
                  >
                    Payment Amount (NPR)
                  </label>

                  <div
                    role="group"
                    aria-label="Payment direction"
                    className="inline-flex items-center p-0.5 rounded-lg bg-slate-100 dark:bg-slate-800"
                  >
                    {(
                      [
                        { id: 'received', label: 'Received' },
                        { id: 'sent', label: 'Sent' },
                      ] as Array<{ id: PaymentDirection; label: string }>
                    ).map((dir) => {
                      const active = direction === dir.id;
                      return (
                        <button
                          key={dir.id}
                          type="button"
                          onClick={() => setDirection(dir.id)}
                          className={`min-h-[32px] px-3 py-1 rounded-md text-[11px] font-semibold transition-colors whitespace-nowrap focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
                            active
                              ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                              : 'text-slate-600 dark:text-slate-400'
                          }`}
                        >
                          {dir.label}
                        </button>
                      );
                    })}
                  </div>
                </div>

                <div className="relative">
                  <span className="absolute left-4 top-1/2 -translate-y-1/2 text-base font-semibold text-slate-400 select-none">
                    Rs.
                  </span>
                  <input
                    id="mobile-payment-amount"
                    type="number"
                    inputMode="numeric"
                    min={1}
                    max={9999999}
                    step={1}
                    value={amountInput}
                    onChange={(e) => {
                      setAmountInput(e.target.value);
                      if (errorMsg) setErrorMsg('');
                    }}
                    placeholder="Enter amount"
                    className="w-full h-14 pl-14 pr-12 rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-700 text-2xl font-bold font-mono-tabular text-slate-900 dark:text-white focus:outline-none focus:border-[#C81E38] focus:ring-2 focus:ring-[#C81E38]/15"
                  />
                  {amountInput !== '' && (
                    <button
                      type="button"
                      onClick={() => {
                        setAmountInput('');
                        setErrorMsg('');
                      }}
                      aria-label="Clear amount"
                      className="absolute right-1.5 top-1/2 -translate-y-1/2 min-h-[44px] min-w-[44px] rounded-lg flex items-center justify-center text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 focus-visible:outline-2 focus-visible:outline-[#C81E38]"
                    >
                      <X className="w-4 h-4" />
                    </button>
                  )}
                </div>
                {errorMsg && (
                  <p className="text-xs text-rose-600 dark:text-rose-400 mt-1.5">
                    {errorMsg}
                  </p>
                )}

                <div className="grid grid-cols-3 gap-2 mt-3">
                  {PRESET_AMOUNTS.map((amt) => {
                    const selected = Number(amountInput) === amt;
                    return (
                      <button
                        key={amt}
                        type="button"
                        onClick={() => {
                          setAmountInput(String(amt));
                          setErrorMsg('');
                          recordAndSpeakPayment(amt, direction, 'Manual');
                        }}
                        className={`min-h-[46px] px-3 py-2 rounded-xl text-sm font-semibold font-mono-tabular border active:scale-[0.97] transition-all whitespace-nowrap focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
                          selected
                            ? 'bg-slate-900 text-white border-slate-900 dark:bg-white dark:text-slate-900 dark:border-white'
                            : 'bg-slate-50 dark:bg-slate-900 border-slate-200 dark:border-slate-700 text-slate-800 dark:text-slate-200'
                        }`}
                      >
                        Rs. {amt.toLocaleString()}
                      </button>
                    );
                  })}
                </div>
              </div>

              <button
                type="submit"
                className="w-full min-h-[54px] px-6 py-3.5 rounded-xl bg-[#C81E38] hover:bg-[#B41931] active:bg-[#AD1930] active:scale-[0.98] text-white font-semibold text-base flex items-center justify-center gap-2.5 transition-all whitespace-nowrap focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#C81E38]"
              >
                <Volume2 className="w-5 h-5 shrink-0" />
                <span>{direction === 'sent' ? 'Speak Sent' : 'Speak Received'}</span>
              </button>
            </form>
            </div>

            {/* App Updates & Android APK Check Row */}
            <section
              aria-label="App Updates"
              className="bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl px-4 py-3 flex items-center justify-between gap-3"
            >
              <div className="flex items-center gap-2.5 min-w-0">
                <RefreshCw
                  className={`w-4 h-4 shrink-0 ${
                    latestApk.isChecking ? 'animate-spin text-[#C81E38]' : 'text-slate-500 dark:text-slate-400'
                  }`}
                />
                <div className="min-w-0">
                  <p className="text-xs font-semibold text-slate-900 dark:text-white">
                    Mobile App & APK Updates
                  </p>
                  <p className="text-[11px] text-slate-500 dark:text-slate-400 truncate">
                    {latestApk.isChecking
                      ? 'Checking GitHub releases...'
                      : updateReady
                        ? 'Web update ready to apply'
                        : latestApk.status === 'available'
                          ? `Latest APK: ${latestApk.version}`
                          : latestApk.status === 'not_found'
                            ? 'No public GitHub release found yet'
                            : latestApk.status === 'error'
                              ? 'Unable to reach GitHub right now'
                              : 'Check for the newest mobile APK release'}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => {
                  latestApk.recheck();
                  setUpdateDialogOpen(true);
                }}
                className="min-h-[44px] px-3.5 rounded-xl border border-slate-200 dark:border-slate-700 text-xs font-semibold text-slate-700 dark:text-slate-200 whitespace-nowrap shrink-0 active:scale-95 transition-transform focus-visible:outline-2 focus-visible:outline-[#C81E38]"
              >
                {updateReady || latestApk.version !== 'Latest' ? 'Update' : 'Check Update'}
              </button>
            </section>
          </div>
        ) : activeTab === 'history' ? (
          /* Transaction History Screen */
          <div className="flex-1 flex flex-col gap-4">
            {history.length > 0 && (
              <div className="grid grid-cols-2 gap-3">
                <div className="bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl px-4 py-3">
                  <p className="text-[11px] font-medium text-slate-500 dark:text-slate-400">
                    Total Received
                  </p>
                  <p className="text-lg font-bold font-mono-tabular text-emerald-700 dark:text-emerald-400 mt-0.5 truncate">
                    +{formatNPR(totalReceived, {
                      useDevanagari: voiceSettings.language === 'nepali',
                    })}
                  </p>
                </div>
                <div className="bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl px-4 py-3">
                  <p className="text-[11px] font-medium text-slate-500 dark:text-slate-400">
                    Total Sent
                  </p>
                  <p className="text-lg font-bold font-mono-tabular text-[#C81E38] dark:text-rose-400 mt-0.5 truncate">
                    -{formatNPR(totalSent, {
                      useDevanagari: voiceSettings.language === 'nepali',
                    })}
                  </p>
                </div>
              </div>
            )}

            <section
              aria-label="Transaction History"
              className="bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl overflow-hidden flex-1 flex flex-col"
            >
              <div className="px-4 py-4 border-b border-slate-100 dark:border-slate-800 space-y-3">
                <div className="flex items-center justify-between gap-3">
                  <div>
                    <h2 className="text-base font-bold text-slate-900 dark:text-white">
                      Transaction History
                    </h2>
                    <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums mt-0.5">
                      {history.length === 0
                        ? 'No spoken payments yet'
                        : `${filteredHistory.length} of ${history.length} payment${history.length === 1 ? '' : 's'} recorded`}
                    </p>
                  </div>

                  {history.length > 0 && (
                    <button
                      type="button"
                      onClick={() => setConfirmClearOpen(true)}
                      className="min-h-[44px] px-3.5 rounded-xl border border-slate-200 dark:border-slate-700 text-xs font-semibold text-slate-700 dark:text-slate-200 flex items-center gap-1.5 active:scale-95 transition-transform whitespace-nowrap focus-visible:outline-2 focus-visible:outline-[#C81E38]"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                      <span>Clear</span>
                    </button>
                  )}
                </div>

                {history.length > 0 && (
                  <div
                    role="group"
                    aria-label="Filter transactions"
                    className="grid grid-cols-3 p-1 rounded-xl bg-slate-100 dark:bg-slate-800 gap-1"
                  >
                    {(
                      [
                        { id: 'all', label: 'All' },
                        { id: 'received', label: 'Received' },
                        { id: 'sent', label: 'Sent' },
                      ] as Array<{ id: HistoryFilter; label: string }>
                    ).map((tab) => {
                      const active = historyFilter === tab.id;
                      return (
                        <button
                          key={tab.id}
                          type="button"
                          onClick={() => setHistoryFilter(tab.id)}
                          className={`min-h-[36px] px-3 rounded-lg text-xs font-semibold transition-colors whitespace-nowrap focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
                            active
                              ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                              : 'text-slate-600 dark:text-slate-400'
                          }`}
                        >
                          {tab.label}
                        </button>
                      );
                    })}
                  </div>
                )}
              </div>

              {filteredHistory.length === 0 ? (
                <div className="flex-1 p-8 flex flex-col items-center justify-center text-center min-h-[260px]">
                  <p className="text-sm font-semibold text-slate-900 dark:text-white">
                    {history.length === 0
                      ? 'No payments spoken yet'
                      : `No ${historyFilter} payments recorded`}
                  </p>
                  <p className="text-xs text-slate-500 dark:text-slate-400 mt-1 max-w-[260px]">
                    {history.length === 0
                      ? 'Tap Speak below and enter any amount to hear it aloud and save it here.'
                      : 'Select All above to view every spoken payment alert.'}
                  </p>
                  {history.length === 0 && (
                    <button
                      type="button"
                      onClick={() => setActiveTab('speak')}
                      className="mt-4 min-h-[44px] px-5 py-2.5 rounded-xl bg-[#C81E38] text-white text-xs font-semibold"
                    >
                      Speak First Payment
                    </button>
                  )}
                </div>
              ) : (
                <ul className="divide-y divide-slate-100 dark:divide-slate-800/80 flex-1 overflow-y-auto">
                  {filteredHistory.map((item) => {
                    const rowSpeaking = isSpeaking && speakingId === item.id;
                    const isSent = item.direction === 'sent';
                    return (
                      <li
                        key={item.id}
                        className={`px-4 py-3.5 min-h-[64px] flex items-center justify-between gap-3 transition-colors ${
                          rowSpeaking ? 'bg-rose-50/70 dark:bg-rose-950/20' : ''
                        }`}
                      >
                        <div className="min-w-0 flex-1">
                          <div className="flex items-baseline gap-2 flex-wrap">
                            <span
                              className={`text-base font-bold font-mono-tabular ${
                                isSent
                                  ? 'text-[#C81E38] dark:text-rose-400'
                                  : 'text-emerald-700 dark:text-emerald-400'
                              }`}
                            >
                              {isSent ? '-' : '+'}
                              {formatNPR(item.amount, {
                                useDevanagari: voiceSettings.language === 'nepali',
                              })}
                            </span>
                            <span className="text-[11px] text-slate-500 dark:text-slate-400 tabular-nums">
                              {isSent ? 'Sent' : 'Received'} · {item.sourceApp} ·{' '}
                              {formatRelativeTime(item.timestamp)} · {formatClockTime(item.timestamp)}
                            </span>
                          </div>
                          <p className="text-xs text-slate-600 dark:text-slate-300 font-nepali truncate mt-0.5">
                            {voiceSettings.language === 'english'
                              ? item.englishText
                              : item.nepaliText}
                          </p>
                        </div>

                        <button
                          type="button"
                          onClick={() =>
                            playVoiceForAmount(item.amount, item.direction, item.id)
                          }
                          aria-label={`Replay ${formatNPR(item.amount)}`}
                          className={`min-h-[44px] min-w-[44px] rounded-xl border flex items-center justify-center active:scale-95 transition-all shrink-0 focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
                            rowSpeaking
                              ? 'bg-[#C81E38] border-[#C81E38] text-white'
                              : 'bg-white dark:bg-slate-900 border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-300'
                          }`}
                        >
                          <Volume2 className="w-4 h-4" />
                        </button>
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>

            {/* Sponsored Leaderboard Banner on History tab */}
            <AdBanner format="auto" />

            {/* Quiet Privacy & Ad Policy link */}
            <div className="text-center pb-1">
              <button
                type="button"
                onClick={() => setPrivacyOpen(true)}
                className="min-h-[44px] px-3 text-xs font-medium text-slate-500 dark:text-slate-400 hover:underline focus-visible:outline-2 focus-visible:outline-[#C81E38]"
              >
                Privacy Policy & About Payment Speak Nepal
              </button>
            </div>
          </div>
        ) : (
          <KotlinProjectViewer />
        )}
      </main>

      {/* Fixed Bottom Thumb Tab Bar + Developer Credit */}
      <nav
        aria-label="Mobile navigation"
        className="fixed bottom-0 left-0 right-0 max-w-md lg:max-w-5xl mx-auto z-40 bg-white/95 dark:bg-[#111827]/95 backdrop-blur-md border-t border-slate-200 dark:border-slate-800"
      >
        <div className="h-12 grid grid-cols-3 items-center">
          <button
            type="button"
            onClick={() => setActiveTab('speak')}
            className={`h-full flex flex-col items-center justify-center gap-0.5 transition-colors focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
              activeTab === 'speak'
                ? 'text-[#C81E38] dark:text-rose-400'
                : 'text-slate-500 dark:text-slate-400'
            }`}
          >
            <Mic className="w-5 h-5" />
            <span className="text-[11px] font-semibold tracking-tight">Speak</span>
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('history')}
            className={`h-full flex flex-col items-center justify-center gap-0.5 transition-colors focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
              activeTab === 'history'
                ? 'text-[#C81E38] dark:text-rose-400'
                : 'text-slate-500 dark:text-slate-400'
            }`}
          >
            <History className="w-5 h-5" />
            <span className="text-[11px] font-semibold tracking-tight tabular-nums">
              History{history.length > 0 ? ` (${history.length})` : ''}
            </span>
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('kotlin')}
            className={`h-full flex flex-col items-center justify-center gap-0.5 transition-colors focus-visible:outline-2 focus-visible:outline-[#C81E38] ${
              activeTab === 'kotlin'
                ? 'text-[#C81E38] dark:text-rose-400'
                : 'text-slate-500 dark:text-slate-400'
            }`}
          >
            <Code2 className="w-5 h-5" />
            <span className="text-[11px] font-semibold tracking-tight">Kotlin UI</span>
          </button>
        </div>
        <div className="px-3 pb-1.5 text-center text-[10px] font-medium tracking-tight text-slate-500 dark:text-slate-400 leading-none">
          Developed by Connect Nepal
        </div>
      </nav>

      {/* Clear History Confirmation Dialog */}
      {confirmClearOpen && (
        <div
          className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4"
          onClick={() => setConfirmClearOpen(false)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Confirm clear history"
            className="w-full max-w-xs bg-white dark:bg-[#111827] rounded-2xl border border-slate-200 dark:border-slate-800 p-5 space-y-4 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div>
              <h2 className="text-base font-bold text-slate-900 dark:text-white">
                Clear History?
              </h2>
              <p className="text-xs text-slate-600 dark:text-slate-300 mt-1 leading-relaxed">
                Remove all {history.length} recorded spoken payment alerts from this device?
              </p>
            </div>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmClearOpen(false)}
                className="min-h-[44px] px-4 rounded-xl border border-slate-200 dark:border-slate-700 text-xs font-semibold text-slate-700 dark:text-slate-200"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={handleClearHistory}
                className="min-h-[44px] px-4 rounded-xl bg-[#C81E38] text-white text-xs font-semibold"
              >
                Clear All
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Privacy Policy & Ad Disclosure Bottom Sheet */}
      {privacyOpen && (
        <div
          className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-end justify-center"
          onClick={() => setPrivacyOpen(false)}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Privacy Policy and About"
            className="w-full max-w-md bg-white dark:bg-[#111827] rounded-t-3xl border-t border-slate-200 dark:border-slate-800 p-6 space-y-4"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900 dark:text-white">
                Privacy & About
              </h2>
              <button
                type="button"
                onClick={() => setPrivacyOpen(false)}
                aria-label="Close privacy policy"
                className="min-h-[44px] min-w-[44px] -mr-2 rounded-xl flex items-center justify-center text-slate-500"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="text-xs text-slate-600 dark:text-slate-300 space-y-2.5 leading-relaxed">
              <p>
                <strong>Payment Speak Nepal</strong> announces NPR payment amounts aloud in Nepali and English using your browser’s built-in speech engine.
              </p>
              <p>
                <strong>Local Data:</strong> Spoken payment history and appearance preferences are stored locally on your device (`localStorage`) and are never uploaded to external servers.
              </p>
              <p>
                <strong>Advertising:</strong> Third-party advertising partners may use cookies or scripts to display banner ads. You can manage ad preferences in your browser or device settings.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setPrivacyOpen(false)}
              className="w-full min-h-[46px] rounded-xl bg-slate-900 dark:bg-white text-white dark:text-slate-900 text-xs font-semibold"
            >
              Close
            </button>
          </div>
        </div>
      )}

      {/* App Update Dialog (shown when app opens if an update is available) */}
      {updateDialogOpen && (
        <div
          className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4"
          onClick={dismissUpdateDialog}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="App update available"
            className="w-full max-w-xs bg-white dark:bg-[#111827] rounded-2xl border border-slate-200 dark:border-slate-800 p-5 space-y-4 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-2">
              <div>
                <h2 className="text-base font-bold text-slate-900 dark:text-white">
                  {updateReady
                    ? 'Update Available'
                    : latestApk.version !== 'Latest'
                      ? `Update Available (${latestApk.version})`
                      : 'App Updates'}
                </h2>
                <p className="text-xs text-slate-600 dark:text-slate-300 mt-1 leading-relaxed">
                  {updateReady
                    ? 'A newer version of Payment Speak Nepal is ready to apply.'
                    : latestApk.isChecking
                      ? 'Checking GitHub releases for the latest Android APK...'
                      : latestApk.version !== 'Latest'
                        ? 'A newer Android APK release is ready with automatic received & sent payment announcements.'
                        : latestApk.status === 'not_found'
                          ? 'No public APK release was found on GitHub yet. Make sure nsinternet/Payment-Speaker-Nepal is Public and Sync / Push to GitHub has finished.'
                          : 'Tap Check Again after syncing to GitHub or open Releases to view Android builds.'}
                </p>
              </div>
              <button
                type="button"
                onClick={dismissUpdateDialog}
                aria-label="Dismiss update"
                className="min-h-[36px] min-w-[36px] -mr-1 -mt-1 rounded-lg flex items-center justify-center text-slate-400"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={latestApk.recheck}
                disabled={latestApk.isChecking}
                className="min-h-[42px] px-3.5 rounded-xl border border-slate-200 dark:border-slate-700 text-xs font-semibold text-slate-700 dark:text-slate-200 disabled:opacity-50"
              >
                {latestApk.isChecking ? 'Checking...' : 'Check Again'}
              </button>
              {updateReady ? (
                <button
                  type="button"
                  onClick={() => {
                    dismissUpdateDialog();
                    applyUpdate();
                  }}
                  className="min-h-[42px] px-4 rounded-xl bg-[#C81E38] text-white text-xs font-semibold flex items-center justify-center"
                >
                  <span>Update App</span>
                </button>
              ) : (
                <a
                  href={latestApk.downloadUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  onClick={dismissUpdateDialog}
                  className="min-h-[42px] px-4 rounded-xl bg-[#C81E38] text-white text-xs font-semibold flex items-center justify-center"
                >
                  <span>{latestApk.version !== 'Latest' ? 'Update App' : 'Releases'}</span>
                </a>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
