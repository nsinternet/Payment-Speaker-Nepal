import React, { useEffect, useRef } from 'react';

declare global {
  interface Window {
    adsbygoogle?: Array<Record<string, unknown>>;
  }
}

interface AdBannerProps {
  slot?: string;
  format?: 'auto' | 'horizontal' | 'rectangle';
  className?: string;
}

function isValidAdSenseClient(clientId?: string): clientId is string {
  if (!clientId) return false;
  return /^ca-pub-\d{10,20}$/.test(clientId.trim());
}

function isValidAdSenseSlot(slotId?: string): slotId is string {
  if (!slotId) return false;
  return /^\d{6,16}$/.test(slotId.trim()) && slotId.trim() !== '1234567890';
}

export const AdBanner: React.FC<AdBannerProps> = ({
  slot,
  format = 'auto',
  className = '',
}) => {
  const pushedRef = useRef(false);
  const clientId = import.meta.env.VITE_ADSENSE_CLIENT as string | undefined;
  const slotId = (slot ?? (import.meta.env.VITE_ADSENSE_SLOT as string | undefined))?.trim();

  const ready = isValidAdSenseClient(clientId) && isValidAdSenseSlot(slotId);

  useEffect(() => {
    if (!ready || !clientId) return;

    const existingScript = document.querySelector<HTMLScriptElement>(
      'script[data-psn-adsense="true"]'
    );

    if (!existingScript) {
      const script = document.createElement('script');
      script.async = true;
      script.crossOrigin = 'anonymous';
      script.dataset.psnAdsense = 'true';
      script.src = `https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client=${encodeURIComponent(clientId.trim())}`;
      document.head.appendChild(script);
    }

    if (!pushedRef.current) {
      pushedRef.current = true;
      try {
        window.adsbygoogle = window.adsbygoogle || [];
        window.adsbygoogle.push({});
      } catch {
        // AdSense script not yet initialized or blocked by browser extension
      }
    }
  }, [ready, clientId]);

  if (!ready || !clientId || !slotId) {
    return null;
  }

  return (
    <aside
      aria-label="Advertisement"
      className={`w-full rounded-2xl bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 px-3 py-2.5 overflow-hidden ${className}`}
    >
      <p className="text-[10px] font-medium text-slate-400 dark:text-slate-500 text-center mb-1.5">
        Advertisement
      </p>
      <ins
        className="adsbygoogle block w-full min-h-[60px]"
        data-ad-client={clientId.trim()}
        data-ad-slot={slotId}
        data-ad-format={format}
        data-full-width-responsive="true"
      />
    </aside>
  );
};
