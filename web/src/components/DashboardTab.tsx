import {
  AlertTriangle,
  Check,
  ChevronLeft,
  ChevronRight,
  Coins,
  CreditCard,
  RotateCcw,
  ShieldAlert,
  TrendingUp,
  Users,
  Wallet,
} from 'lucide-react';
import {
  addMonthsToYm,
  formatCurrency,
  formatDateShort,
  formatMonthYear,
  formatRelativeDue,
  isSameYm,
  todayEpochDay,
  yearMonthOf,
  type YearMonthKey,
} from '../lib/format';
import {
  DEBT_CATEGORY_META,
  POLICY_CATEGORY_META,
  type AppPreferencesDoc,
  type AssetPayload,
  type DebtPayload,
  type EntityType,
  type FinancialRecordDoc,
  type IncomePayload,
  type LedgerPayload,
  type PolicyPayload,
} from '../types';

interface DashboardTabProps {
  selectedMonth: YearMonthKey;
  onChangeMonth: (ym: YearMonthKey) => void;
  prefs: AppPreferencesDoc;
  debts: FinancialRecordDoc<DebtPayload>[];
  incomes: FinancialRecordDoc<IncomePayload>[];
  assets: FinancialRecordDoc<AssetPayload>[];
  policies: FinancialRecordDoc<PolicyPayload>[];
  ledgers: FinancialRecordDoc<LedgerPayload>[];
  onToggleInstallmentPaid: (debtDoc: FinancialRecordDoc<DebtPayload>, instIndex: number) => void;
  onQuickAdd: (type: EntityType) => void;
  onRenewPolicy: (policyDoc: FinancialRecordDoc<PolicyPayload>) => void;
  onOpenFinanceSegment: (seg: 'DEBTS' | 'INCOMES' | 'ASSETS' | 'POLICIES' | 'PEOPLE') => void;
}

