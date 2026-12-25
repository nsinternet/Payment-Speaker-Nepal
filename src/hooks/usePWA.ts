import { useCallback, useEffect, useState } from 'react';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

export function usePWAInstall() {
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [isInstalled, setIsInstalled] = useState(false);
  const [isIOS, setIsIOS] = useState(false);

  useEffect(() => {
    const isStandalone =
      window.matchMedia('(display-mode: standalone)').matches ||
      (window.navigator as unknown as { standalone?: boolean }).standalone === true;
    setIsInstalled(isStandalone);

    const ua = window.navigator.userAgent.toLowerCase();
    setIsIOS(/iphone|ipad|ipod/.test(ua));

    const handleBeforeInstallPrompt = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };

    const handleAppInstalled = () => {
      setIsInstalled(true);
      setDeferredPrompt(null);
    };

    window.addEventListener('beforeinstallprompt', handleBeforeInstallPrompt);
    window.addEventListener('appinstalled', handleAppInstalled);

    return () => {
      window.removeEventListener('beforeinstallprompt', handleBeforeInstallPrompt);
      window.removeEventListener('appinstalled', handleAppInstalled);
    };
  }, []);

  const install = async () => {
    if (!deferredPrompt) return false;
    await deferredPrompt.prompt();
    const { outcome } = await deferredPrompt.userChoice;
    if (outcome === 'accepted') {
      setIsInstalled(true);
      setDeferredPrompt(null);
      return true;
    }
    return false;
  };

  return {
    isInstallable: !!deferredPrompt,
    isInstalled,
    isIOS,
    install,
  };
}

export function useOnlineStatus() {
  const [isOnline, setIsOnline] = useState(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  useEffect(() => {
    const handleOnline = () => setIsOnline(true);
    const handleOffline = () => setIsOnline(false);

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);

    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  return isOnline;
}

export interface LatestApkRelease {
  version: string;
  downloadUrl: string;
  status: 'idle' | 'available' | 'not_found' | 'error';
  isChecking: boolean;
  recheck: () => void;
}

const FALLBACK_RELEASE_URL =
  'https://github.com/nsinternet/Payment-Speaker-Nepal/releases/latest';

function isTrustedGithubUrl(rawUrl: unknown): rawUrl is string {
  if (typeof rawUrl !== 'string') return false;
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol !== 'https:') return false;
    const host = parsed.hostname.toLowerCase();
    return (
      host === 'github.com' ||
      host.endsWith('.github.com') ||
      host.endsWith('.githubusercontent.com')
    );
  } catch {
    return false;
  }
}

export function useLatestApkRelease(): LatestApkRelease {
  const [release, setRelease] = useState<{
    version: string;
    downloadUrl: string;
    status: 'idle' | 'available' | 'not_found' | 'error';
    isChecking: boolean;
  }>({
    version: 'Latest',
    downloadUrl: FALLBACK_RELEASE_URL,
    status: 'idle',
    isChecking: false,
  });

  const checkNow = useCallback(() => {
    setRelease((prev) => ({ ...prev, isChecking: true }));
    fetch('https://api.github.com/repos/nsinternet/Payment-Speaker-Nepal/releases/latest', {
      cache: 'no-store',
    })
      .then(async (res) => {
        if (res.status === 404) {
          setRelease({
            version: 'Latest',
            downloadUrl: FALLBACK_RELEASE_URL,
            status: 'not_found',
            isChecking: false,
          });
          return;
        }
        if (!res.ok) {
          setRelease((prev) => ({ ...prev, status: 'error', isChecking: false }));
          return;
        }
        const data = await res.json();
        const tag =
          typeof data?.tag_name === 'string' && data.tag_name.trim().length <= 32
            ? data.tag_name.trim()
            : 'Latest';
        let apkUrl = isTrustedGithubUrl(data?.html_url)
          ? data.html_url
          : FALLBACK_RELEASE_URL;
        if (Array.isArray(data?.assets)) {
          const releaseAsset = data.assets.find(
            (a: { name?: string; browser_download_url?: string }) =>
              typeof a?.name === 'string' &&
              a.name.endsWith('-release.apk') &&
              isTrustedGithubUrl(a.browser_download_url)
          );
          if (
            releaseAsset?.browser_download_url &&
            isTrustedGithubUrl(releaseAsset.browser_download_url)
          ) {
            apkUrl = releaseAsset.browser_download_url;
          }
        }
        setRelease({
          version: tag,
          downloadUrl: apkUrl,
          status: tag !== 'Latest' ? 'available' : 'not_found',
          isChecking: false,
        });
      })
      .catch(() => {
        setRelease((prev) => ({ ...prev, status: 'error', isChecking: false }));
      });
  }, []);

  useEffect(() => {
    checkNow();
    const onVisible = () => {
      if (document.visibilityState === 'visible') checkNow();
    };
    document.addEventListener('visibilitychange', onVisible);

    return () => {
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [checkNow]);

  return {
    ...release,
    recheck: checkNow,
  };
}

export function usePWAUpdate() {
  const [updateReady, setUpdateReady] = useState(false);

  useEffect(() => {
    const handler = () => setUpdateReady(true);
    window.addEventListener('psn:pwa-update-ready', handler);
    return () => window.removeEventListener('psn:pwa-update-ready', handler);
  }, []);

  const applyUpdate = () => {
    window.dispatchEvent(new CustomEvent('psn:apply-pwa-update'));
  };

  return { updateReady, applyUpdate };
}
