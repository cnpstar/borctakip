export type AppThemeMode = 'SYSTEM' | 'LIGHT' | 'DARK' | 'AMOLED';

export type AccentPalette =
  | 'PETROL_EMERALD'
  | 'BOSPHORUS_NAVY'
  | 'EMERALD_VAULT'
  | 'BURGUNDY_RESERVE'
  | 'AMBER_GOLD'
  | 'OBSIDIAN_GRAPHITE';

export type UiDensity = 'COMPACT' | 'STANDARD' | 'SPACIOUS';

export type FontScaleOption = 'SMALL' | 'STANDARD' | 'LARGE' | 'EXTRA_LARGE';

export type PrivacyMaskStyle = 'DOTS' | 'ASTERISKS' | 'LABEL';

export type PayoffStrategy = 'AVALANCHE' | 'SNOWBALL' | 'LARGEST_FIRST';

export type EntityType = 'DEBT' | 'POLICY' | 'INCOME' | 'ASSET' | 'GOAL' | 'LEDGER';

export type AppTab = 'HOME' | 'FINANCE' | 'SCHEDULE' | 'GOALS' | 'REPORTS';

export type FinanceSegment = 'DEBTS' | 'INCOMES' | 'ASSETS' | 'POLICIES' | 'PEOPLE';

export type DebtCategory =
  | 'LOAN'
  | 'OVERDRAFT'
  | 'CREDIT_CARD'
  | 'CASH_ADVANCE'
  | 'SUBSCRIPTION_BILL'
  | 'OTHER';

export type PlanType = 'INSTALLMENT' | 'SINGLE_DEADLINE' | 'MONTHLY_RECURRING';

export type IncomeCategory = 'SALARY' | 'RENT' | 'FREELANCE' | 'INVESTMENT' | 'BONUS' | 'OTHER';

export type IncomeFrequency = 'MONTHLY_RECURRING' | 'ONE_TIME';

export type SavingsAssetType =
  | 'GOLD_24K'
  | 'GOLD_22K'
  | 'GOLD_QUARTER'
  | 'GOLD_HALF'
  | 'GOLD_FULL'
  | 'GOLD_REPUBLIC'
  | 'GOLD_18K'
  | 'GOLD_14K'
  | 'JEWELRY_CUSTOM'
  | 'SILVER_GRAM'
  | 'PLATINUM_GRAM'
  | 'USD'
  | 'EUR'
  | 'TRY_CASH';

export type AnnualExpenseCategory =
  | 'TRAFFIC_INSURANCE'
  | 'KASKO'
  | 'DASK'
  | 'HOME_FIRE_INSURANCE'
  | 'INSPECTION'
  | 'MTV'
  | 'ANNUAL_SUBSCRIPTION'
  | 'OTHER';

export type AnnualRecurrence = 'YEARLY' | 'SEMI_ANNUAL';

export type GoalCurrency = 'TRY' | 'USD' | 'EUR';

export type LedgerDirection = 'RECEIVABLE' | 'PAYABLE';

export type LedgerCurrency = 'TRY' | 'USD' | 'EUR' | 'GOLD_GRAM' | 'GOLD_QUARTER';

export interface InstallmentPayload {
  installmentNumber: number;
  totalInstallments: number;
  amount: number;
  dueDateEpochDay: number;
  isPaid: boolean;
  paidAtMillis?: number | null;
  isAmountPending?: boolean;
}

export interface DebtPayload {
  title: string;
  institution?: string;
  category: DebtCategory;
  planType: PlanType;
  totalAmount: number;
  installmentCount: number;
  firstDueDateEpochDay: number;
  maturityDateEpochDay: number;
  reminderDaysBefore?: number;
  isAutoPay?: boolean;
  tags?: string;
  notes?: string;
  principalAmount?: number;
  monthlyInterestRate?: number;
  originalTermMonths?: number;
  priorPaidInstallments?: number;
  isArchived?: boolean;
  archivedAtEpochDay?: number | null;
  renewalPolicyType?: string;
  renewalDateEpochDay?: number | null;
  renewalWarningDaysBefore?: number;
  createdAtMillis?: number;
  installments: InstallmentPayload[];
}

