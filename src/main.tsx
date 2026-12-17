import {createRoot} from 'react-dom/client';
import {registerSW} from 'virtual:pwa-register';
import App from './App.tsx';
import './index.css';

const updateSW = registerSW({
  immediate: true,
  onNeedRefresh() {
    window.dispatchEvent(new CustomEvent('psn:pwa-update-ready'));
  },
  onRegisteredSW(_swUrl, registration) {
    if (!registration) return;
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'visible') {
        registration.update().catch(() => {});
      }
    });
    window.setInterval(() => {
      registration.update().catch(() => {});
    }, 5 * 60 * 1000);
  },
});

window.addEventListener('psn:apply-pwa-update', () => {
  updateSW(true);
});

createRoot(document.getElementById('root')!).render(<App />);
