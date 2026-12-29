import { useMemo, useState } from 'react';
import {
  Calendar as CalendarIcon,
  Check,
  ChevronLeft,
  ChevronRight,
  CreditCard,
  RefreshCw,
  RotateCcw,
  ShieldAlert,
} from 'lucide-react';
import {
  WEEKDAYS_SHORT_TR,
  addMonthsToYm,
  epochDayOf,
  formatCurrency,
  formatDateDayMonth,
  formatMonthYear,
  isSameYm,
  todayEpochDay,
  toDateParts,
  yearMonthOf,
  type YearMonthKey,
} from '../lib/format';
import {
  POLICY_CATEGORY_META,
  type AppPreferencesDoc,
  type DebtPayload,
  type FinancialRecordDoc,
  type PolicyPayload,
} from '../types';

interface CalendarTabProps {
  selectedMonth: YearMonthKey;
  onChangeMonth: (ym: YearMonthKey) => void;
  prefs: AppPreferencesDoc;
  debts: FinancialRecordDoc<DebtPayload>[];
  policies: FinancialRecordDoc<PolicyPayload>[];
  onToggleInstallmentPaid: (debtDoc: FinancialRecordDoc<DebtPayload>, instIndex: number) => void;
  onRenewPolicy: (policyDoc: FinancialRecordDoc<PolicyPayload>) => void;
}