export interface PolicyPayload {
  title: string;
  category: AnnualExpenseCategory;
  recurrence: AnnualRecurrence;
  amount: number;
  nextDueDateEpochDay: number;
  warningDaysBefore?: number;
  tags?: string;
  notes?: string;
  installmentCount?: number;
  companyName?: string;
  createdAtMillis?: number;
}

export interface IncomePayload {
  title: string;
  source?: string;
  category: IncomeCategory;
  frequency: IncomeFrequency;
  amount: number;
  dateEpochDay: number;
  isActive: boolean;
  notes?: string;
  createdAtMillis?: number;
}

export interface AssetPayload {
  title: string;
  assetType: SavingsAssetType;
  quantity: number;
  purchaseUnitPriceTry?: number | null;
  customUnitPriceTry?: number | null;
  locationOrCustody?: string;
  notes?: string;
  createdAtMillis?: number;
}

export interface GoalPayload {
  title: string;
  currency: GoalCurrency;
  targetAmount: number;
  currentAmount: number;
  targetDateEpochDay?: number | null;
  notes?: string;
  createdAtMillis?: number;
}

export interface LedgerPayload {
  personName: string;
  direction: LedgerDirection;
  currency: LedgerCurrency;
  amount: number;
  dueDateEpochDay?: number | null;
  isSettled: boolean;
  notes?: string;
  createdAtMillis?: number;
}

export type AnyRecordPayload =
  | DebtPayload
  | PolicyPayload
  | IncomePayload
  | AssetPayload
  | GoalPayload
  | LedgerPayload;

export interface FinancialRecordDoc<T = AnyRecordPayload> {
  docId: string;
  ownerId: string;
  appCode: string;
  syncKey: string;
  entityType: EntityType;
  payload: T;
  deleted: boolean;
  source: 'android' | 'web';
  updatedAtMs: number;
}

export interface ModuleVisibility {
  showPersonalLedger: boolean;
  showSavingsAssets: boolean;
  showAnnualExpenses: boolean;
}

export interface AppPreferencesDoc {
  ownerId?: string;
  appCode?: string;
  themeMode: AppThemeMode;
  accentPalette: AccentPalette;
  uiDensity: UiDensity;
  fontScale: FontScaleOption;
  showDecimals: boolean;
  privacyMode: boolean;
  privacyMaskStyle: PrivacyMaskStyle;
  moduleVisibility: ModuleVisibility;
  source?: 'android' | 'web';
  updatedAtMs?: number;
}

export const DEFAULT_PREFERENCES: AppPreferencesDoc = {
  themeMode: 'SYSTEM',
  accentPalette: 'PETROL_EMERALD',
  uiDensity: 'STANDARD',
  fontScale: 'STANDARD',
  showDecimals: true,
  privacyMode: false,
  privacyMaskStyle: 'DOTS',
  moduleVisibility: {
    showPersonalLedger: true,
    showSavingsAssets: true,
    showAnnualExpenses: true,
  },
};

export interface VaultLinkDoc {
  ownerId: string;
  appCode: string;
  linkedEmail?: string;
  revoked: boolean;
  totpVerifiedUntilMs: number;
}

export const DEBT_CATEGORY_META: Record<
  DebtCategory,
  { label: string; shortLabel: string; defaultPlanType: PlanType; colorVar: string }
> = {
  LOAN: {
    label: 'Kredi',
    shortLabel: 'Kredi',
    defaultPlanType: 'INSTALLMENT',
    colorVar: 'var(--cat-loan)',
  },
  OVERDRAFT: {
    label: 'Ek Hesap (KMH)',
    shortLabel: 'Ek Hesap',
    defaultPlanType: 'INSTALLMENT',
    colorVar: 'var(--cat-overdraft)',
  },
  CREDIT_CARD: {
    label: 'Kredi Kartı',
    shortLabel: 'Kredi Kartı',
    defaultPlanType: 'MONTHLY_RECURRING',
    colorVar: 'var(--cat-card)',
  },
  CASH_ADVANCE: {
    label: 'Nakit Avans',
    shortLabel: 'Nakit Avans',
    defaultPlanType: 'INSTALLMENT',
    colorVar: 'var(--cat-advance)',
  },
  SUBSCRIPTION_BILL: {
    label: 'Fatura / Abonelik',
    shortLabel: 'Fatura',
    defaultPlanType: 'MONTHLY_RECURRING',
    colorVar: 'var(--cat-other)',
  },
  OTHER: {
    label: 'Diğer Borç',
    shortLabel: 'Diğer',
    defaultPlanType: 'SINGLE_DEADLINE',
    colorVar: 'var(--cat-other)',
  },
};

