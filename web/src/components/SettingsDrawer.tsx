import { Eye, EyeOff, LogOut, Palette, Smartphone } from 'lucide-react';
import {
  DENSITY_SPACING,
  FONT_SCALE_META,
  PALETTE_LIST,
  THEME_MODE_LABELS,
} from '../theme';
import type {
  AppPreferencesDoc,
  AppThemeMode,
  FontScaleOption,
  PrivacyMaskStyle,
  UiDensity,
} from '../types';
import { ModalDialog } from './AppIcon';

interface SettingsDrawerProps {
  open: boolean;
  onClose: () => void;
  prefs: AppPreferencesDoc;
  onUpdatePrefs: (next: AppPreferencesDoc) => void;
  appCode: string;
  userEmail: string;
  onLogout: () => void;
}

const THEME_MODES: AppThemeMode[] = ['SYSTEM', 'LIGHT', 'DARK', 'AMOLED'];
const DENSITIES: UiDensity[] = ['COMPACT', 'STANDARD', 'SPACIOUS'];
const FONT_SCALES: FontScaleOption[] = ['SMALL', 'STANDARD', 'LARGE', 'EXTRA_LARGE'];
const MASK_STYLES: { id: PrivacyMaskStyle; label: string; preview: string }[] = [
  { id: 'DOTS', label: 'Noktalı', preview: '•••• ₺' },
  { id: 'ASTERISKS', label: 'Yıldızlı', preview: '*** ₺' },
  { id: 'LABEL', label: 'Gizli Etiket', preview: 'Gizli' },
];