export function CalendarTab({
  selectedMonth,
  onChangeMonth,
  prefs,
  debts,
  policies,
  onToggleInstallmentPaid,
  onRenewPolicy,
}: CalendarTabProps) {
  const today = todayEpochDay();
  const [selectedDay, setSelectedDay] = useState<number>(today);

  const fmt = (val: number) =>
    formatCurrency(val, {
      showDecimals: prefs.showDecimals,
      privacyMode: prefs.privacyMode,
      maskStyle: prefs.privacyMaskStyle,
    });

  const compactAmt = (val: number) => {
    if (prefs.privacyMode) return '••';
    if (val >= 1_000_000) return `${(val / 1_000_000).toFixed(1)}M`;
    if (val >= 1_000) return `${Math.round(val / 1_000)}B`;
    return `${Math.round(val)}`;
  };

  // Monday-first grid calculation
  const gridCells = useMemo(() => {
    const firstDate = new Date(Date.UTC(selectedMonth.year, selectedMonth.month - 1, 1));
    const daysInMonth = new Date(Date.UTC(selectedMonth.year, selectedMonth.month, 0)).getUTCDate();
    // JS getUTCDay: 0=Sun..6=Sat -> Monday-first offset: 0=Mon..6=Sun
    const offset = (firstDate.getUTCDay() + 6) % 7;
    const cells: (number | null)[] = [];
    for (let i = 0; i < offset; i++) cells.push(null);
    for (let d = 1; d <= daysInMonth; d++) {
      cells.push(epochDayOf(selectedMonth.year, selectedMonth.month, d));
    }
    return cells;
  }, [selectedMonth]);

  const installmentsByDay = useMemo(() => {
    const map = new Map<
      number,
      { doc: FinancialRecordDoc<DebtPayload>; instIndex: number; amount: number; isPaid: boolean; num: number; total: number }[]
    >();
    for (const doc of debts) {
      if (doc.deleted || doc.payload.isArchived) continue;
      (doc.payload.installments ?? []).forEach((inst, instIndex) => {
        if (!isSameYm(yearMonthOf(inst.dueDateEpochDay), selectedMonth)) return;
        const arr = map.get(inst.dueDateEpochDay) ?? [];
        arr.push({
          doc,
          instIndex,
          amount: inst.amount,
          isPaid: inst.isPaid,
          num: inst.installmentNumber,
          total: inst.totalInstallments,
        });
        map.set(inst.dueDateEpochDay, arr);
      });
    }
    return map;
  }, [debts, selectedMonth]);

  const policiesByDay = useMemo(() => {
    const map = new Map<number, FinancialRecordDoc<PolicyPayload>[]>();
    if (!prefs.moduleVisibility.showAnnualExpenses) return map;
    for (const doc of policies) {
      if (doc.deleted) continue;
      if (!isSameYm(yearMonthOf(doc.payload.nextDueDateEpochDay), selectedMonth)) continue;
      const arr = map.get(doc.payload.nextDueDateEpochDay) ?? [];
      arr.push(doc);
      map.set(doc.payload.nextDueDateEpochDay, arr);
    }
    return map;
  }, [policies, selectedMonth, prefs.moduleVisibility.showAnnualExpenses]);

  const dayInstallments = installmentsByDay.get(selectedDay) ?? [];
  const dayPolicies = policiesByDay.get(selectedDay) ?? [];

  return (
    <div className="stack" style={{ gap: 'var(--section-gap)' }}>
      <section className="card stack">
        <div className="section-header">
          <div>
            <h2 className="section-title">
              <CalendarIcon size={19} style={{ color: 'var(--primary)' }} />
              {formatMonthYear(selectedMonth)}
            </h2>
            <p className="section-subtitle">
              Ödeme yoğunluğunu ve yenilenecek poliçeleri gün bazında görün
            </p>
          </div>
          <div className="row-wrap" style={{ gap: 6 }}>
            <button
              type="button"
              className="icon-btn icon-btn-sm"
              aria-label="Önceki ay"
              onClick={() => onChangeMonth(addMonthsToYm(selectedMonth, -1))}
            >
              <ChevronLeft size={17} />
            </button>
            <button
              type="button"
              className="btn btn-tonal btn-sm"
              onClick={() => {
                const t = toDateParts(today);
                onChangeMonth({ year: t.year, month: t.month });
                setSelectedDay(today);
              }}
            >
              Bugün
            </button>
            <button
              type="button"
              className="icon-btn icon-btn-sm"
              aria-label="Sonraki ay"
              onClick={() => onChangeMonth(addMonthsToYm(selectedMonth, 1))}
            >
              <ChevronRight size={17} />
            </button>
          </div>
        </div>

        <div className="row-wrap" style={{ gap: 14, fontSize: '0.75rem', color: 'var(--on-surface-variant)' }}>
          <span className="row-wrap" style={{ gap: 5 }}>
            <span className="cal-dot due" /> Planlanan Taksit
          </span>
          <span className="row-wrap" style={{ gap: 5 }}>
            <span className="cal-dot overdue" /> Geciken
          </span>
          <span className="row-wrap" style={{ gap: 5 }}>
            <span className="cal-dot paid" /> Ödendi
          </span>
          <span className="row-wrap" style={{ gap: 5 }}>
            <span className="cal-dot policy" /> Poliçe Bitişi
          </span>
        </div>

        <div className="cal-grid" role="grid" aria-label="Aylık ödeme takvimi">
          {WEEKDAYS_SHORT_TR.map((wd) => (
            <div key={wd} className="cal-weekday">
              {wd}
            </div>
          ))}
          {gridCells.map((day, i) => {
            if (day === null) {
              return <div key={`empty-${i}`} className="cal-day empty" />;
            }
            const insts = installmentsByDay.get(day) ?? [];
            const pols = policiesByDay.get(day) ?? [];
            const hasOverdue = insts.some((x) => !x.isPaid && day < today);
            const hasUnpaid = insts.some((x) => !x.isPaid && day >= today);
            const allPaid = insts.length > 0 && insts.every((x) => x.isPaid);
            const totalDayAmt = insts.reduce((s, x) => s + x.amount, 0);
            const isToday = day === today;
            const isSelected = day === selectedDay;
            const parts = toDateParts(day);

            return (
              <button
                key={day}
                type="button"
                className={`cal-day ${isToday ? 'today' : ''} ${isSelected ? 'selected' : ''}`}
                onClick={() => setSelectedDay(day)}
              >
                <span className="cal-day-num">{parts.day}</span>
                <div className="cal-dots">
                  {hasOverdue ? <span className="cal-dot overdue" /> : null}
                  {hasUnpaid ? <span className="cal-dot due" /> : null}
                  {allPaid ? <span className="cal-dot paid" /> : null}
                  {pols.length > 0 ? <span className="cal-dot policy" title="Poliçe yenileme" /> : null}
                </div>
                {totalDayAmt > 0 ? (
                  <span className="cal-amt num">{compactAmt(totalDayAmt)}₺</span>
                ) : (
                  <span className="cal-amt">&nbsp;</span>
                )}
              </button>
            );
          })}
        </div>
      </section>

      {/* Selected Day Detail */}
      <section className="card stack">
        <div className="section-header">
          <h3 className="section-title">{formatDateDayMonth(selectedDay)}</h3>
          <span className="chip chip-neutral">
            {dayInstallments.length} taksit &middot; {dayPolicies.length} poliçe
          </span>
        </div>

        {dayInstallments.length === 0 && dayPolicies.length === 0 ? (
          <div className="empty-state" style={{ padding: '22px 12px' }}>
            <div style={{ fontWeight: 600, color: 'var(--on-surface)' }}>
              Bu günde planlı ödeme veya poliçe bitişi yok
            </div>
          </div>
        ) : (
          <div className="stack" style={{ gap: 8 }}>
            {dayPolicies.map((pol) => {
              const meta = POLICY_CATEGORY_META[pol.payload.category] ?? POLICY_CATEGORY_META.OTHER;
              return (
                <div key={pol.syncKey} className="list-item">
                  <div className="list-item-main">
                    <div
                      className="item-icon"
                      style={{
                        background: 'var(--tertiary-container)',
                        color: 'var(--on-tertiary-container)',
                      }}
                    >
                      <ShieldAlert size={18} />
                    </div>
                    <div style={{ minWidth: 0 }}>
                      <div className="item-title">{pol.payload.title}</div>
                      <div className="item-meta">
                        <span className="chip chip-warn">Poliçe Bitişi</span>
                        <span>{meta.shortLabel}</span>
                        {pol.payload.companyName ? <span>&middot; {pol.payload.companyName}</span> : null}
                      </div>
                    </div>
                  </div>
                  <div className="item-right">
                    <strong className="num">{fmt(pol.payload.amount)}</strong>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => onRenewPolicy(pol)}
                    >
                      <RefreshCw size={13} /> Yenilendi
                    </button>
                  </div>
                </div>
              );
            })}

            {dayInstallments.map((item) => (
              <div key={`${item.doc.syncKey}-${item.instIndex}`} className="list-item">
                <div className="list-item-main">
                  <div
                    className="item-icon"
                    style={{
                      background: item.isPaid ? 'var(--paid-container)' : 'var(--primary-container)',
                      color: item.isPaid ? 'var(--on-secondary-container)' : 'var(--on-primary-container)',
                    }}
                  >
                    <CreditCard size={18} />
                  </div>
                  <div style={{ minWidth: 0 }}>
                    <div className="item-title">{item.doc.payload.title}</div>
                    <div className="item-meta">
                      <span>Taksit {item.num}/{item.total}</span>
                      {item.doc.payload.institution ? (
                        <span>&middot; {item.doc.payload.institution}</span>
                      ) : null}
                    </div>
                  </div>
                </div>
                <div className="item-right">
                  <strong className="num">{fmt(item.amount)}</strong>
                  <button
                    type="button"
                    className={`btn btn-sm ${item.isPaid ? 'btn-tonal' : 'btn-success'}`}
                    onClick={() => onToggleInstallmentPaid(item.doc, item.instIndex)}
                  >
                    {item.isPaid ? (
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
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