export const PLAN_TYPE_LABELS: Record<PlanType, string> = {
  INSTALLMENT: 'Taksitli Vade',
  SINGLE_DEADLINE: 'Tek Ödeme',
  MONTHLY_RECURRING: 'Aylık Döngü',
};

export const INCOME_CATEGORY_META: Record<
  IncomeCategory,
  { label: string; defaultFrequency: IncomeFrequency }
> = {
  SALARY: { label: 'Maaş', defaultFrequency: 'MONTHLY_RECURRING' },
  RENT: { label: 'Kira Geliri', defaultFrequency: 'MONTHLY_RECURRING' },
  FREELANCE: { label: 'Ek İş / Freelance', defaultFrequency: 'ONE_TIME' },
  INVESTMENT: { label: 'Yatırım / Temettü', defaultFrequency: 'MONTHLY_RECURRING' },
  BONUS: { label: 'Prim / İkramiye', defaultFrequency: 'ONE_TIME' },
  OTHER: { label: 'Diğer Gelir', defaultFrequency: 'ONE_TIME' },
};

export const ASSET_TYPE_META: Record<
  SavingsAssetType,
  { label: string; shortLabel: string; unit: string; group: 'Altın' | 'Mücevher' | 'Maden' | 'Döviz/TL' }
> = {
  GOLD_24K: { label: '24 Ayar Has Altın', shortLabel: '24K Altın', unit: 'gr', group: 'Altın' },
  GOLD_22K: { label: '22 Ayar Altın (Bilezik)', shortLabel: '22K Altın', unit: 'gr', group: 'Altın' },
  GOLD_QUARTER: { label: 'Çeyrek Altın', shortLabel: 'Çeyrek', unit: 'adet', group: 'Altın' },
  GOLD_HALF: { label: 'Yarım Altın', shortLabel: 'Yarım', unit: 'adet', group: 'Altın' },
  GOLD_FULL: { label: 'Tam Altın', shortLabel: 'Tam', unit: 'adet', group: 'Altın' },
  GOLD_REPUBLIC: { label: 'Cumhuriyet / Ata Altın', shortLabel: 'Cumhuriyet', unit: 'adet', group: 'Altın' },
  GOLD_18K: { label: '18 Ayar Altın / Takı', shortLabel: '18K Takı', unit: 'gr', group: 'Mücevher' },
  GOLD_14K: { label: '14 Ayar Altın / Takı', shortLabel: '14K Takı', unit: 'gr', group: 'Mücevher' },
  JEWELRY_CUSTOM: { label: 'Mücevher / Pırlanta (Özel)', shortLabel: 'Mücevher', unit: 'adet', group: 'Mücevher' },
  SILVER_GRAM: { label: 'Gümüş (Gram)', shortLabel: 'Gümüş', unit: 'gr', group: 'Maden' },
  PLATINUM_GRAM: { label: 'Platin (Gram)', shortLabel: 'Platin', unit: 'gr', group: 'Maden' },
  USD: { label: 'Amerikan Doları (USD)', shortLabel: 'USD', unit: '$', group: 'Döviz/TL' },
  EUR: { label: 'Euro (EUR)', shortLabel: 'EUR', unit: '€', group: 'Döviz/TL' },
  TRY_CASH: { label: 'TL Nakit / Mevduat / Fon', shortLabel: 'TL Nakit', unit: '₺', group: 'Döviz/TL' },
};

export const POLICY_CATEGORY_META: Record<
  AnnualExpenseCategory,
  {
    label: string;
    shortLabel: string;
    legalDays: number;
    defaultRecurrence: AnnualRecurrence;
    defaultTag: string;
    ruleSummary: string;
  }
