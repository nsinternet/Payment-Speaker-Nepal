import React, { useEffect, useState } from 'react';
import { X } from 'lucide-react';
import { AdBanner } from './AdBanner';

interface AdInterstitialProps {
  open: boolean;
  durationSeconds?: number;
  onClose: () => void;
}

export const AdInterstitial: React.FC<AdInterstitialProps> = ({
  open,
  durationSeconds = 15,
  onClose,
}) => {
  const [remaining, setRemaining] = useState<number>(durationSeconds);
  const [isOffline, setIsOffline] = useState<boolean>(
    typeof navigator !== 'undefined' ? !navigator.onLine : false
  );

  useEffect(() => {
    const updateNet = () => setIsOffline(!navigator.onLine);
    window.addEventListener('online', updateNet);
    window.addEventListener('offline', updateNet);
    return () => {
      window.removeEventListener('online', updateNet);
      window.removeEventListener('offline', updateNet);
    };
  }, []);

  useEffect(() => {
    if (!open) return;
    setRemaining(durationSeconds);

    const timer = window.setInterval(() => {
      setRemaining((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);

    return () => window.clearInterval(timer);
  }, [open, durationSeconds]);

  useEffect(() => {
    if (open && remaining <= 0) {
      onClose();
    }
  }, [open, remaining, onClose]);

  if (!open) return null;

  const progressPct = Math.min(
    100,
    Math.max(0, ((durationSeconds - remaining) / durationSeconds) * 100)
  );

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Sponsored advertisement"
      className="fixed inset-0 z-50 bg-[#0B0F17] text-white flex flex-col justify-between"
    >
      <div>
        <div className="w-full h-1 bg-slate-800 overflow-hidden">
          <div
            className="h-full bg-[#C81E38] transition-[width] duration-1000 ease-linear"
            style={{ width: `${progressPct}%` }}
          />
        </div>

        <div className="px-4 py-3 flex items-center justify-between gap-3">
          <div>
            <p className="text-sm font-bold text-white leading-tight">Sponsored</p>
            <p className="text-[11px] text-slate-400">Payment Speak Nepal</p>
          </div>

          {isOffline || remaining <= 0 ? (
            <button
              type="button"
              onClick={onClose}
              className="min-h-[44px] px-4 rounded-xl bg-[#C81E38] text-white text-xs font-semibold flex items-center gap-1.5 active:scale-95 transition-transform"
            >
              <X className="w-4 h-4" />
              <span>Continue</span>
            </button>
          ) : (
            <div className="px-3 py-2 rounded-xl bg-slate-800 border border-slate-700 text-xs font-semibold font-mono-tabular text-white">
              Ad · {remaining}s
            </div>
          )}
        </div>
      </div>

      <div className="flex-1 flex items-center justify-center px-4">
        <div className="w-full max-w-lg rounded-2xl bg-[#111827] border border-slate-800 p-4 space-y-4">
          {isOffline ? (
            <p className="text-center text-xs text-slate-300 py-6">
              Ad unavailable while offline. Tap Continue to open the app.
            </p>
          ) : (
            <>
              <AdBanner format="horizontal" />
              <AdBanner format="horizontal" />
            </>
          )}
        </div>
      </div>

      <p className="px-4 py-5 text-center text-xs text-slate-400 font-mono-tabular">
        {remaining > 0
          ? `Opening Payment Speak Nepal in ${remaining}s...`
          : 'Continuing to Payment Speak Nepal...'}
      </p>
    </div>
  );
};
