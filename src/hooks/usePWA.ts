import { useEffect, useState } from 'react';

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
}

export function useLatestApkRelease() {
  const [release, setRelease] = useState<LatestApkRelease>({
    version: 'Latest',
    downloadUrl: 'https://github.com/nsinternet/Payment-Speaker-Nepal/releases/latest',
  });

  useEffect(() => {
    let active = true;
    fetch('https://api.github.com/repos/nsinternet/Payment-Speaker-Nepal/releases/latest')
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (!active || !data) return;
        const tag = typeof data.tag_name === 'string' ? data.tag_name : 'Latest';
        let apkUrl =
          typeof data.html_url === 'string'
            ? data.html_url
            : 'https://github.com/nsinternet/Payment-Speaker-Nepal/releases/latest';
        if (Array.isArray(data.assets)) {
          const releaseAsset = data.assets.find(
            (a: { name?: string; browser_download_url?: string }) =>
              typeof a?.name === 'string' && a.name.endsWith('-release.apk')
          );
          if (releaseAsset?.browser_download_url) {
            apkUrl = releaseAsset.browser_download_url;
          }
        }
        setRelease({ version: tag, downloadUrl: apkUrl });
      })
      .catch(() => {});

    return () => {
      active = false;
    };
  }, []);

  return release;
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