> = {
  TRAFFIC_INSURANCE: {
    label: 'Zorunlu Trafik Sigortası',
    shortLabel: 'Trafik',
    legalDays: 14,
    defaultRecurrence: 'YEARLY',
    defaultTag: 'Araba',
    ruleSummary: 'Bitişten en erken 14 gün önce yenilenebilir; gecikmede sürprim uygulanır.',
  },
  KASKO: {
    label: 'Kasko Sigortası',
    shortLabel: 'Kasko',
    legalDays: 30,
    defaultRecurrence: 'YEARLY',
    defaultTag: 'Araba',
    ruleSummary: 'Bitişten en erken 30 gün önce gün kaybı olmadan yenilenebilir.',
  },
  DASK: {
    label: 'DASK (Zorunlu Deprem)',
    shortLabel: 'DASK',
    legalDays: 60,
    defaultRecurrence: 'YEARLY',
    defaultTag: 'Ev',
    ruleSummary: 'Bitişten en erken 60 gün önce yenilenebilir; %20 indirim korunur.',
  },
  HOME_FIRE_INSURANCE: {
    label: 'Konut / Yangın Sigortası',
    shortLabel: 'Konut/Yangın',
    legalDays: 30,
    defaultRecurrence: 'YEARLY',
    defaultTag: 'Ev',
    ruleSummary: 'Bitişten en erken 30 gün önce teminat bedelleri güncellenerek yenilenebilir.',
  },
  INSPECTION: {
    label: 'Araç Muayenesi (TÜVTÜRK)',
    shortLabel: 'Muayene',
    legalDays: 30,
    defaultRecurrence: 'YEARLY',
    defaultTag: 'Araba',
    ruleSummary: 'Geçerlilik bitimine yaklaşık 30 gün kala randevu takvimi açılır.',
  },
  MTV: {
    label: 'MTV (Motorlu Taşıtlar)',
    shortLabel: 'MTV',
    legalDays: 30,
    defaultRecurrence: 'SEMI_ANNUAL',
    defaultTag: 'Araba',
    ruleSummary: 'Yılda 2 taksit halinde Ocak ve Temmuz dönemlerinde ödenir.',
  },
  ANNUAL_SUBSCRIPTION: {
    label: 'Yıllık Abonelik',
    shortLabel: 'Abonelik',
    legalDays: 15,
    defaultRecurrence: 'YEARLY',
    defaultTag: 'Teknoloji',
    ruleSummary: 'Otomatik yenilemeden 15 gün önce uyarı verilir.',
  },
  OTHER: {
    label: 'Diğer Yıllık Gider',
    shortLabel: 'Diğer',
    legalDays: 15,
    defaultRecurrence: 'YEARLY',
    defaultTag: 'Ev',
    ruleSummary: 'Yenileme tarihinden 15 gün önce erken uyarı verir.',
  },
};

export const LEDGER_CURRENCY_META: Record<
  LedgerCurrency,
  { label: string; symbol: string }
> = {
  TRY: { label: 'Türk Lirası (₺)', symbol: '₺' },
  USD: { label: 'ABD Doları ($)', symbol: '$' },
  EUR: { label: 'Euro (€)', symbol: '€' },
  GOLD_GRAM: { label: 'Gram Altın', symbol: 'gr' },
  GOLD_QUARTER: { label: 'Çeyrek Altın', symbol: 'çeyrek' },
};

export const GOAL_CURRENCY_META: Record<GoalCurrency, { label: string; symbol: string }> = {
  TRY: { label: 'TL (₺)', symbol: '₺' },
  USD: { label: 'Dolar ($)', symbol: '$' },
  EUR: { label: 'Euro (€)', symbol: '€' },
};

export const PRESET_TAGS = ['Ev', 'Araba', 'Eğitim', 'Sağlık', 'İş', 'Aile', 'Teknoloji'];

export const FAVORITE_INSTITUTIONS = [
  'Garanti BBVA',
  'İş Bankası',
  'Yapı Kredi',
  'Akbank',
  'Ziraat Bankası',
  'QNB',
  'Enpara',
  'VakıfBank',
];

export const PAYOFF_STRATEGY_META: Record<
  PayoffStrategy,
  { label: string; desc: string }
> = {
  AVALANCHE: {
    label: 'Çığ (Yüksek Faiz Önce)',
    desc: 'Aylık faiz oranı en yüksek borcu önce kapatarak toplam maliyeti azaltır.',
  },
  SNOWBALL: {
    label: 'Kartopu (Küçükten Büyüğe)',
    desc: 'Önce en küçük bakiyeli borcu bitirip açılan bütçeyi diğerine aktarır.',
  },
  LARGEST_FIRST: {
    label: 'Büyük Bakiye Önce',
    desc: 'En büyük toplam borç yükünü önce eritmeye odaklanır.',
  },
};
