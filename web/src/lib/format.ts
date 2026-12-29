import type {
  DebtPayload,
  FinancialRecordDoc,
  GoalCurrency,
  LedgerCurrency,
  PayoffStrategy,
  PrivacyMaskStyle,
  SavingsAssetType,
} from '../types';

const MS_PER_DAY = 86_400_000;

export const MONTHS_FULL_TR = [
  'Ocak',
  'Şubat',
  'Mart',
  'Nisan',
  'Mayıs',
  'Haziran',
  'Temmuz',
  'Ağustos',
  'Eylül',
  'Ekim',
  'Kasım',
  'Aralık',
];

export const MONTHS_SHORT_TR = [
  'Oca',
  'Şub',
  'Mar',
  'Nis',
  'May',
  'Haz',
  'Tem',
  'Ağu',
  'Eyl',
  'Eki',
  'Kas',
  'Ara',
];

export const WEEKDAYS_SHORT_TR = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz'];

export interface DateParts {
  year: number;
  month: number; // 1..12
  day: number; // 1..31
}

export interface YearMonthKey {
  year: number;
  month: number; // 1..12
}

export function epochDayOf(year: number, month: number, day: number): number {
  const safeMonth = Math.max(0, Math.min(11, month - 1));
  const maxDay = new Date(Date.UTC(year, safeMonth + 1, 0)).getUTCDate();
  const safeDay = Math.max(1, Math.min(maxDay, day));
  return Math.floor(Date.UTC(year, safeMonth, safeDay) / MS_PER_DAY);
}

