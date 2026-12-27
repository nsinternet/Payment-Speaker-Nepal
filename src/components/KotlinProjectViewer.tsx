import React, { useState } from 'react';
import { Check, Copy, Download, FileCode2 } from 'lucide-react';

import mainActivityKt from '../../app/src/main/java/np/com/paymentspeak/MainActivity.kt?raw';
import speakScreenKt from '../../app/src/main/java/np/com/paymentspeak/ui/screens/SpeakScreen.kt?raw';
import historyScreenKt from '../../app/src/main/java/np/com/paymentspeak/ui/screens/HistoryScreen.kt?raw';
import speakViewModelKt from '../../app/src/main/java/np/com/paymentspeak/ui/SpeakViewModel.kt?raw';
import nepaliWordsKt from '../../app/src/main/java/np/com/paymentspeak/util/NepaliNumberWords.kt?raw';
import updateCheckerKt from '../../app/src/main/java/np/com/paymentspeak/util/AppUpdateChecker.kt?raw';
import speechEngineKt from '../../app/src/main/java/np/com/paymentspeak/audio/PaymentSpeechEngine.kt?raw';
import listenerKt from '../../app/src/main/java/np/com/paymentspeak/service/PaymentNotificationListener.kt?raw';
import adMobBannerKt from '../../app/src/main/java/np/com/paymentspeak/ui/components/AdMobBanner.kt?raw';
import fullScreenAdKt from '../../app/src/main/java/np/com/paymentspeak/ui/components/FullScreenAdOverlay.kt?raw';
import themeKt from '../../app/src/main/java/np/com/paymentspeak/ui/theme/Theme.kt?raw';
import modelsKt from '../../app/src/main/java/np/com/paymentspeak/model/PaymentModels.kt?raw';
import manifestXml from '../../app/src/main/AndroidManifest.xml?raw';
import appGradleKts from '../../app/build.gradle.kts?raw';

interface AndroidSourceFile {
  id: string;
  label: string;
  path: string;
  content: string;
}

const ANDROID_FILES: AndroidSourceFile[] = [
  {
    id: 'main',
    label: 'MainActivity.kt',
    path: 'app/src/main/java/np/com/paymentspeak/MainActivity.kt',
    content: mainActivityKt,
  },
  {
    id: 'speak',
    label: 'SpeakScreen.kt',
    path: 'app/src/main/java/np/com/paymentspeak/ui/screens/SpeakScreen.kt',
    content: speakScreenKt,
  },
  {
    id: 'history',
    label: 'HistoryScreen.kt',
    path: 'app/src/main/java/np/com/paymentspeak/ui/screens/HistoryScreen.kt',
    content: historyScreenKt,
  },
  {
    id: 'vm',
    label: 'SpeakViewModel.kt',
    path: 'app/src/main/java/np/com/paymentspeak/ui/SpeakViewModel.kt',
    content: speakViewModelKt,
  },
  {
    id: 'update',
    label: 'AppUpdateChecker.kt',
    path: 'app/src/main/java/np/com/paymentspeak/util/AppUpdateChecker.kt',
    content: updateCheckerKt,
  },
  {
    id: 'engine',
    label: 'PaymentSpeechEngine.kt',
    path: 'app/src/main/java/np/com/paymentspeak/audio/PaymentSpeechEngine.kt',
    content: speechEngineKt,
  },
  {
    id: 'listener',
    label: 'PaymentNotificationListener.kt',
    path: 'app/src/main/java/np/com/paymentspeak/service/PaymentNotificationListener.kt',
    content: listenerKt,
  },
  {
    id: 'nepali',
    label: 'NepaliNumberWords.kt',
    path: 'app/src/main/java/np/com/paymentspeak/util/NepaliNumberWords.kt',
    content: nepaliWordsKt,
  },
  {
    id: 'admob',
    label: 'AdMobBanner.kt',
    path: 'app/src/main/java/np/com/paymentspeak/ui/components/AdMobBanner.kt',
    content: adMobBannerKt,
  },
  {
    id: 'fullscreenad',
    label: 'FullScreenAdOverlay.kt',
    path: 'app/src/main/java/np/com/paymentspeak/ui/components/FullScreenAdOverlay.kt',
    content: fullScreenAdKt,
  },
  {
    id: 'theme',
    label: 'Theme.kt',
    path: 'app/src/main/java/np/com/paymentspeak/ui/theme/Theme.kt',
    content: themeKt,
  },
  {
    id: 'models',
    label: 'PaymentModels.kt',
    path: 'app/src/main/java/np/com/paymentspeak/model/PaymentModels.kt',
    content: modelsKt,
  },
  {
    id: 'manifest',
    label: 'AndroidManifest.xml',
    path: 'app/src/main/AndroidManifest.xml',
    content: manifestXml,
  },
  {
    id: 'gradle',
    label: 'app/build.gradle.kts',
    path: 'app/build.gradle.kts',
    content: appGradleKts,
  },
];

