import React, { useEffect, useMemo, useRef, useState } from 'react';
import type { User } from 'firebase/auth';
import {
  AlertCircle,
  ExternalLink,
  KeyRound,
  Lock,
  LogOut,
  ShieldCheck,
  Smartphone,
} from 'lucide-react';
import { signInWithGooglePopup, signOutUser, verifyTotpWithServer } from '../firebase';
import { isValidAppCodeFormat, normalizeAppCode } from '../lib/format';
import { VadePlanLogo } from './AppIcon';

interface LoginGateProps {
  user: User | null;
  initialAppCode: string;
  lockoutReason?: string | null;
  onVerified: (appCode: string) => void;
}

export function LoginGate({
  user,
  initialAppCode,
  lockoutReason,
  onVerified,
}: LoginGateProps) {
  const [appCode, setAppCode] = useState(initialAppCode);
  const [digits, setDigits] = useState<string[]>(['', '', '', '', '', '']);
  const [authError, setAuthError] = useState<string | null>(null);
  const [showStandaloneLink, setShowStandaloneLink] = useState(false);
  const [isSigningIn, setIsSigningIn] = useState(false);
  const [isVerifying, setIsVerifying] = useState(false);
  const [lockedUntilMs, setLockedUntilMs] = useState<number>(0);
  const [nowMs, setNowMs] = useState(() => Date.now());
  const inputRefs = useRef<(HTMLInputElement | null)[]>([]);

  const isInIframe = useMemo(() => {
    try {
      return window.self !== window.top;
    } catch {
      return true;
    }
  }, []);

  const standaloneUrl = useMemo(() => {
    const clean = normalizeAppCode(appCode);
    if (isValidAppCodeFormat(clean)) {
      return `${window.location.origin}/v/${clean}`;
    }
    return window.location.href;
  }, [appCode]);

  useEffect(() => {
    if (initialAppCode && !appCode) {
      setAppCode(initialAppCode);
    }
  }, [initialAppCode, appCode]);

  useEffect(() => {
    const timer = window.setInterval(() => setNowMs(Date.now()), 500);
    return () => window.clearInterval(timer);
  }, []);

  const remainingSec = 30 - (Math.floor(nowMs / 1000) % 30);
  const ringRatio = remainingSec / 30;
  const ringCirc = 2 * Math.PI * 14;
  const lockSecondsLeft = Math.max(0, Math.ceil((lockedUntilMs - nowMs) / 1000));
  const isLocked = lockSecondsLeft > 0;

  async function handleGoogleSignIn() {
    setAuthError(null);
    setIsSigningIn(true);
    try {
      await signInWithGooglePopup();
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code ?? '';
      if (
        code === 'auth/popup-blocked' ||
        code === 'auth/cancelled-popup-request' ||
        code === 'auth/unauthorized-domain' ||
        code === 'auth/operation-not-supported-in-this-environment'
      ) {
        setShowStandaloneLink(true);
      }
      if (code === 'auth/popup-closed-by-user') {
        setAuthError('Giriş penceresi kapatıldı. Tekrar deneyin.');
      } else if (code === 'auth/popup-blocked') {
        setAuthError('Tarayıcı açılır pencereyi engelledi. Aşağıdaki bağlantıyla yeni sekmede açın.');
      } else if (code === 'auth/unauthorized-domain') {
        setAuthError('Bu adres için açılır pencere girişi kullanılamıyor. Tarayıcıda açıp deneyin.');
      } else {
        setAuthError('Google ile giriş tamamlanamadı. Lütfen tekrar deneyin.');
      }
    } finally {
      setIsSigningIn(false);
    }
  }

  function handleDigitChange(idx: number, raw: string) {
    const cleaned = raw.replace(/\D/g, '');
    if (!cleaned) {
      const next = [...digits];
      next[idx] = '';
      setDigits(next);
      return;
    }
    if (cleaned.length > 1) {
      const next = [...digits];
      for (let i = 0; i < cleaned.length && idx + i < 6; i++) {
        next[idx + i] = cleaned[i];
      }
      setDigits(next);
      const focusIdx = Math.min(5, idx + cleaned.length);
      inputRefs.current[focusIdx]?.focus();
      return;
    }
    const next = [...digits];
    next[idx] = cleaned[0];
    setDigits(next);
    if (idx < 5) {
      inputRefs.current[idx + 1]?.focus();
    }
  }

  function handleDigitKeyDown(idx: number, e: React.KeyboardEvent<HTMLInputElement>) {
    if (e.key === 'Backspace' && !digits[idx] && idx > 0) {
      inputRefs.current[idx - 1]?.focus();
    } else if (e.key === 'ArrowLeft' && idx > 0) {
      inputRefs.current[idx - 1]?.focus();
    } else if (e.key === 'ArrowRight' && idx < 5) {
      inputRefs.current[idx + 1]?.focus();
    }
  }

  function handleOtpPaste(e: React.ClipboardEvent<HTMLInputElement>) {
    const text = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6);
    if (!text) return;
    e.preventDefault();
    const next = ['', '', '', '', '', ''];
    for (let i = 0; i < text.length; i++) {
      next[i] = text[i];
    }
    setDigits(next);
    inputRefs.current[Math.min(5, text.length)]?.focus();
  }

  async function handleVerifySubmit(e: React.FormEvent) {
    e.preventDefault();
    if (isLocked) return;
    setAuthError(null);
    const cleanAppCode = normalizeAppCode(appCode);
    const otpCode = digits.join('');

    if (!isValidAppCodeFormat(cleanAppCode)) {
      setAuthError('Lütfen geçerli bir Uygulama Kodu girin (örn. VP-XXXX-XXXX).');
      return;
    }
    if (!/^\d{6}$/.test(otpCode)) {
      setAuthError('Android uygulamasındaki 6 haneli AUTH kodunu eksiksiz girin.');
      return;
    }

    setIsVerifying(true);
    try {
      const res = await verifyTotpWithServer(cleanAppCode, otpCode);
      if (!res.ok) {
        if (res.status === 429 && res.lockedUntilMs) {
          setLockedUntilMs(res.lockedUntilMs);
          setAuthError('Çok fazla hatalı deneme yapıldı. Geçici olarak kilitlendi.');
        } else if (res.status === 403) {
          setAuthError(res.error || 'Bu uygulama başka bir Google hesabına bağlı.');
        } else {
          setAuthError(res.error || '6 haneli kod doğrulanamadı.');
        }
        setDigits(['', '', '', '', '', '']);
        inputRefs.current[0]?.focus();
        return;
      }
      onVerified(res.appCode ?? cleanAppCode);
    } catch {
      setAuthError('Doğrulama servisine ulaşılamadı. Bağlantınızı kontrol edip tekrar deneyin.');
    } finally {
      setIsVerifying(false);
    }
  }

  const formatCountdown = (sec: number) => {
    const m = Math.floor(sec / 60);
    const s = sec % 60;
    return `${m}:${String(s).padStart(2, '0')}`;
  };

  return (
    <main className="login-page">
      <div className="login-card">
        <div className="login-hero-band">
          <VadePlanLogo size={48} />
          <div>
            <h1 style={{ margin: 0, fontSize: '1.35rem', fontWeight: 800, letterSpacing: '-0.02em' }}>
              VadePlan
            </h1>
            <p style={{ margin: '2px 0 0', fontSize: '0.84rem', color: 'var(--on-surface-variant)' }}>
              Kişisel finans &amp; canlı senkronizasyon paneli
            </p>
          </div>
        </div>

        <div className="login-steps">
          <div className={`login-step-pill ${user ? 'done' : 'active'}`}>
            1. Google Girişi
          </div>
          <div className={`login-step-pill ${user ? 'active' : ''}`}>
            2. AUTH Doğrulama
          </div>
        </div>

        {lockoutReason ? (
          <div className="alert-box alert-warn" role="status">
            <Lock size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>{lockoutReason}</span>
          </div>
        ) : null}

        {authError ? (
          <div className="alert-box alert-error" role="alert">
            <AlertCircle size={18} style={{ flexShrink: 0, marginTop: 1 }} />
            <span>
              {authError}
              {isLocked ? ` (${formatCountdown(lockSecondsLeft)} sonra tekrar deneyin)` : ''}
            </span>
          </div>
        ) : null}

        {!user ? (
          <div className="stack">
            <p style={{ margin: 0, fontSize: '0.9rem', lineHeight: 1.5, color: 'var(--on-surface-variant)' }}>
              Android uygulamanızdaki borç, gelir, varlık ve sigorta kayıtlarınıza güvenle erişmek
              için önce Google hesabınızla giriş yapın.
            </p>

            {isValidAppCodeFormat(appCode) ? (
              <div className="alert-box alert-info">
                <Smartphone size={18} style={{ flexShrink: 0, marginTop: 1 }} />
                <span>
                  Eşleştirilecek uygulama kodu algılandı:{' '}
                  <strong className="mono">{normalizeAppCode(appCode)}</strong>
                </span>
              </div>
            ) : null}

            <button
              type="button"
              className="btn btn-primary"
              style={{ width: '100%', padding: '13px 18px', fontSize: '0.96rem' }}
              onClick={handleGoogleSignIn}
              disabled={isSigningIn}
            >
              {isSigningIn ? (
                <>
                  <span className="spinner" style={{ width: 18, height: 18, borderWidth: 2 }} />
                  Giriş yapılıyor...
                </>
              ) : (
                <>
                  <ShieldCheck size={19} />
                  Google ile Giriş Yap
                </>
              )}
            </button>

            {(isInIframe || showStandaloneLink) ? (
              <a
                href={standaloneUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="btn btn-outline"
                style={{ width: '100%', textDecoration: 'none' }}
              >
                <ExternalLink size={17} />
                Tarayıcıda Aç ve Giriş Yap
              </a>
            ) : null}
          </div>
        ) : (
          <form className="stack" onSubmit={handleVerifySubmit}>
            <div className="row-between card-subtle" style={{ padding: '10px 12px' }}>
              <div style={{ minWidth: 0 }}>
                <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)', fontWeight: 600 }}>
                  Giriş yapılan hesap
                </div>
                <div
                  style={{
                    fontSize: '0.86rem',
                    fontWeight: 700,
                    overflow: 'hidden',
                    textOverflow: 'ellipsis',
                    whiteSpace: 'nowrap',
                  }}
                >
                  {user.email || user.displayName || 'Google Hesabı'}
                </div>
              </div>
              <button
                type="button"
                className="btn btn-tonal btn-sm"
                onClick={() => void signOutUser()}
              >
                <LogOut size={14} />
                Değiştir
              </button>
            </div>

            <div className="field">
              <label htmlFor="appCodeInput">Uygulama Kodu</label>
              <input
                id="appCodeInput"
                className="input mono"
                type="text"
                placeholder="VP-XXXX-XXXX"
                value={appCode}
                onChange={(e) => setAppCode(normalizeAppCode(e.target.value))}
                autoComplete="off"
                spellCheck={false}
                maxLength={12}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="otp-0">6 Haneli AUTH Kodu</label>
              <div className="otp-row">
                {digits.map((d, i) => (
                  <input
                    key={i}
                    id={`otp-${i}`}
                    ref={(el) => {
                      inputRefs.current[i] = el;
                    }}
                    type="text"
                    inputMode="numeric"
                    pattern="[0-9]*"
                    maxLength={6}
                    autoComplete={i === 0 ? 'one-time-code' : 'off'}
                    aria-label={`AUTH kodu ${i + 1}. hane`}
                    className="otp-box"
                    value={d}
                    onChange={(e) => handleDigitChange(i, e.target.value)}
                    onKeyDown={(e) => handleDigitKeyDown(i, e)}
                    onPaste={handleOtpPaste}
                    disabled={isLocked}
                  />
                ))}
              </div>
            </div>

            <div className="totp-ring-row">
              <svg width="36" height="36" viewBox="0 0 36 36" aria-hidden="true" style={{ flexShrink: 0 }}>
                <circle
                  cx="18"
                  cy="18"
                  r="14"
                  fill="none"
                  stroke="var(--outline-variant)"
                  strokeWidth="3.5"
                />
                <circle
                  cx="18"
                  cy="18"
                  r="14"
                  fill="none"
                  stroke={remainingSec <= 5 ? 'var(--overdue)' : 'var(--primary)'}
                  strokeWidth="3.5"
                  strokeLinecap="round"
                  strokeDasharray={ringCirc}
                  strokeDashoffset={ringCirc * (1 - ringRatio)}
                  transform="rotate(-90 18 18)"
                  style={{ transition: 'stroke-dashoffset 0.4s linear, stroke 0.2s ease' }}
                />
                <text
                  x="18"
                  y="22"
                  textAnchor="middle"
                  fontSize="10"
                  fontWeight="700"
                  fill="var(--on-surface)"
                  className="mono"
                >
                  {remainingSec}
                </text>
              </svg>
              <div style={{ fontSize: '0.78rem', color: 'var(--on-surface-variant)', lineHeight: 1.4 }}>
                Android &rarr; <strong>Ayarlar &rarr; Web Erişimi &amp; AUTH Kodu</strong> ekranındaki
                kodu girin. Kod her <strong>30 saniyede</strong> otomatik yenilenir.
              </div>
            </div>

            <button
              type="submit"
              className="btn btn-primary"
              style={{ width: '100%', padding: '13px 18px', fontSize: '0.96rem' }}
              disabled={isVerifying || isLocked}
            >
              {isVerifying ? (
                <>
                  <span className="spinner" style={{ width: 18, height: 18, borderWidth: 2 }} />
                  Doğrulanıyor...
                </>
              ) : isLocked ? (
                <>
                  <Lock size={18} />
                  Kilitli ({formatCountdown(lockSecondsLeft)})
                </>
              ) : (
                <>
                  <KeyRound size={18} />
                  Doğrula ve Giriş Yap
                </>
              )}
            </button>
          </form>
        )}

        <div
          style={{
            marginTop: 18,
            paddingTop: 12,
            borderTop: '1px solid var(--outline-variant)',
            textAlign: 'center',
            fontSize: '0.76rem',
            color: 'var(--on-surface-variant)',
          }}
        >
          <a href="/privacy" style={{ color: 'var(--primary)', textDecoration: 'none', fontWeight: 600 }}>
            Gizlilik Politikası
          </a>
          <span style={{ margin: '0 8px' }}>·</span>
          <a href="/terms" style={{ color: 'var(--primary)', textDecoration: 'none', fontWeight: 600 }}>
            Kullanım Koşulları
          </a>
        </div>
      </div>
    </main>
  );
}
