import { useMemo, useState } from 'react';
import { Pencil, Plus, Sliders, Target, Trash2 } from 'lucide-react';
import {
  formatCurrency,
  formatCurrencyByCode,
  formatDateShort,
  simulatePayoff,
} from '../lib/format';
import {
  GOAL_CURRENCY_META,
  PAYOFF_STRATEGY_META,
  type AppPreferencesDoc,
  type DebtPayload,
  type FinancialRecordDoc,
  type GoalPayload,
  type PayoffStrategy,
} from '../types';

interface GoalsTabProps {
  prefs: AppPreferencesDoc;
  goals: FinancialRecordDoc<GoalPayload>[];
  debts: FinancialRecordDoc<DebtPayload>[];
  onAddGoal: () => void;
  onEditGoal: (goal: FinancialRecordDoc<GoalPayload>) => void;
  onDeleteGoal: (goal: FinancialRecordDoc<GoalPayload>) => void;
  onContributeGoal: (goal: FinancialRecordDoc<GoalPayload>, extraAmount: number) => void;
}

export function GoalsTab({
  prefs,
  goals,
  debts,
  onAddGoal,
  onEditGoal,
  onDeleteGoal,
  onContributeGoal,
}: GoalsTabProps) {
  const [strategy, setStrategy] = useState<PayoffStrategy>('AVALANCHE');
  const [extraMonthly, setExtraMonthly] = useState<number>(5000);
  const [contribAmounts, setContribAmounts] = useState<Record<string, string>>({});

  const fmt = (val: number) =>
    formatCurrency(val, {
      showDecimals: prefs.showDecimals,
      privacyMode: prefs.privacyMode,
      maskStyle: prefs.privacyMaskStyle,
    });

  const activeGoals = goals.filter((g) => !g.deleted);

  const simulation = useMemo(
    () => simulatePayoff(debts, extraMonthly, strategy),
    [debts, extraMonthly, strategy],
  );

  const maxSlider = Math.max(25000, Math.round(simulation.totalRemainingDebt * 0.25 / 500) * 500);

  return (
    <div className="stack" style={{ gap: 'var(--section-gap)' }}>
      {/* Savings Goals */}
      <section className="card stack">
        <div className="section-header">
          <div>
            <h2 className="section-title">
              <Target size={19} style={{ color: 'var(--primary)' }} />
              Birikim Hedefleri
            </h2>
            <p className="section-subtitle">
              Acil durum fonu, tatil, ev veya araç hedeflerinizin ilerleyişi
            </p>
          </div>
          <button type="button" className="btn btn-primary btn-sm" onClick={onAddGoal}>
            <Plus size={15} />
            Hedef Ekle
          </button>
        </div>

        {activeGoals.length === 0 ? (
          <div className="empty-state" style={{ padding: '24px 12px' }}>
            <Target size={30} />
            <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>Henüz hedef eklenmedi</div>
            <div style={{ fontSize: '0.84rem' }}>
              Düzenli katkı ekleyerek hedeflerinize ulaşma hızınızı takip edin.
            </div>
          </div>
        ) : (
          <div className="grid-2">
            {activeGoals.map((doc) => {
              const g = doc.payload;
              const pct = g.targetAmount > 0 ? Math.min(100, (g.currentAmount / g.targetAmount) * 100) : 0;
              const remaining = Math.max(0, g.targetAmount - g.currentAmount);
              const draftVal = contribAmounts[doc.syncKey] ?? '';
              return (
                <article key={doc.syncKey} className="card-flat stack" style={{ gap: 10 }}>
                  <div className="row-between">
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{g.title}</div>
                      <div className="item-meta">
                        <span className="chip chip-primary">
                          {GOAL_CURRENCY_META[g.currency]?.label ?? g.currency}
                        </span>
                        {g.targetDateEpochDay ? (
                          <span>Hedef: {formatDateShort(g.targetDateEpochDay)}</span>
                        ) : null}
                      </div>
                    </div>
                    <div className="row-wrap" style={{ gap: 4 }}>
                      <button
                        type="button"
                        className="icon-btn icon-btn-sm"
                        aria-label="Düzenle"
                        onClick={() => onEditGoal(doc)}
                      >
                        <Pencil size={14} />
                      </button>
                      <button
                        type="button"
                        className="icon-btn icon-btn-sm"
                        aria-label="Sil"
                        onClick={() => onDeleteGoal(doc)}
                      >
                        <Trash2 size={14} style={{ color: 'var(--overdue)' }} />
                      </button>
                    </div>
                  </div>

                  <div className="row-between" style={{ fontSize: '0.86rem' }}>
                    <span className="num" style={{ fontWeight: 700 }}>
                      {formatCurrencyByCode(
                        g.currentAmount,
                        g.currency,
                        prefs.privacyMode,
                        prefs.privacyMaskStyle,
                        prefs.showDecimals,
                      )}
                    </span>
                    <span className="num" style={{ color: 'var(--on-surface-variant)' }}>
                      /{' '}
                      {formatCurrencyByCode(
                        g.targetAmount,
                        g.currency,
                        prefs.privacyMode,
                        prefs.privacyMaskStyle,
                        prefs.showDecimals,
                      )}
                    </span>
                  </div>

                  <div className="progress-track">
                    <div
                      className={`progress-fill ${pct >= 100 ? 'paid' : ''}`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>

                  <div className="row-between" style={{ fontSize: '0.75rem', color: 'var(--on-surface-variant)' }}>
                    <span>%{Math.round(pct)} tamamlandı</span>
                    <span>
                      Kalan:{' '}
                      {formatCurrencyByCode(
                        remaining,
                        g.currency,
                        prefs.privacyMode,
                        prefs.privacyMaskStyle,
                        prefs.showDecimals,
                      )}
                    </span>
                  </div>

                  <div className="row-wrap" style={{ gap: 6, marginTop: 4 }}>
                    <input
                      type="number"
                      min="1"
                      step="any"
                      className="input"
                      style={{ flex: 1, minWidth: 100, padding: '7px 10px', fontSize: '0.84rem' }}
                      placeholder="Katkı tutarı"
                      value={draftVal}
                      onChange={(e) =>
                        setContribAmounts((prev) => ({ ...prev, [doc.syncKey]: e.target.value }))
                      }
                    />
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => {
                        const num = Number(draftVal.replace(',', '.'));
                        if (!Number.isFinite(num) || num <= 0) return;
                        onContributeGoal(doc, num);
                        setContribAmounts((prev) => ({ ...prev, [doc.syncKey]: '' }));
                      }}
                    >
                      + Katkı Ekle
                    </button>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>

      {/* Debt Payoff Simulator */}
      <section className="card stack">
        <div className="section-header">
          <div>
            <h2 className="section-title">
              <Sliders size={19} style={{ color: 'var(--secondary)' }} />
              Borç Kapatma Simülatörü
            </h2>
            <p className="section-subtitle">
              Girilen aylık saf faiz oranıyla ekstra ödeme etkisini hesaplar
            </p>
          </div>
        </div>

        {simulation.totalRemainingDebt <= 0 ? (
          <div className="empty-state" style={{ padding: '20px 12px' }}>
            <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>
              Simülasyon için aktif borç bulunmuyor
            </div>
          </div>
        ) : (
          <>
            <div className="filter-pills">
              {(['AVALANCHE', 'SNOWBALL', 'LARGEST_FIRST'] as PayoffStrategy[]).map((s) => (
                <button
                  key={s}
                  type="button"
                  className={`filter-pill ${strategy === s ? 'active' : ''}`}
                  onClick={() => setStrategy(s)}
                >
                  {PAYOFF_STRATEGY_META[s].label}
                </button>
              ))}
            </div>
            <p style={{ margin: 0, fontSize: '0.8rem', color: 'var(--on-surface-variant)' }}>
              {PAYOFF_STRATEGY_META[strategy].desc}
            </p>

            <div className="card-subtle stack" style={{ gap: 8 }}>
              <div className="row-between">
                <label htmlFor="extraPaySlider" style={{ fontWeight: 700, fontSize: '0.88rem' }}>
                  Ekstra Aylık Ödeme
                </label>
                <strong className="num" style={{ fontSize: '1.05rem', color: 'var(--primary)' }}>
                  {fmt(extraMonthly)} / ay
                </strong>
              </div>
              <input
                id="extraPaySlider"
                type="range"
                min={0}
                max={maxSlider}
                step={500}
                value={Math.min(extraMonthly, maxSlider)}
                onChange={(e) => setExtraMonthly(Number(e.target.value))}
                style={{ width: '100%' }}
              />
            </div>

            <div className="grid-3">
              <div className="kpi-card">
                <span className="kpi-label">Kapanış Süresi</span>
                <span className="kpi-value num">
                  {simulation.simulatedMonthsRemaining} ay
                </span>
                <span className="kpi-sub">
                  Normalde {simulation.baselineMonthsRemaining} ay
                </span>
              </div>
              <div className="kpi-card">
                <span className="kpi-label">Kazanılan Süre</span>
                <span className="kpi-value num" style={{ color: 'var(--paid)' }}>
                  {simulation.monthsSaved} ay erken
                </span>
                <span className="kpi-sub">Hızlandırılmış plan</span>
              </div>
              <div className="kpi-card">
                <span className="kpi-label">Tahmini Faiz Tasarrufu</span>
                <span className="kpi-value num" style={{ color: 'var(--paid)' }}>
                  {fmt(simulation.estimatedInterestSaved)}
                </span>
                <span className="kpi-sub">Saf aylık faiz üzerinden</span>
              </div>
            </div>

            <div className="stack" style={{ gap: 8 }}>
              {simulation.outcomes.map((o, idx) => (
                <div key={o.syncKey} className="list-item">
                  <div className="list-item-main">
                    <span
                      className="chip chip-primary mono"
                      style={{ minWidth: 28, justifyContent: 'center' }}
                    >
                      {idx + 1}
                    </span>
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{o.title}</div>
                      <div className="item-meta">
                        <span className="num">{fmt(o.remainingBalance)}</span>
                        {o.monthlyInterestRate > 0 ? (
                          <span>&middot; %{o.monthlyInterestRate.toFixed(2).replace('.', ',')} / ay</span>
                        ) : null}
                      </div>
                    </div>
                  </div>
                  <div className="item-right">
                    <strong className="num" style={{ fontSize: '0.88rem' }}>
                      {o.simulatedMonths} ay
                    </strong>
                    {o.monthsSaved > 0 ? (
                      <span className="chip chip-paid">{o.monthsSaved} ay kazanç</span>
                    ) : (
                      <span className="chip chip-neutral">Aynı süre</span>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </>
        )}
      </section>
    </div>
  );
}
