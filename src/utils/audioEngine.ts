import { ChimeProfile, VoiceSettings } from '../types';
import { BuiltAnnouncement } from './nepaliFormatter';

let sharedAudioCtx: AudioContext | null = null;
let speechSessionId = 0;

function getAudioContext(): AudioContext | null {
  if (typeof window === 'undefined') return null;
  const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
  if (!AudioCtx) return null;
  if (!sharedAudioCtx) {
    sharedAudioCtx = new AudioCtx();
  }
  if (sharedAudioCtx.state === 'suspended') {
    sharedAudioCtx.resume().catch(() => {});
  }
  return sharedAudioCtx;
}

/**
 * Plays a synthesized crisp merchant payment chime using Web Audio API.
 * Resolves once the chime finishes so the spoken announcement follows cleanly.
 */
export function playPaymentChime(profile: ChimeProfile, volume = 0.85): Promise<void> {
  if (profile === 'silent' || volume <= 0.01) {
    return Promise.resolve();
  }

  const ctx = getAudioContext();
  if (!ctx) return Promise.resolve();

  const now = ctx.currentTime;
  const masterGain = ctx.createGain();
  masterGain.gain.setValueAtTime(Math.min(1, Math.max(0.05, volume)) * 0.35, now);
  masterGain.connect(ctx.destination);

  const scheduleTone = (
    freq: number,
    startOffset: number,
    duration: number,
    type: OscillatorType = 'sine',
    peak = 1
  ) => {
    const osc = ctx.createOscillator();
    const env = ctx.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, now + startOffset);
    env.gain.setValueAtTime(0.0001, now + startOffset);
    env.gain.exponentialRampToValueAtTime(peak, now + startOffset + 0.018);
    env.gain.exponentialRampToValueAtTime(0.0001, now + startOffset + duration);
    osc.connect(env);
    env.connect(masterGain);
    osc.start(now + startOffset);
    osc.stop(now + startOffset + duration + 0.03);
  };

  let totalMs = 460;

  if (profile === 'classic') {
    // Classic bright two-note Nepali QR confirmation chime (C6 -> G6)
    scheduleTone(1046.5, 0, 0.24, 'sine', 0.9);
    scheduleTone(2093.0, 0, 0.14, 'triangle', 0.22);
    scheduleTone(1567.98, 0.14, 0.38, 'sine', 1.0);
    scheduleTone(3135.96, 0.14, 0.22, 'triangle', 0.18);
    totalMs = 500;
  } else if (profile === 'bell') {
    // Warm resonant Himalayan brass bell harmonic
    scheduleTone(659.25, 0, 0.65, 'sine', 0.85);
    scheduleTone(1318.5, 0, 0.48, 'sine', 0.4);
    scheduleTone(1975.5, 0.01, 0.32, 'triangle', 0.18);
    totalMs = 620;
  } else if (profile === 'digital') {
    // Crisp 3-step ascending terminal confirmation beep
    scheduleTone(880, 0, 0.11, 'triangle', 0.7);
    scheduleTone(1174.66, 0.1, 0.11, 'triangle', 0.8);
    scheduleTone(1760, 0.2, 0.24, 'sine', 0.95);
    totalMs = 440;
  }

  return new Promise((resolve) => {
    window.setTimeout(resolve, totalMs);
  });
}

export function getAvailableVoices(): SpeechSynthesisVoice[] {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
    return [];
  }
  return window.speechSynthesis.getVoices();
}

function selectVoiceForNepali(
  voices: SpeechSynthesisVoice[],
  preferredURI?: string
): { voice: SpeechSynthesisVoice | null; supportsDevanagari: boolean } {
  if (preferredURI) {
    const manual = voices.find((v) => v.voiceURI === preferredURI);
    if (manual) {
      const lang = manual.lang.toLowerCase();
      return {
        voice: manual,
        supportsDevanagari: lang.startsWith('ne') || lang.startsWith('hi') || lang.startsWith('mr'),
      };
    }
  }

  const nepali = voices.find((v) => v.lang.toLowerCase().startsWith('ne'));
  if (nepali) return { voice: nepali, supportsDevanagari: true };

  // Hindi TTS voices read Devanagari script (रुपैयाँ पाँच सय प्राप्त भयो) remarkably naturally
  const hindi = voices.find((v) => v.lang.toLowerCase().startsWith('hi'));
  if (hindi) return { voice: hindi, supportsDevanagari: true };

  // Fallback to Indian English for clear phonetic Nepali pronunciation
  const indianEn = voices.find((v) => v.lang.toLowerCase() === 'en-in');
  if (indianEn) return { voice: indianEn, supportsDevanagari: false };

  const anyEn = voices.find((v) => v.lang.toLowerCase().startsWith('en'));
  return { voice: anyEn ?? voices[0] ?? null, supportsDevanagari: false };
}

