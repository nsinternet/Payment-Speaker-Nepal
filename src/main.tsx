import {createRoot} from 'react-dom/client';
import {registerSW} from 'virtual:pwa-register';
import App from './App.tsx';
import './index.css';

const updateSW = registerSW({
  immediate: true,
  onNeedRefresh() {
    window.dispatchEvent(new CustomEvent('psn:pwa-update-ready'));
  },
});

window.addEventListener('psn:apply-pwa-update', () => {
  updateSW(true);
});

createRoot(document.getElementById('root')!).render(<App />);