export const KotlinProjectViewer: React.FC = () => {
  const [selectedId, setSelectedId] = useState<string>('main');
  const [copied, setCopied] = useState(false);

  const activeFile = ANDROID_FILES.find((f) => f.id === selectedId) ?? ANDROID_FILES[0];

  const handleCopy = () => {
    navigator.clipboard?.writeText(activeFile.content).catch(() => {});
    setCopied(true);
    window.setTimeout(() => setCopied(false), 1800);
  };

  return (
    <section
      aria-label="Android Studio Kotlin and Compose UI Source"
      className="bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 rounded-2xl overflow-hidden flex-1 flex flex-col"
    >
      <div className="px-4 py-3.5 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between gap-3">
        <div className="min-w-0">
          <h2 className="text-sm font-bold text-slate-900 dark:text-white flex items-center gap-1.5">
            <FileCode2 className="w-4 h-4 text-[#C81E38] shrink-0" />
            <span>Android Studio Kotlin & Compose</span>
          </h2>
          <p className="text-[11px] font-mono-tabular text-slate-500 dark:text-slate-400 truncate mt-0.5">
            {activeFile.path}
          </p>
        </div>

        <div className="flex items-center gap-1.5 shrink-0">
          <a
            href="https://github.com/nsinternet/Payment-Speaker-Nepal/releases/latest"
            target="_blank"
            rel="noopener noreferrer"
            className="min-h-[44px] px-3 rounded-xl bg-[#C81E38] text-white text-xs font-semibold flex items-center gap-1.5 active:scale-95 transition-transform whitespace-nowrap"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Get APK</span>
          </a>

          <button
            type="button"
            onClick={handleCopy}
            className="min-h-[44px] px-3 rounded-xl border border-slate-200 dark:border-slate-700 text-xs font-semibold text-slate-700 dark:text-slate-200 flex items-center gap-1.5 active:scale-95 transition-transform whitespace-nowrap"
          >
            {copied ? (
              <>
                <Check className="w-3.5 h-3.5 text-emerald-600" />
                <span>Copied</span>
              </>
            ) : (
              <>
                <Copy className="w-3.5 h-3.5" />
                <span>Copy</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Scrollable Kotlin File Picker */}
      <div className="px-3 py-2 border-b border-slate-100 dark:border-slate-800 flex items-center gap-1.5 overflow-x-auto bg-slate-50/70 dark:bg-slate-900/40">
        {ANDROID_FILES.map((file) => {
          const active = file.id === activeFile.id;
          return (
            <button
              key={file.id}
              type="button"
              onClick={() => setSelectedId(file.id)}
              className={`min-h-[40px] px-3 py-1.5 rounded-lg text-[11px] font-semibold font-mono-tabular transition-colors whitespace-nowrap shrink-0 ${
                active
                  ? 'bg-[#C81E38] text-white'
                  : 'bg-white dark:bg-slate-800 text-slate-600 dark:text-slate-300 border border-slate-200 dark:border-slate-700'
              }`}
            >
              {file.label}
            </button>
          );
        })}
      </div>

      {/* Code Viewer */}
      <pre className="flex-1 p-4 text-[11px] leading-relaxed font-mono-tabular text-slate-800 dark:text-slate-200 bg-slate-50 dark:bg-[#0B0F17] overflow-auto max-h-[540px]">
        <code>{activeFile.content}</code>
      </pre>
    </section>
  );
};