function selectVoiceForEnglish(
  voices: SpeechSynthesisVoice[],
  preferredURI?: string
): SpeechSynthesisVoice | null {
  if (preferredURI) {
    const manual = voices.find((v) => v.voiceURI === preferredURI && v.lang.toLowerCase().startsWith('en'));
    if (manual) return manual;
  }
  return (
    voices.find((v) => v.lang.toLowerCase() === 'en-in') ??
    voices.find((v) => v.lang.toLowerCase() === 'en-gb') ??
    voices.find((v) => v.lang.toLowerCase().startsWith('en')) ??
    voices[0] ??
    null
  );
}

export function preloadSpeechVoices(): void {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  window.speechSynthesis.getVoices();
}

if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
  window.speechSynthesis.getVoices();
  window.speechSynthesis.addEventListener?.('voiceschanged', () => {
    window.speechSynthesis.getVoices();
  });
}

export function stopSpeaking(): void {
  speechSessionId += 1;
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel();
  }
}

export function announcePaymentVoice(
  script: BuiltAnnouncement,
  settings: VoiceSettings,
  callbacks?: {
    onStart?: () => void;
    onEnd?: () => void;
  }
): Promise<void> {
  const session = ++speechSessionId;
  callbacks?.onStart?.();
  if (
    typeof window !== 'undefined' &&
    'speechSynthesis' in window &&
    (window.speechSynthesis.speaking || window.speechSynthesis.pending)
  ) {
    window.speechSynthesis.cancel();
  }

  const triggerSpeech = (): Promise<void> => {
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
      setTimeout(() => callbacks?.onEnd?.(), 1600);
      return Promise.resolve();
    }

    const voices = window.speechSynthesis.getVoices();
    const utterances: SpeechSynthesisUtterance[] = [];

    if (settings.language === 'nepali' || settings.language === 'bilingual') {
      const { voice, supportsDevanagari } = selectVoiceForNepali(voices, settings.preferredVoiceURI);
      const text = supportsDevanagari ? script.speakNepaliDevanagari : script.speakNepaliPhonetic;
      const utt = new SpeechSynthesisUtterance(text);
      if (voice) {
        utt.voice = voice;
        utt.lang = voice.lang;
      } else {
        utt.lang = supportsDevanagari ? 'ne-NP' : 'en-IN';
      }
      utt.volume = Math.min(1, Math.max(0.1, settings.volume));
      utt.rate = settings.rate;
      utt.pitch = 1.02;
      utterances.push(utt);
    }

    if (settings.language === 'english' || settings.language === 'bilingual') {
      const enVoice = selectVoiceForEnglish(voices, settings.preferredVoiceURI);
      const utt = new SpeechSynthesisUtterance(script.speakEnglish);
      if (enVoice) {
        utt.voice = enVoice;
        utt.lang = enVoice.lang;
      } else {
        utt.lang = 'en-IN';
      }
      utt.volume = Math.min(1, Math.max(0.1, settings.volume));
      utt.rate = settings.rate;
      utt.pitch = 1.0;
      utterances.push(utt);
    }

    if (utterances.length === 0) {
      callbacks?.onEnd?.();
      return Promise.resolve();
    }

    return new Promise((resolve) => {
      let settled = false;
      const finish = () => {
        if (settled) return;
        settled = true;
        callbacks?.onEnd?.();
        resolve();
      };

      const safetyTimeout = setTimeout(finish, 9500);

      const lastUtterance = utterances[utterances.length - 1];
      lastUtterance.onend = () => {
        clearTimeout(safetyTimeout);
        finish();
      };
      lastUtterance.onerror = () => {
        clearTimeout(safetyTimeout);
        finish();
      };

      utterances.forEach((u) => {
        window.speechSynthesis.speak(u);
      });
      if (window.speechSynthesis.paused) {
        window.speechSynthesis.resume();
      }
    });
  };

  if (settings.chime === 'silent' || settings.volume <= 0.01) {
    return triggerSpeech();
  }

  return playPaymentChime(settings.chime, settings.volume)
    .catch(() => {})
    .then(() => {
      if (session !== speechSessionId) {
        return;
      }
      return triggerSpeech();
    });
}