export function DashboardTab({
  selectedMonth,
  onChangeMonth,
  prefs,
  debts,
  incomes,
  assets,
  policies,
  ledgers,
  onToggleInstallmentPaid,
  onQuickAdd,
  onRenewPolicy,
  onOpenFinanceSegment,
}: DashboardTabProps) {
  const today = todayEpochDay();
  const fmt = (val: number) =>
    formatCurrency(val, {
      showDecimals: prefs.showDecimals,
      privacyMode: prefs.privacyMode,
      maskStyle: prefs.privacyMaskStyle,
    });

  // Monthly debt installments
  const monthlyItems = debts
    .filter((d) => !d.deleted && !d.payload.isArchived)
    .flatMap((doc) =>
      (doc.payload.installments ?? []).map((inst, idx) => ({ doc, inst, idx })),
    )
    .filter((x) => isSameYm(yearMonthOf(x.inst.dueDateEpochDay), selectedMonth));

  const monthlyTotal = monthlyItems.reduce((s, x) => s + (x.inst.amount || 0), 0);
  const monthlyPaid = monthlyItems
    .filter((x) => x.inst.isPaid)
    .reduce((s, x) => s + (x.inst.amount || 0), 0);
  const monthlyRemaining = Math.max(0, monthlyTotal - monthlyPaid);
  const progressPct = monthlyTotal > 0 ? Math.min(100, (monthlyPaid / monthlyTotal) * 100) : 0;

  // Monthly active income
  const monthlyIncome = incomes
    .filter((inc) => !inc.deleted && inc.payload.isActive)
    .filter(
      (inc) =>
        inc.payload.frequency === 'MONTHLY_RECURRING' ||
        isSameYm(yearMonthOf(inc.payload.dateEpochDay), selectedMonth),
    )
    .reduce((s, inc) => s + (inc.payload.amount || 0), 0);

  const netCashFlow = monthlyIncome - monthlyTotal;

  // Total remaining debt across all active debts
  const totalRemainingDebt = debts
    .filter((d) => !d.deleted && !d.payload.isArchived)
    .reduce(
      (sum, d) =>
        sum +
        (d.payload.installments ?? [])
          .filter((i) => !i.isPaid)
          .reduce((s, i) => s + (i.amount || 0), 0),
      0,
    );

  // Overdue + upcoming unpaid installments (within next 21 days or overdue)
  const urgentPayments = debts
    .filter((d) => !d.deleted && !d.payload.isArchived)
    .flatMap((doc) =>
      (doc.payload.installments ?? [])
        .map((inst, idx) => ({ doc, inst, idx }))
        .filter((x) => !x.inst.isPaid && x.inst.dueDateEpochDay <= today + 21),
    )
    .sort((a, b) => a.inst.dueDateEpochDay - b.inst.dueDateEpochDay)
    .slice(0, 8);

  const overdueCount = urgentPayments.filter((x) => x.inst.dueDateEpochDay < today).length;

  // Policy renewal alerts inside legal/warning window
  const renewalAlerts = policies
    .filter((p) => !p.deleted)
    .map((doc) => {
      const meta = POLICY_CATEGORY_META[doc.payload.category] ?? POLICY_CATEGORY_META.OTHER;
      const warnDays =
        doc.payload.warningDaysBefore && doc.payload.warningDaysBefore > 0
          ? doc.payload.warningDaysBefore
          : meta.legalDays;
      const daysLeft = doc.payload.nextDueDateEpochDay - today;
      return { doc, meta, warnDays, daysLeft };
    })
    .filter((x) => x.daysLeft <= x.warnDays)
    .sort((a, b) => a.daysLeft - b.daysLeft);

  // Assets cost summary
  const assetCostTotal = assets
    .filter((a) => !a.deleted)
    .reduce((sum, a) => {
      const unit = a.payload.customUnitPriceTry || a.payload.purchaseUnitPriceTry || 0;
      return sum + unit * (a.payload.quantity || 0);
    }, 0);

  const openReceivables = ledgers
    .filter((l) => !l.deleted && !l.payload.isSettled && l.payload.direction === 'RECEIVABLE' && l.payload.currency === 'TRY')
    .reduce((s, l) => s + (l.payload.amount || 0), 0);

  return (
    <div className="stack" style={{ gap: 'var(--section-gap)' }}>
      {/* Hero Gradient Banner */}
      <section className="hero-card" aria-label="Aylık ödeme özeti">
        <div className="hero-top-row">
          <div className="month-switcher">
            <button
              type="button"
              onClick={() => onChangeMonth(addMonthsToYm(selectedMonth, -1))}
              aria-label="Önceki ay"
            >
              <ChevronLeft size={18} />
            </button>
            <span className="month-switcher-label">{formatMonthYear(selectedMonth)}</span>
            <button
              type="button"
              onClick={() => onChangeMonth(addMonthsToYm(selectedMonth, 1))}
              aria-label="Sonraki ay"
            >
              <ChevronRight size={18} />
            </button>
          </div>

          <span
            className="chip"
            style={{
              background: 'rgba(255,255,255,0.16)',
              color: '#FFFFFF',
              border: '1px solid rgba(255,255,255,0.22)',
            }}
          >
            <span className="sync-dot" style={{ background: '#68DFBA' }} />
            Canlı Eşitleniyor
          </span>
        </div>

        <div className="hero-label">Bu Ay Kalan Ödeme</div>
        <div className="hero-amount num">{fmt(monthlyRemaining)}</div>

        <div className="hero-progress-track" role="progressbar" aria-valuenow={Math.round(progressPct)} aria-valuemin={0} aria-valuemax={100}>
          <div className="hero-progress-fill" style={{ width: `${progressPct}%` }} />
        </div>
        <div
          className="row-between"
          style={{
            marginTop: 7,
            fontSize: '0.76rem',
            color: 'var(--hero-subtext)',
            position: 'relative',
            zIndex: 1,
          }}
        >
          <span>İlerleme %{Math.round(progressPct)}</span>
          <span>
            {monthlyItems.filter((x) => x.inst.isPaid).length}/{monthlyItems.length} taksit ödendi
          </span>
        </div>

        <div className="hero-metrics">
          <div className="hero-metric">
            <div className="hero-metric-label">Ödenen</div>
            <div className="hero-metric-value num">{fmt(monthlyPaid)}</div>
          </div>
          <div className="hero-metric">
            <div className="hero-metric-label">Aylık Toplam</div>
            <div className="hero-metric-value num">{fmt(monthlyTotal)}</div>
          </div>
          <div className="hero-metric">
            <div className="hero-metric-label">Toplam Kalan Borç</div>
            <div className="hero-metric-value num">{fmt(totalRemainingDebt)}</div>
          </div>
        </div>
      </section>

      {/* Quick Actions */}
      <section className="quick-actions" aria-label="Hızlı ekleme">
        <button type="button" className="btn btn-primary btn-sm" onClick={() => onQuickAdd('DEBT')}>
          <CreditCard size={15} />
          Borç Ekle
        </button>
        {prefs.moduleVisibility.showAnnualExpenses ? (
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => onQuickAdd('POLICY')}>
            <ShieldAlert size={15} />
            Sigorta Ekle
          </button>
        ) : null}
        <button type="button" className="btn btn-tonal btn-sm" onClick={() => onQuickAdd('INCOME')}>
          <TrendingUp size={15} />
          Gelir Ekle
        </button>
        {prefs.moduleVisibility.showPersonalLedger ? (
          <button type="button" className="btn btn-tonal btn-sm" onClick={() => onQuickAdd('LEDGER')}>
            <Users size={15} />
            Kişi Ekle
          </button>
        ) : null}
      </section>

      {/* KPI Summary Strip */}
      <section className="grid-4" aria-label="Finansal göstergeler">
        <button
          type="button"
          className="kpi-card"
          style={{ textAlign: 'left', cursor: 'pointer' }}
          onClick={() => onOpenFinanceSegment('INCOMES')}
        >
          <span className="kpi-label">
            <TrendingUp size={14} style={{ color: 'var(--paid)' }} />
            Aylık Gelir
          </span>
          <span className="kpi-value num">{fmt(monthlyIncome)}</span>
          <span className="kpi-sub">
            {incomes.filter((i) => !i.deleted && i.payload.isActive).length} aktif kalem
          </span>
        </button>

        <button
          type="button"
          className="kpi-card"
          style={{ textAlign: 'left', cursor: 'pointer' }}
          onClick={() => onOpenFinanceSegment('DEBTS')}
        >
          <span className="kpi-label">
            <Wallet size={14} style={{ color: netCashFlow >= 0 ? 'var(--paid)' : 'var(--overdue)' }} />
            Aylık Net Akış
          </span>
          <span
            className="kpi-value num"
            style={{ color: netCashFlow >= 0 ? 'var(--paid)' : 'var(--overdue)' }}
          >
            {netCashFlow >= 0 ? '+' : ''}
            {fmt(netCashFlow)}
          </span>
          <span className="kpi-sub">Gelir − Planlanan Taksit</span>
        </button>

        {prefs.moduleVisibility.showSavingsAssets ? (
          <button
            type="button"
            className="kpi-card"
            style={{ textAlign: 'left', cursor: 'pointer' }}
            onClick={() => onOpenFinanceSegment('ASSETS')}
          >
            <span className="kpi-label">
              <Coins size={14} style={{ color: 'var(--tertiary)' }} />
              Varlık Maliyeti
            </span>
            <span className="kpi-value num">{fmt(assetCostTotal)}</span>
            <span className="kpi-sub">
              {assets.filter((a) => !a.deleted).length} kayıtlı varlık
            </span>
          </button>
        ) : null}

        {prefs.moduleVisibility.showPersonalLedger ? (
          <button
            type="button"
            className="kpi-card"
            style={{ textAlign: 'left', cursor: 'pointer' }}
            onClick={() => onOpenFinanceSegment('PEOPLE')}
          >
            <span className="kpi-label">
              <Users size={14} style={{ color: 'var(--primary)' }} />
              Açık Alacak (TL)
            </span>
            <span className="kpi-value num">{fmt(openReceivables)}</span>
            <span className="kpi-sub">
              {ledgers.filter((l) => !l.deleted && !l.payload.isSettled).length} açık kayıt
            </span>
          </button>
        ) : null}
      </section>

      {/* Policy Renewal Warnings */}
      {prefs.moduleVisibility.showAnnualExpenses && renewalAlerts.length > 0 ? (
        <section className="card stack">
          <div className="section-header">
            <div>
              <h2 className="section-title">
                <ShieldAlert size={19} style={{ color: 'var(--tertiary)' }} />
                Poliçe Yenileme Uyarıları
              </h2>
              <p className="section-subtitle">
                Kanuni yenileme süresi başlayan veya geçen poliçeler
              </p>
            </div>
            <button
              type="button"
              className="btn btn-tonal btn-sm"
              onClick={() => onOpenFinanceSegment('POLICIES')}
            >
              Tümünü Gör
            </button>
          </div>
          <div className="stack" style={{ gap: 8 }}>
            {renewalAlerts.map(({ doc, meta, daysLeft }) => {
              const isOver = daysLeft < 0;
              return (
                <div key={doc.syncKey} className="list-item">
                  <div className="list-item-main">
                    <div
                      className="item-icon"
                      style={{
                        background: isOver ? 'var(--overdue-container)' : 'var(--due-soon-container)',
                        color: isOver ? 'var(--on-error-container)' : 'var(--on-tertiary-container)',
                      }}
                    >
                      <ShieldAlert size={19} />
                    </div>
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{doc.payload.title}</div>
                      <div className="item-meta">
                        <span className={`chip ${isOver ? 'chip-overdue' : 'chip-warn'}`}>
                          {isOver
                            ? `${Math.abs(daysLeft)} gün gecikti`
                            : daysLeft === 0
                              ? 'Bugün son gün'
                              : `${daysLeft} gün kaldı`}
                        </span>
                        <span>{meta.shortLabel}</span>
                        <span>&middot;</span>
                        <span>{formatDateShort(doc.payload.nextDueDateEpochDay)}</span>
                      </div>
                    </div>
                  </div>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => onRenewPolicy(doc)}
                  >
                    Yenilendi
                  </button>
                </div>
              );
            })}
          </div>
        </section>
      ) : null}

      {/* Overdue & Upcoming Payments */}
      <section className="card stack">
        <div className="section-header">
          <div>
            <h2 className="section-title">
              <AlertTriangle
                size={19}
                style={{ color: overdueCount > 0 ? 'var(--overdue)' : 'var(--primary)' }}
              />
              Geciken &amp; Yaklaşan Ödemeler
            </h2>
            <p className="section-subtitle">
              {overdueCount > 0
                ? `${overdueCount} gecikmiş ödeme bulunuyor`
                : 'Önümüzdeki 21 gün içindeki taksitler'}
            </p>
          </div>
          <button
            type="button"
            className="btn btn-tonal btn-sm"
            onClick={() => onOpenFinanceSegment('DEBTS')}
          >
            Borçlara Git
          </button>
        </div>

        {urgentPayments.length === 0 ? (
          <div className="empty-state">
            <Check size={28} style={{ color: 'var(--paid)' }} />
            <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>
              Yaklaşan acil ödeme yok
            </div>
            <div style={{ fontSize: '0.84rem' }}>
              Önümüzdeki 21 gün için tüm planlarınız güncel görünüyor.
            </div>
          </div>
        ) : (
          <div className="stack" style={{ gap: 8 }}>
            {urgentPayments.map(({ doc, inst, idx }) => {
              const cat = DEBT_CATEGORY_META[doc.payload.category] ?? DEBT_CATEGORY_META.OTHER;
              const isOver = inst.dueDateEpochDay < today;
              const isToday = inst.dueDateEpochDay === today;
              return (
                <div key={`${doc.syncKey}-${idx}`} className="list-item">
                  <div className="list-item-main">
                    <div
                      className="item-icon"
                      style={{
                        background: isOver
                          ? 'var(--overdue-container)'
                          : isToday
                            ? 'var(--due-soon-container)'
                            : 'var(--primary-container)',
                        color: isOver
                          ? 'var(--on-error-container)'
                          : isToday
                            ? 'var(--on-tertiary-container)'
                            : 'var(--on-primary-container)',
                      }}
                    >
                      <CreditCard size={18} />
                    </div>
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{doc.payload.title}</div>
                      <div className="item-meta">
                        <span className={`chip ${isOver ? 'chip-overdue' : isToday ? 'chip-warn' : 'chip-neutral'}`}>
                          {formatRelativeDue(inst.dueDateEpochDay, inst.isPaid, today)}
                        </span>
                        <span>{cat.shortLabel}</span>
                        <span>
                          &middot; Taksit {inst.installmentNumber}/{inst.totalInstallments}
                        </span>
                      </div>
                    </div>
                  </div>

                  <div className="item-right">
                    <strong className="num" style={{ fontSize: '0.96rem' }}>
                      {fmt(inst.amount)}
                    </strong>
                    <button
                      type="button"
                      className={`btn btn-sm ${inst.isPaid ? 'btn-tonal' : 'btn-success'}`}
                      onClick={() => onToggleInstallmentPaid(doc, idx)}
                    >
                      {inst.isPaid ? (
                        <>
                          <RotateCcw size={13} /> Geri Al
                        </>
                      ) : (
                        <>
                          <Check size={13} /> Ödendi
                        </>
                      )}
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}
