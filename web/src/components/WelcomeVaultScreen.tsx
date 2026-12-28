import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ArrowRight,
  Delete,
  Lock,
  ShieldCheck,
  Sparkles,
  Sun,
  Moon,
  Unlock,
  Calendar,
  Clock,
} from 'lucide-react';
import { useTheme } from '../context/ThemeContext';

interface WelcomeVaultScreenProps {
  pinEnabled: boolean;
  unlocked: boolean;
  periodLabel?: string;
  pendingCount?: number;
  onVerifyPin: (pin: string) => Promise<boolean>;
  onUnlockSuccess: () => void;
}

function getTurkishGreeting(): string {
  const hour = new Date().getHours();
  if (hour >= 5 && hour < 12) return 'Günaydın';
  if (hour >= 12 && hour < 18) return 'İyi Günler';
  if (hour >= 18 && hour < 23) return 'İyi Akşamlar';
  return 'İyi Geceler';
}

export function WelcomeVaultScreen({
  pinEnabled,
  unlocked,
  periodLabel,
  pendingCount,
  onVerifyPin,
  onUnlockSuccess,
}: WelcomeVaultScreenProps) {
  const { isDark, toggleTheme } = useTheme();
  const [pin, setPin] = useState('');
  const [shaking, setShaking] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [verifying, setVerifying] = useState(false);
  const [exiting, setExiting] = useState(false);

  const needsPin = pinEnabled && !unlocked;
  const greeting = useMemo(() => getTurkishGreeting(), []);

  const triggerUnlockTransition = useCallback(() => {
    setExiting(true);
    setTimeout(() => {
      onUnlockSuccess();
    }, 340);
  }, [onUnlockSuccess]);

  const submitPin = useCallback(
    async (candidate: string) => {
      if (!needsPin) {
        triggerUnlockTransition();
        return;
      }
      if (candidate.length < 4) {
        setShaking(true);
        setErrorMsg('Lütfen en az 4 haneli PIN kodunuzu girin.');
        setTimeout(() => setShaking(false), 450);
        return;
      }
      setVerifying(true);
      setErrorMsg('');
      try {
        const ok = await onVerifyPin(candidate);
        if (ok) {
          triggerUnlockTransition();
        } else {
          setPin('');
          setShaking(true);
          setErrorMsg('Hatalı PIN kodu, lütfen tekrar deneyin.');
          setTimeout(() => setShaking(false), 450);
        }
      } catch {
        setPin('');
        setShaking(true);
        setErrorMsg('Doğrulama sırasında bir hata oluştu.');
        setTimeout(() => setShaking(false), 450);
      } finally {
        setVerifying(false);
      }
    },
    [needsPin, onVerifyPin, triggerUnlockTransition]
  );

  const handleDigit = useCallback(
    (d: string) => {
      if (verifying || exiting) return;
      setErrorMsg('');
      setPin((prev) => {
        if (prev.length >= 6) return prev;
        return prev + d;
      });
    },
    [verifying, exiting]
  );

  const handleBackspace = useCallback(() => {
    if (verifying || exiting) return;
    setErrorMsg('');
    setPin((prev) => prev.slice(0, -1));
  }, [verifying, exiting]);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (exiting) return;
      if (/^[0-9]$/.test(e.key) && needsPin) {
        e.preventDefault();
        handleDigit(e.key);
      } else if (e.key === 'Backspace' && needsPin) {
        e.preventDefault();
        handleBackspace();
      } else if (e.key === 'Enter') {
        e.preventDefault();
        if (needsPin) {
          submitPin(pin);
        } else {
          triggerUnlockTransition();
        }
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [exiting, needsPin, pin, handleDigit, handleBackspace, submitPin, triggerUnlockTransition]);

  const statusPeriod = periodLabel ? `${periodLabel} Dönemi` : 'Kasım 2026 Dönemi';
  const statusPending =
    typeof pendingCount === 'number'
      ? `${pendingCount} Bekleyen Fatura`
      : 'AES-256 Şifreli Kasa';

  return (
    <div
      className={`fixed inset-0 z-50 flex items-center justify-center p-4 overflow-y-auto transition-all duration-300 ${
        exiting ? 'opacity-0 scale-[1.02] pointer-events-none' : 'opacity-100 scale-100'
      }`}
      style={{
        backgroundImage: isDark
          ? 'linear-gradient(135deg, #060913 0%, #0F172A 52%, #091E2C 100%)'
          : 'linear-gradient(135deg, #EFF6FF 0%, #F8FAFC 52%, #F0FDFA 100%)',
      }}
    >
      {/* Animated Floating Ambient Aurora Orbs */}
      <div
        className={`pointer-events-none fixed -top-24 -left-24 w-[460px] h-[460px] rounded-full blur-[90px] animate-orb-slow ${
          isDark ? 'bg-sky-500/20' : 'bg-blue-400/25'
        }`}
      />
      <div
        className={`pointer-events-none fixed -bottom-24 -right-20 w-[500px] h-[500px] rounded-full blur-[100px] animate-orb-reverse ${
          isDark ? 'bg-emerald-500/15' : 'bg-teal-400/25'
        }`}
      />
      <div
        className={`pointer-events-none fixed top-1/3 right-1/4 w-[300px] h-[300px] rounded-full blur-[85px] animate-orb-slow ${
          isDark ? 'bg-indigo-500/15' : 'bg-cyan-300/25'
        }`}
      />

      {/* Top-right Theme Switcher */}
      <div className="fixed top-5 right-5 z-20 flex items-center gap-2">
        <button
          onClick={(e) => toggleTheme(e)}
          title={isDark ? 'Açık Temaya Geç' : 'Koyu Temaya Geç'}
          className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-full border text-xs font-semibold backdrop-blur-xl transition-all ${
            isDark
              ? 'bg-slate-900/70 border-white/10 text-amber-300 hover:bg-slate-800/80'
              : 'bg-white/85 border-slate-200 text-blue-700 hover:bg-white shadow-sm'
          }`}
        >
          {isDark ? <Sun size={14} /> : <Moon size={14} />}
          <span>{isDark ? 'Obsidian Cockpit' : 'Crystal Alabaster'}</span>
        </button>
      </div>

      {/* Centerpiece Frosted Welcome & Vault Card */}
      <div
        className={`relative z-10 w-full max-w-[440px] rounded-3xl border p-7 sm:p-8 backdrop-blur-2xl transition-all duration-300 ${
          shaking ? 'animate-shake' : ''
        } ${
          isDark
            ? 'bg-slate-900/65 border-white/15 text-slate-50 shadow-[0_28px_80px_-20px_rgba(0,0,0,0.85)]'
            : 'bg-white/85 border-white/90 text-slate-900 shadow-[0_24px_70px_-18px_rgba(37,99,235,0.18)]'
        }`}
      >
        {/* Top Specular Edge */}
        <div
          className={`pointer-events-none absolute inset-x-8 top-0 h-px bg-gradient-to-r from-transparent ${
            isDark ? 'via-white/30' : 'via-white'
          } to-transparent`}
        />

        {/* Glowing Emblem */}
        <div className="flex flex-col items-center text-center">
          <div className="relative mb-4">
            <div className="absolute -inset-2 rounded-3xl bg-gradient-to-tr from-blue-600 via-cyan-400 to-emerald-400 opacity-35 blur-lg animate-pulse" />
            <div className="relative w-16 h-16 rounded-2xl bg-gradient-to-br from-slate-900 via-blue-700 to-cyan-500 flex items-center justify-center shadow-xl border border-white/25">
              <span className="font-display font-extrabold text-white text-2xl tracking-tight">
                M₺
              </span>
              <span className="absolute -bottom-1 -right-1 w-4 h-4 rounded-full bg-emerald-400 border-2 border-slate-950 flex items-center justify-center">
                {needsPin ? <Lock size={9} className="text-slate-950" /> : <Sparkles size={9} className="text-slate-950" />}
              </span>
            </div>
          </div>

          <span className="text-[11px] font-bold uppercase tracking-[0.18em] text-sky-500">
            Monetra Vault • v8.0 Hyper-Visual OS
          </span>
          <h1 className="font-display text-2xl sm:text-[26px] font-extrabold tracking-tight mt-1">
            {greeting}
          </h1>
          <p className={`text-[13px] font-medium mt-0.5 ${isDark ? 'text-slate-300' : 'text-slate-600'}`}>
            Hoş Geldiniz • Kişisel Finans Komuta Merkezi
          </p>

          {/* Live Status Pills */}
          <div className="flex flex-wrap items-center justify-center gap-2 mt-4">
            <span
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full border text-[11px] font-semibold ${
                isDark
                  ? 'bg-sky-500/10 border-sky-400/25 text-sky-300'
                  : 'bg-blue-50 border-blue-200 text-blue-700'
              }`}
            >
              <Calendar size={11} />
              <span>{statusPeriod}</span>
            </span>

            <span
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full border text-[11px] font-semibold ${
                isDark
                  ? 'bg-amber-500/10 border-amber-400/25 text-amber-300'
                  : 'bg-amber-50 border-amber-200 text-amber-700'
              }`}
            >
              <Clock size={11} />
              <span>{statusPending}</span>
            </span>

            <span
              className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full border text-[11px] font-semibold ${
                isDark
                  ? 'bg-emerald-500/10 border-emerald-400/25 text-emerald-300'
                  : 'bg-emerald-50 border-emerald-200 text-emerald-700'
              }`}
            >
              <span className="relative flex h-2 w-2">
                <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75" />
                <span className="relative inline-flex rounded-full h-2 w-2 bg-emerald-500" />
              </span>
              <span>Hibrit Motor Aktif</span>
            </span>
          </div>
        </div>

        {/* Interactive PIN Pad or Unlocked Quick Entry */}
        <div className="mt-6">
          {needsPin ? (
            <div className="space-y-4">
              {/* Dot Indicators */}
              <div className="flex flex-col items-center gap-2">
                <div className="flex items-center gap-3">
                  {[0, 1, 2, 3, 4, 5].map((idx) => {
                    const filled = idx < pin.length;
                    return (
                      <span
                        key={idx}
                        className={`w-3.5 h-3.5 rounded-full border transition-all duration-150 ${
                          filled
                            ? 'bg-sky-400 border-sky-300 scale-110 shadow-[0_0_12px_rgba(56,189,248,0.6)]'
                            : isDark
                            ? 'bg-slate-950/60 border-white/20'
                            : 'bg-slate-100 border-slate-300'
                        }`}
                      />
                    );
                  })}
                </div>
                <span className={`text-[11px] font-medium ${isDark ? 'text-slate-400' : 'text-slate-500'}`}>
                  4–6 haneli kasa PIN kodunuzu tuşlayın
                </span>
              </div>

              {errorMsg && (
                <div className="text-center text-xs font-semibold text-rose-400 bg-rose-500/10 border border-rose-500/25 rounded-xl py-1.5 px-3">
                  {errorMsg}
                </div>
              )}

              {/* 3x4 Interactive PIN Keypad */}
              <div className="grid grid-cols-3 gap-2.5">
                {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map((d) => (
                  <button
                    key={d}
                    type="button"
                    onClick={() => handleDigit(d)}
                    className={`h-12 rounded-2xl border font-display text-lg font-bold tabular-nums transition-all active:scale-95 ${
                      isDark
                        ? 'bg-slate-950/55 border-white/10 text-slate-100 hover:bg-white/10 hover:border-sky-400/35'
                        : 'bg-white/90 border-slate-200 text-slate-800 hover:bg-slate-50 shadow-sm'
                    }`}
                  >
                    {d}
                  </button>
                ))}
                <button
                  type="button"
                  onClick={() => {
                    setPin('');
                    setErrorMsg('');
                  }}
                  className={`h-12 rounded-2xl border text-xs font-semibold transition-all active:scale-95 ${
                    isDark
                      ? 'bg-slate-950/40 border-white/10 text-slate-400 hover:text-slate-200 hover:bg-white/5'
                      : 'bg-slate-100/80 border-slate-200 text-slate-600 hover:bg-slate-200/70'
                  }`}
                >
                  Temizle
                </button>
                <button
                  type="button"
                  onClick={() => handleDigit('0')}
                  className={`h-12 rounded-2xl border font-display text-lg font-bold tabular-nums transition-all active:scale-95 ${
                    isDark
                      ? 'bg-slate-950/55 border-white/10 text-slate-100 hover:bg-white/10 hover:border-sky-400/35'
                      : 'bg-white/90 border-slate-200 text-slate-800 hover:bg-slate-50 shadow-sm'
                  }`}
                >
                  0
                </button>
                <button
                  type="button"
                  onClick={handleBackspace}
                  title="Sil"
                  className={`h-12 rounded-2xl border flex items-center justify-center transition-all active:scale-95 ${
                    isDark
                      ? 'bg-slate-950/40 border-white/10 text-slate-300 hover:bg-white/10'
                      : 'bg-slate-100/80 border-slate-200 text-slate-700 hover:bg-slate-200/70'
                  }`}
                >
                  <Delete size={18} />
                </button>
              </div>

              <button
                type="button"
                disabled={verifying || pin.length < 4}
                onClick={() => submitPin(pin)}
                className="w-full py-3 rounded-2xl font-semibold text-sm text-white bg-gradient-to-r from-blue-600 via-sky-500 to-cyan-500 hover:from-blue-500 hover:to-cyan-400 shadow-lg shadow-sky-500/25 disabled:opacity-45 transition-all flex items-center justify-center gap-2"
              >
                <Unlock size={16} />
                <span>{verifying ? 'Kasa Açılıyor...' : 'Kasayı Aç'}</span>
              </button>
            </div>
          ) : (
            <div className="space-y-4">
              <div
                className={`p-3.5 rounded-2xl border flex items-center gap-3 ${
                  isDark
                    ? 'bg-emerald-500/10 border-emerald-400/25 text-emerald-200'
                    : 'bg-emerald-50 border-emerald-200 text-emerald-800'
                }`}
              >
                <ShieldCheck size={20} className="text-emerald-500 shrink-0" />
                <div className="text-xs leading-relaxed">
                  {pinEnabled
                    ? 'Oturum doğrulandı. Kişisel finans komuta merkezinize doğrudan devam edebilirsiniz.'
                    : 'Kasa PIN kilidi ayarlı değil. Tüm grafik ve nakit akışı analizlerinize tek tıkla giriş yapabilirsiniz.'}
                </div>
              </div>

              {/* Optional Mini PIN Display Preview & Primary Quick-Entry CTA */}
              <button
                type="button"
                onClick={triggerUnlockTransition}
                className="w-full py-3.5 rounded-2xl font-semibold text-sm text-white bg-gradient-to-r from-blue-600 via-sky-500 to-cyan-500 hover:from-blue-500 hover:to-cyan-400 shadow-xl shadow-sky-500/30 transition-all active:scale-[0.99] flex items-center justify-center gap-2"
              >
                <Unlock size={16} />
                <span>Kilitsiz Hızlı Giriş</span>
                <ArrowRight size={16} />
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