export function SettingsDrawer({
  open,
  onClose,
  prefs,
  onUpdatePrefs,
  appCode,
  userEmail,
  onLogout,
}: SettingsDrawerProps) {
  const update = (patch: Partial<AppPreferencesDoc>) =>
    onUpdatePrefs({ ...prefs, ...patch });

  return (
    <ModalDialog
      open={open}
      onClose={onClose}
      title="Kişiselleştirme &amp; Ayarlar"
      variant="drawer"
      footer={
        <button
          type="button"
          className="btn btn-danger"
          style={{ width: '100%' }}
          onClick={onLogout}
        >
          <LogOut size={17} />
          Çıkış Yap
        </button>
      }
    >
      <div className="card-subtle stack" style={{ gap: 6 }}>
        <div className="row-between">
          <span className="chip chip-primary">
            <Smartphone size={13} />
            <span className="mono">{appCode || 'VP-XXXX-XXXX'}</span>
          </span>
          <span className="sync-badge">
            <span className="sync-dot" />
            Eşitleniyor
          </span>
        </div>
        {userEmail ? (
          <div style={{ fontSize: '0.78rem', color: 'var(--on-surface-variant)' }}>
            Hesap: <strong style={{ color: 'var(--on-surface)' }}>{userEmail}</strong>
          </div>
        ) : null}
      </div>

      <section className="stack" style={{ gap: 8 }}>
        <div className="row-wrap" style={{ fontSize: '0.84rem', fontWeight: 700 }}>
          <Palette size={16} />
          Renk Paleti
        </div>
        <div className="palette-grid">
          {PALETTE_LIST.map((p) => {
            const active = prefs.accentPalette === p.id;
            return (
              <button
                key={p.id}
                type="button"
                className={`palette-card ${active ? 'active' : ''}`}
                onClick={() => update({ accentPalette: p.id })}
              >
                <span
                  className="palette-swatch"
                  style={{
                    background: `linear-gradient(135deg, ${p.swatchPrimary} 0%, ${p.swatchSecondary} 100%)`,
                  }}
                />
                <span style={{ minWidth: 0 }}>
                  <span
                    style={{
                      display: 'block',
                      fontWeight: 700,
                      fontSize: '0.78rem',
                      lineHeight: 1.2,
                    }}
                  >
                    {p.title}
                  </span>
                  <span
                    style={{
                      display: 'block',
                      fontSize: '0.68rem',
                      opacity: 0.78,
                      marginTop: 2,
                    }}
                  >
                    {p.subtitle}
                  </span>
                </span>
              </button>
            );
          })}
        </div>
      </section>

      <section className="stack" style={{ gap: 8 }}>
        <div style={{ fontSize: '0.84rem', fontWeight: 700 }}>Tema Modu</div>
        <div className="filter-pills">
          {THEME_MODES.map((m) => (
            <button
              key={m}
              type="button"
              className={`filter-pill ${prefs.themeMode === m ? 'active' : ''}`}
              onClick={() => update({ themeMode: m })}
            >
              {THEME_MODE_LABELS[m]}
            </button>
          ))}
        </div>
      </section>

      <section className="stack" style={{ gap: 8 }}>
        <div style={{ fontSize: '0.84rem', fontWeight: 700 }}>Görünüm Yoğunluğu</div>
        <div className="filter-pills">
          {DENSITIES.map((d) => (
            <button
              key={d}
              type="button"
              className={`filter-pill ${prefs.uiDensity === d ? 'active' : ''}`}
              onClick={() => update({ uiDensity: d })}
            >
              {DENSITY_SPACING[d].label}
            </button>
          ))}
        </div>
      </section>

      <section className="stack" style={{ gap: 8 }}>
        <div style={{ fontSize: '0.84rem', fontWeight: 700 }}>Yazı Boyutu</div>
        <div className="filter-pills">
          {FONT_SCALES.map((s) => (
            <button
              key={s}
              type="button"
              className={`filter-pill mono ${prefs.fontScale === s ? 'active' : ''}`}
              onClick={() => update({ fontScale: s })}
            >
              {FONT_SCALE_META[s].label}
            </button>
          ))}
        </div>
      </section>

      <section className="stack" style={{ gap: 8 }}>
        <div style={{ fontSize: '0.84rem', fontWeight: 700 }}>Tutar &amp; Gizlilik</div>

        <label className="switch-row">
          <div>
            <div style={{ fontWeight: 600, fontSize: '0.86rem' }}>Kuruşları Göster</div>
            <div style={{ fontSize: '0.73rem', color: 'var(--on-surface-variant)' }}>
              Tutarların ondalık kısmını göster
            </div>
          </div>
          <input
            type="checkbox"
            checked={prefs.showDecimals}
            onChange={(e) => update({ showDecimals: e.target.checked })}
          />
        </label>

        <label className="switch-row">
          <div>
            <div className="row-wrap" style={{ fontWeight: 600, fontSize: '0.86rem', gap: 6 }}>
              {prefs.privacyMode ? <EyeOff size={15} /> : <Eye size={15} />}
              Gizlilik Modu
            </div>
            <div style={{ fontSize: '0.73rem', color: 'var(--on-surface-variant)' }}>
              Ekrandaki tüm tutarları maskele
            </div>
          </div>
          <input
            type="checkbox"
            checked={prefs.privacyMode}
            onChange={(e) => update({ privacyMode: e.target.checked })}
          />
        </label>

        <div className="filter-pills">
          {MASK_STYLES.map((ms) => (
            <button
              key={ms.id}
              type="button"
              className={`filter-pill ${prefs.privacyMaskStyle === ms.id ? 'active' : ''}`}
              onClick={() => update({ privacyMaskStyle: ms.id })}
            >
              {ms.label} ({ms.preview})
            </button>
          ))}
        </div>
      </section>

      <section className="stack" style={{ gap: 8 }}>
        <div style={{ fontSize: '0.84rem', fontWeight: 700 }}>Görünür Modüller</div>

        <label className="switch-row">
          <span style={{ fontWeight: 600, fontSize: '0.86rem' }}>Kişiler (Alacak / Verecek)</span>
          <input
            type="checkbox"
            checked={prefs.moduleVisibility.showPersonalLedger}
            onChange={(e) =>
              update({
                moduleVisibility: {
                  ...prefs.moduleVisibility,
                  showPersonalLedger: e.target.checked,
                },
              })
            }
          />
        </label>

        <label className="switch-row">
          <span style={{ fontWeight: 600, fontSize: '0.86rem' }}>Birikim &amp; Varlıklar</span>
          <input
            type="checkbox"
            checked={prefs.moduleVisibility.showSavingsAssets}
            onChange={(e) =>
              update({
                moduleVisibility: {
                  ...prefs.moduleVisibility,
                  showSavingsAssets: e.target.checked,
                },
              })
            }
          />
        </label>

        <label className="switch-row">
          <span style={{ fontWeight: 600, fontSize: '0.86rem' }}>Sigorta &amp; Yıllık Giderler</span>
          <input
            type="checkbox"
            checked={prefs.moduleVisibility.showAnnualExpenses}
            onChange={(e) =>
              update({
                moduleVisibility: {
                  ...prefs.moduleVisibility,
                  showAnnualExpenses: e.target.checked,
                },
              })
            }
          />
        </label>
      </section>
    </ModalDialog>
  );
}
