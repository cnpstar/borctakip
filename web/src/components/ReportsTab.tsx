import { BarChart3, Download, PieChart, ShieldAlert } from 'lucide-react';
import {
  addMonthsToYm,
  currentYearMonth,
  downloadCsv,
  formatCurrency,
  formatDateShort,
  formatMonthShort,
  isSameYm,
  yearMonthOf,
} from '../lib/format';
import {
  DEBT_CATEGORY_META,
  POLICY_CATEGORY_META,
  type AppPreferencesDoc,
  type DebtCategory,
  type DebtPayload,
  type FinancialRecordDoc,
  type PolicyPayload,
} from '../types';

interface ReportsTabProps {
  prefs: AppPreferencesDoc;
  debts: FinancialRecordDoc<DebtPayload>[];
  policies: FinancialRecordDoc<PolicyPayload>[];
}

export function ReportsTab({ prefs, debts, policies }: ReportsTabProps) {
  const fmt = (val: number) =>
    formatCurrency(val, {
      showDecimals: prefs.showDecimals,
      privacyMode: prefs.privacyMode,
      maskStyle: prefs.privacyMaskStyle,
    });

  const activeDebts = debts.filter((d) => !d.deleted && !d.payload.isArchived);
  const activePolicies = policies.filter((p) => !p.deleted);

  // Category distribution (remaining unpaid amount)
  const catTotals = new Map<DebtCategory, number>();
  let totalRemaining = 0;
  for (const doc of activeDebts) {
    const rem = (doc.payload.installments ?? [])
      .filter((i) => !i.isPaid)
      .reduce((s, i) => s + (i.amount || 0), 0);
    if (rem <= 0) continue;
    totalRemaining += rem;
    catTotals.set(doc.payload.category, (catTotals.get(doc.payload.category) ?? 0) + rem);
  }
  const catRows = Array.from(catTotals.entries())
    .sort((a, b) => b[1] - a[1])
    .map(([category, amount]) => ({
      category,
      amount,
      pct: totalRemaining > 0 ? (amount / totalRemaining) * 100 : 0,
      meta: DEBT_CATEGORY_META[category] ?? DEBT_CATEGORY_META.OTHER,
    }));

  // 6-month planned vs paid (current - 2 to current + 3)
  const baseYm = currentYearMonth();
  const months = [-2, -1, 0, 1, 2, 3].map((delta) => {
    const ym = addMonthsToYm(baseYm, delta);
    let planned = 0;
    let paid = 0;
    for (const doc of activeDebts) {
      for (const inst of doc.payload.installments ?? []) {
        if (!isSameYm(yearMonthOf(inst.dueDateEpochDay), ym)) continue;
        planned += inst.amount || 0;
        if (inst.isPaid) paid += inst.amount || 0;
      }
    }
    return { ym, planned, paid };
  });
  const maxMonthAmt = Math.max(1, ...months.map((m) => m.planned));

  // Policy reserves
  const annualPolicyTotal = activePolicies.reduce(
    (s, p) => s + p.payload.amount * (p.payload.recurrence === 'SEMI_ANNUAL' ? 2 : 1),
    0,
  );
  const monthlyReserveTotal = annualPolicyTotal / 12;

  function handleExportCsv() {
    const rows: (string | number | boolean)[][] = [
      ['Tür', 'Başlık', 'Kurum / Şirket', 'Kategori', 'Taksit No', 'Vade Tarihi', 'Tutar (TL)', 'Durum'],
    ];
    for (const doc of activeDebts) {
      const cat = DEBT_CATEGORY_META[doc.payload.category]?.label ?? doc.payload.category;
      for (const inst of doc.payload.installments ?? []) {
        rows.push([
          'Borç',
          doc.payload.title,
          doc.payload.institution ?? '',
          cat,
          `${inst.installmentNumber}/${inst.totalInstallments}`,
          formatDateShort(inst.dueDateEpochDay),
          inst.amount,
          inst.isPaid ? 'Ödendi' : 'Bekliyor',
        ]);
      }
    }
    for (const doc of activePolicies) {
      const meta = POLICY_CATEGORY_META[doc.payload.category] ?? POLICY_CATEGORY_META.OTHER;
      rows.push([
        'Sigorta/Yıllık',
        doc.payload.title,
        doc.payload.companyName ?? '',
        meta.shortLabel,
        doc.payload.installmentCount && doc.payload.installmentCount > 1
          ? `${doc.payload.installmentCount} Taksit`
          : 'Peşin',
        formatDateShort(doc.payload.nextDueDateEpochDay),
        doc.payload.amount,
        `Kanuni ${meta.legalDays}g`,
      ]);
    }
    downloadCsv('vadeplan-rapor.csv', rows);
  }

  return (
    <div className="stack" style={{ gap: 'var(--section-gap)' }}>
      <div className="section-header">
        <div>
          <h2 className="section-title">
            <BarChart3 size={20} style={{ color: 'var(--primary)' }} />
            Finansal Raporlar
          </h2>
          <p className="section-subtitle">
            Kategori dağılımı, aylık planlanan/ödenen özeti ve yıllık sigorta yedekleri
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={handleExportCsv}>
          <Download size={16} />
          CSV İndir
        </button>
      </div>

      {/* Category Breakdown */}
      <section className="card stack">
        <div className="row-between">
          <h3 className="section-title" style={{ fontSize: '0.98rem' }}>
            <PieChart size={18} style={{ color: 'var(--primary)' }} />
            Kalan Borç Kategori Dağılımı
          </h3>
          <strong className="num">{fmt(totalRemaining)}</strong>
        </div>

        {catRows.length === 0 ? (
          <div className="empty-state" style={{ padding: '20px 12px' }}>
            <span>Aktif borç kaydı bulunmuyor.</span>
          </div>
        ) : (
          <div className="stack" style={{ gap: 12 }}>
            {catRows.map((row) => (
              <div key={row.category} className="bar-row">
                <div className="row-between" style={{ fontSize: '0.86rem' }}>
                  <span style={{ fontWeight: 600 }}>{row.meta.label}</span>
                  <span className="num">
                    <strong>{fmt(row.amount)}</strong>{' '}
                    <span style={{ color: 'var(--on-surface-variant)' }}>
                      (%{Math.round(row.pct)})
                    </span>
                  </span>
                </div>
                <div className="progress-track" style={{ height: 10 }}>
                  <div
                    className="progress-fill"
                    style={{ width: `${row.pct}%`, background: row.meta.colorVar }}
                  />
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* 6-Month Planned vs Paid */}
      <section className="card stack">
        <h3 className="section-title" style={{ fontSize: '0.98rem' }}>
          <BarChart3 size={18} style={{ color: 'var(--secondary)' }} />
          6 Aylık Planlanan &amp; Ödenen
        </h3>
        <div className="stack" style={{ gap: 12 }}>
          {months.map((m) => {
            const isCurrent = isSameYm(m.ym, baseYm);
            const planW = (m.planned / maxMonthAmt) * 100;
            const paidW = (m.paid / maxMonthAmt) * 100;
            return (
              <div key={`${m.ym.year}-${m.ym.month}`} className="bar-row">
                <div className="row-between" style={{ fontSize: '0.84rem' }}>
                  <span style={{ fontWeight: isCurrent ? 800 : 600 }}>
                    {formatMonthShort(m.ym)} {m.ym.year}
                    {isCurrent ? ' (Bu Ay)' : ''}
                  </span>
                  <span className="num" style={{ fontSize: '0.8rem' }}>
                    <span style={{ color: 'var(--paid)', fontWeight: 700 }}>{fmt(m.paid)}</span>
                    {' / '}
                    <span>{fmt(m.planned)}</span>
                  </span>
                </div>
                <div
                  style={{
                    position: 'relative',
                    height: 12,
                    borderRadius: 999,
                    background: 'var(--surface-variant)',
                    overflow: 'hidden',
                  }}
                >
                  <div
                    style={{
                      position: 'absolute',
                      inset: 0,
                      width: `${planW}%`,
                      background: 'var(--primary-container)',
                      borderRadius: 999,
                    }}
                  />
                  <div
                    style={{
                      position: 'absolute',
                      inset: 0,
                      width: `${paidW}%`,
                      background: 'var(--paid)',
                      borderRadius: 999,
                    }}
                  />
                </div>
              </div>
            );
          })}
        </div>
      </section>

      {/* Policy Reserves */}
      {prefs.moduleVisibility.showAnnualExpenses ? (
        <section className="card stack">
          <div className="row-between">
            <h3 className="section-title" style={{ fontSize: '0.98rem' }}>
              <ShieldAlert size={18} style={{ color: 'var(--tertiary)' }} />
              Sigorta &amp; Yıllık Gider Yedekleri
            </h3>
            <span className="chip chip-warn num">
              Aylık {fmt(monthlyReserveTotal)}
            </span>
          </div>

          <div className="grid-2">
            <div className="kpi-card">
              <span className="kpi-label">Yıllık Toplam Yük</span>
              <span className="kpi-value num">{fmt(annualPolicyTotal)}</span>
              <span className="kpi-sub">{activePolicies.length} kayıtlı poliçe / gider</span>
            </div>
            <div className="kpi-card">
              <span className="kpi-label">Önerilen Aylık Yedek</span>
              <span className="kpi-value num">{fmt(monthlyReserveTotal)}</span>
              <span className="kpi-sub">12 aya yayılmış karşılık</span>
            </div>
          </div>

          {activePolicies.length > 0 ? (
            <div className="stack" style={{ gap: 8 }}>
              {activePolicies.map((doc) => {
                const meta = POLICY_CATEGORY_META[doc.payload.category] ?? POLICY_CATEGORY_META.OTHER;
                const reserve =
                  (doc.payload.amount * (doc.payload.recurrence === 'SEMI_ANNUAL' ? 2 : 1)) / 12;
                return (
                  <div key={doc.syncKey} className="list-item">
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{doc.payload.title}</div>
                      <div className="item-meta">
                        <span>{meta.shortLabel}</span>
                        <span>&middot; Kanuni: {meta.legalDays}g</span>
                        <span>&middot; {formatDateShort(doc.payload.nextDueDateEpochDay)}</span>
                      </div>
                    </div>
                    <div className="item-right">
                      <strong className="num">{fmt(reserve)} / ay</strong>
                      <span style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>
                        Yıllık {fmt(doc.payload.amount * (doc.payload.recurrence === 'SEMI_ANNUAL' ? 2 : 1))}
                      </span>
                    </div>
                  </div>
                );
              })}
            </div>
          ) : null}
        </section>
      ) : null}
    </div>
  );
}