export function todayEpochDay(): number {
  const now = new Date();
  return epochDayOf(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

export function toDateParts(epochDay: number): DateParts {
  const d = new Date(epochDay * MS_PER_DAY);
  return {
    year: d.getUTCFullYear(),
    month: d.getUTCMonth() + 1,
    day: d.getUTCDate(),
  };
}

export function epochDayToInputDate(epochDay: number): string {
  const p = toDateParts(epochDay);
  return `${p.year}-${String(p.month).padStart(2, '0')}-${String(p.day).padStart(2, '0')}`;
}

export function inputDateToEpochDay(val: string): number {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(val.trim());
  if (!m) return todayEpochDay();
  return epochDayOf(Number(m[1]), Number(m[2]), Number(m[3]));
}

export function yearMonthOf(epochDay: number): YearMonthKey {
  const p = toDateParts(epochDay);
  return { year: p.year, month: p.month };
}

export function currentYearMonth(): YearMonthKey {
  const now = new Date();
  return { year: now.getFullYear(), month: now.getMonth() + 1 };
}

export function addMonthsToYm(ym: YearMonthKey, delta: number): YearMonthKey {
  const total = ym.year * 12 + (ym.month - 1) + delta;
  const year = Math.floor(total / 12);
  const month = ((total % 12) + 12) % 12 + 1;
  return { year, month };
}

export function addMonthsEpochDay(epochDay: number, delta: number): number {
  const p = toDateParts(epochDay);
  const ym = addMonthsToYm({ year: p.year, month: p.month }, delta);
  return epochDayOf(ym.year, ym.month, p.day);
}

export function isSameYm(a: YearMonthKey, b: YearMonthKey): boolean {
  return a.year === b.year && a.month === b.month;
}

export function formatMonthYear(ym: YearMonthKey): string {
  return `${MONTHS_FULL_TR[(ym.month - 1 + 12) % 12]} ${ym.year}`;
}

export function formatMonthShort(ym: YearMonthKey): string {
  return MONTHS_SHORT_TR[(ym.month - 1 + 12) % 12];
}

export function formatDateShort(epochDay: number): string {
  const p = toDateParts(epochDay);
  return `${p.day} ${MONTHS_SHORT_TR[(p.month - 1 + 12) % 12]} ${p.year}`;
}

export function formatDateDayMonth(epochDay: number): string {
  const p = toDateParts(epochDay);
  return `${p.day} ${MONTHS_FULL_TR[(p.month - 1 + 12) % 12]}`;
}

export function formatRelativeDue(
  dueEpochDay: number,
  isPaid: boolean,
  today = todayEpochDay(),
): string {
  if (isPaid) return 'Ödendi';
  const diff = dueEpochDay - today;
  if (diff < 0) return `${Math.abs(diff)} gün gecikti`;
  if (diff === 0) return 'Son gün bugün!';
  if (diff === 1) return 'Yarın son gün';
  if (diff <= 7) return `${diff} gün kaldı`;
  return formatDateShort(dueEpochDay);
}

export function maskAmount(style: PrivacyMaskStyle, suffix = ' ₺'): string {
  if (style === 'ASTERISKS') return `***${suffix}`;
  if (style === 'LABEL') return 'Gizli';
  return `••••${suffix}`;
}

export function formatCurrency(
  amount: number,
  options?: {
    showDecimals?: boolean;
    privacyMode?: boolean;
    maskStyle?: PrivacyMaskStyle;
    currencySymbol?: string;
  },
): string {
  const symbol = options?.currencySymbol ?? '₺';
  if (options?.privacyMode) {
    const suffix = options.maskStyle === 'LABEL' ? '' : ` ${symbol}`;
    return maskAmount(options.maskStyle ?? 'DOTS', suffix);
  }
  const safe = Number.isFinite(amount) && Math.abs(amount) >= 0.005 ? amount : 0;
  const showDec = options?.showDecimals ?? true;
  const hasCents = Math.abs(safe - Math.trunc(safe)) > 0.005;
  const frac = showDec && hasCents ? 2 : 0;
  const formatted = new Intl.NumberFormat('tr-TR', {
    minimumFractionDigits: frac,
    maximumFractionDigits: frac,
  }).format(safe);
  return `${formatted} ${symbol}`;
}

export function formatCurrencyByCode(
  amount: number,
  currency: LedgerCurrency | GoalCurrency,
  privacyMode = false,
  maskStyle: PrivacyMaskStyle = 'DOTS',
  showDecimals = true,
): string {
  const map: Record<string, string> = {
    TRY: '₺',
    USD: '$',
    EUR: '€',
    GOLD_GRAM: 'gr altın',
    GOLD_QUARTER: 'çeyrek',
  };
  return formatCurrency(amount, {
    showDecimals,
    privacyMode,
    maskStyle,
    currencySymbol: map[currency] ?? '₺',
  });
}

export function formatAssetQuantity(quantity: number, type: SavingsAssetType): string {
  const safe = Number.isFinite(quantity) ? quantity : 0;
  const isWhole = Math.abs(safe - Math.trunc(safe)) < 0.0001;
  const formatted = new Intl.NumberFormat('tr-TR', {
    minimumFractionDigits: 0,
    maximumFractionDigits: isWhole ? 0 : 2,
  }).format(safe);
  if (type === 'USD') return `$${formatted}`;
  if (type === 'EUR') return `€${formatted}`;
  if (type === 'TRY_CASH') return `${formatted} ₺`;
  const unitMap: Record<SavingsAssetType, string> = {
    GOLD_24K: 'gr',
    GOLD_22K: 'gr',
    GOLD_QUARTER: 'adet',
    GOLD_HALF: 'adet',
    GOLD_FULL: 'adet',
    GOLD_REPUBLIC: 'adet',
    GOLD_18K: 'gr',
    GOLD_14K: 'gr',
    JEWELRY_CUSTOM: 'adet',
    SILVER_GRAM: 'gr',
    PLATINUM_GRAM: 'gr',
    USD: '$',
    EUR: '€',
    TRY_CASH: '₺',
  };
  return `${formatted} ${unitMap[type] ?? ''}`.trim();
}

export function round2(val: number): number {
  return Math.round((val + Number.EPSILON) * 100) / 100;
}

/**
 * Pure monthly interest annuity calculation (ZERO KKDF / ZERO BSMV).
 */
export function calculatePureLoanSchedule(
  principalAmount: number,
  monthlyInterestRatePercent: number,
  termMonths: number,
): {
  monthlyInstallment: number;
  totalRepayment: number;
  totalInterest: number;
} {
  const P = Math.max(0, principalAmount);
  const n = Math.max(1, Math.min(360, Math.round(termMonths)));
  const r = Math.max(0, monthlyInterestRatePercent) / 100;
  if (P === 0) {
    return { monthlyInstallment: 0, totalRepayment: 0, totalInterest: 0 };
  }
  if (r < 1e-8) {
    const pmt = round2(P / n);
    return { monthlyInstallment: pmt, totalRepayment: round2(P), totalInterest: 0 };
  }
  const factor = Math.pow(1 + r, n);
  const pmt = round2((P * r * factor) / (factor - 1));
  const totalRepayment = round2(pmt * n);
  const totalInterest = round2(Math.max(0, totalRepayment - P));
  return { monthlyInstallment: pmt, totalRepayment, totalInterest };
}

export interface SimulatedDebtOutcome {
  syncKey: string;
  title: string;
  remainingBalance: number;
  monthlyInterestRate: number;
  baselineMonths: number;
  simulatedMonths: number;
  monthsSaved: number;
  estimatedInterestSaved: number;
}

export interface PayoffSimulationResult {
  totalRemainingDebt: number;
  baselineMonthsRemaining: number;
  simulatedMonthsRemaining: number;
  monthsSaved: number;
  estimatedInterestSaved: number;
  outcomes: SimulatedDebtOutcome[];
}

/**
 * Debt payoff simulator using pure entered monthly interest rate ONLY (ZERO KKDF / BSMV).
 */
export function simulatePayoff(
  debts: FinancialRecordDoc<DebtPayload>[],
  monthlyExtraPayment: number,
  strategy: PayoffStrategy,
): PayoffSimulationResult {
  const today = todayEpochDay();
  const currentYm = currentYearMonth();
  const active = debts
    .filter((d) => !d.deleted && !d.payload.isArchived && d.payload.category !== 'SUBSCRIPTION_BILL')
    .map((doc) => {
      const unpaid = (doc.payload.installments ?? []).filter(
        (i) => !i.isPaid && !i.isAmountPending && i.amount > 0.01,
      );
      const remaining = unpaid.reduce((s, i) => s + i.amount, 0);
      if (remaining <= 0.01 || unpaid.length === 0) return null;
      const maxDue = Math.max(...unpaid.map((i) => i.dueDateEpochDay || today));
      const endYm = yearMonthOf(maxDue);
      const diffMonths = Math.max(
        unpaid.length,
        (endYm.year - currentYm.year) * 12 + (endYm.month - currentYm.month) + 1,
      );
      const avgPmt = Math.max(1, remaining / unpaid.length);
      const ratePct = Math.max(0, doc.payload.monthlyInterestRate ?? 0);
      const r = ratePct / 100;
      let startPrincipal = remaining;
      if (r > 1e-6) {
        const factor = Math.pow(1 + r, unpaid.length);
        if (Number.isFinite(factor) && factor > 1) {
          const pv = (avgPmt * (factor - 1)) / (r * factor);
          startPrincipal = Math.min(remaining, Math.max(1, pv));
        }
      }
      return {
        syncKey: doc.syncKey,
        title: doc.payload.title,
        remaining,
        startPrincipal,
        monthlyRegular: avgPmt,
        ratePct,
        baselineMonthsHint: diffMonths,
      };
    })
    .filter((x): x is NonNullable<typeof x> => x !== null);

  if (active.length === 0) {
    return {
      totalRemainingDebt: 0,
      baselineMonthsRemaining: 0,
      simulatedMonthsRemaining: 0,
      monthsSaved: 0,
      estimatedInterestSaved: 0,
      outcomes: [],
    };
  }

  const runPass = (extra: number, rollover: boolean) => {
    const state = active.map((a) => ({
      syncKey: a.syncKey,
      balance: a.startPrincipal,
      monthlyRegular: a.monthlyRegular,
      rate: a.ratePct / 100,
      payoffMonth: 0,
      interestPaid: 0,
    }));
    let month = 0;
    while (state.some((s) => s.balance > 0.01) && month < 360) {
      month++;
      let freed = Math.max(0, extra);
      for (const s of state) {
        if (s.balance <= 0.01) {
          if (rollover) freed += s.monthlyRegular;
          continue;
        }
        const interest = s.rate > 1e-7 ? s.balance * s.rate : 0;
        s.interestPaid += interest;
        const due = s.balance + interest;
        const paid = Math.min(due, s.monthlyRegular);
        s.balance = Math.max(0, due - paid);
        if (s.balance <= 0.01) {
          s.balance = 0;
          s.payoffMonth = month;
          if (rollover) freed += Math.max(0, s.monthlyRegular - paid);
        }
      }
      while (freed > 0.01) {
        const candidates = state.filter((s) => s.balance > 0.01);
        if (candidates.length === 0) break;
        candidates.sort((a, b) => {
          if (strategy === 'AVALANCHE') {
            return b.rate - a.rate || a.balance - b.balance;
          }
          if (strategy === 'SNOWBALL') {
            return a.balance - b.balance;
          }
          return b.balance - a.balance;
        });
        const target = candidates[0];
        const applied = Math.min(target.balance, freed);
        target.balance -= applied;
        freed -= applied;
        if (target.balance <= 0.01) {
          target.balance = 0;
          target.payoffMonth = month;
        }
      }
    }
    for (const s of state) {
      if (s.payoffMonth === 0) {
        const hint = active.find((a) => a.syncKey === s.syncKey)?.baselineMonthsHint ?? month;
        s.payoffMonth = Math.max(month, hint);
      }
    }
    return {
      payoffMonths: Object.fromEntries(state.map((s) => [s.syncKey, s.payoffMonth])),
      interestPaid: Object.fromEntries(state.map((s) => [s.syncKey, s.interestPaid])),
    };
  };

  const basePass = runPass(0, false);
  const simPass = runPass(monthlyExtraPayment, true);

  const baselineMax = Math.max(...active.map((a) => a.baselineMonthsHint));
  const baseRawMax = Math.max(...Object.values(basePass.payoffMonths));
  const simRawMax = Math.max(...Object.values(simPass.payoffMonths));
  const savedGlobal = Math.max(0, baseRawMax - simRawMax);
  const simMax = Math.max(1, baselineMax - savedGlobal);

  const outcomes: SimulatedDebtOutcome[] = active.map((a) => {
    const baseM = basePass.payoffMonths[a.syncKey] ?? a.baselineMonthsHint;
    const simM = simPass.payoffMonths[a.syncKey] ?? baseM;
    const saved = Math.max(0, baseM - simM);
    const interestSaved = round2(
      Math.max(0, (basePass.interestPaid[a.syncKey] ?? 0) - (simPass.interestPaid[a.syncKey] ?? 0)),
    );
    return {
      syncKey: a.syncKey,
      title: a.title,
      remainingBalance: round2(a.remaining),
      monthlyInterestRate: a.ratePct,
      baselineMonths: a.baselineMonthsHint,
      simulatedMonths: Math.max(1, a.baselineMonthsHint - saved),
      monthsSaved: saved,
      estimatedInterestSaved: interestSaved,
    };
  });

  outcomes.sort((a, b) => {
    if (strategy === 'AVALANCHE') {
      return b.monthlyInterestRate - a.monthlyInterestRate || a.simulatedMonths - b.simulatedMonths;
    }
    return a.simulatedMonths - b.simulatedMonths;
  });

  return {
    totalRemainingDebt: round2(active.reduce((s, a) => s + a.remaining, 0)),
    baselineMonthsRemaining: baselineMax,
    simulatedMonthsRemaining: simMax,
    monthsSaved: Math.max(0, baselineMax - simMax),
    estimatedInterestSaved: round2(outcomes.reduce((s, o) => s + o.estimatedInterestSaved, 0)),
    outcomes,
  };
}

export function extractAppCodeFromLocation(): string {
  const pathMatch = /\/v\/([A-Za-z0-9-]+)/i.exec(window.location.pathname);
  if (pathMatch?.[1]) {
    return normalizeAppCode(pathMatch[1]);
  }
  const params = new URLSearchParams(window.location.search);
  const q = params.get('app') ?? params.get('code') ?? '';
  return q ? normalizeAppCode(q) : '';
}

export function normalizeAppCode(raw: string): string {
  return raw.trim().toUpperCase().replace(/[^A-Z0-9-]/g, '');
}

export function isValidAppCodeFormat(code: string): boolean {
  return /^VP-[A-HJ-NP-Z2-9]{4}-[A-HJ-NP-Z2-9]{4}$/.test(normalizeAppCode(code));
}

export function makeWebSyncKey(prefix: string): string {
  const rand =
    typeof crypto !== 'undefined' && crypto.randomUUID
      ? crypto.randomUUID().replace(/-/g, '').slice(0, 16)
      : Math.random().toString(36).slice(2, 14);
  return `web_${prefix}_${rand}`;
}

export function csvEscape(val: string | number | boolean | null | undefined): string {
  const s = val == null ? '' : String(val);
  if (/[;"\n\r,]/.test(s)) {
    return `"${s.replace(/"/g, '""')}"`;
  }
  return s;
}

export function downloadCsv(filename: string, rows: (string | number | boolean | null | undefined)[][]): void {
  const csv = '\uFEFF' + rows.map((r) => r.map(csvEscape).join(';')).join('\r\n');
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}
