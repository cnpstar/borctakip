import type {
  AccentPalette,
  AppPreferencesDoc,
  AppThemeMode,
  FontScaleOption,
  UiDensity,
} from './types';

export interface PaletteTokens {
  primary: string;
  onPrimary: string;
  primaryContainer: string;
  onPrimaryContainer: string;
  secondary: string;
  onSecondary: string;
  secondaryContainer: string;
  onSecondaryContainer: string;
  tertiary: string;
  onTertiary: string;
  tertiaryContainer: string;
  onTertiaryContainer: string;
  error: string;
  onError: string;
  errorContainer: string;
  onErrorContainer: string;
  bg: string;
  surface: string;
  surfaceVariant: string;
  surfaceHigh: string;
  onSurface: string;
  onSurfaceVariant: string;
  outline: string;
  outlineVariant: string;
  heroStart: string;
  heroEnd: string;
  heroText: string;
  heroSubtext: string;
  paid: string;
  paidContainer: string;
  dueSoon: string;
  dueSoonContainer: string;
  overdue: string;
  overdueContainer: string;
  catLoan: string;
  catOverdraft: string;
  catAdvance: string;
  catCard: string;
  catOther: string;
}

export interface PaletteMeta {
  id: AccentPalette;
  title: string;
  subtitle: string;
  swatchPrimary: string;
  swatchSecondary: string;
  light: PaletteTokens;
  dark: PaletteTokens;
}

const LIGHT_SHARED = {
  tertiary: '#B8700E',
  onTertiary: '#FFFFFF',
  tertiaryContainer: '#FEECC8',
  onTertiaryContainer: '#3A2000',
  error: '#C63838',
  onError: '#FFFFFF',
  errorContainer: '#FCE4E4',
  onErrorContainer: '#5E0F0F',
  surface: '#FFFFFF',
  surfaceHigh: '#F8FBFA',
  onSurface: '#131D1E',
  onSurfaceVariant: '#4B5C5E',
  outline: '#C8D4D1',
  outlineVariant: '#DFE7E5',
  heroText: '#FFFFFF',
  heroSubtext: '#E0F0EE',
  paid: '#158062',
  paidContainer: '#CFF4E6',
  dueSoon: '#B8700E',
  dueSoonContainer: '#FEECC8',
  overdue: '#C63838',
  overdueContainer: '#FCE4E4',
  catOverdraft: '#3E54A3',
  catAdvance: '#C2720A',
  catCard: '#A63A50',
  catOther: '#4F6F52',
};

const DARK_SHARED = {
  tertiary: '#F5BF61',
  onTertiary: '#432600',
  tertiaryContainer: '#5F3A00',
  onTertiaryContainer: '#FEECC8',
  error: '#FF8A84',
  onError: '#5E0E0E',
  errorContainer: '#7B1C1C',
  onErrorContainer: '#FFDAD8',
  onSurface: '#E7F0EE',
  onSurfaceVariant: '#A2B4B6',
  outline: '#39494C',
  outlineVariant: '#263437',
  heroText: '#F3FAFA',
  heroSubtext: '#C2DCDA',
  paid: '#68DFBA',
  paidContainer: '#0D523E',
  dueSoon: '#F5BF61',
  dueSoonContainer: '#5F3A00',
  overdue: '#FF8A84',
  overdueContainer: '#7B1C1C',
  catOverdraft: '#8FA7FF',
  catAdvance: '#F5BF61',
  catCard: '#F38CA1',
  catOther: '#91C496',
};

export const VADE_PALETTES: Record<AccentPalette, PaletteMeta> = {
  PETROL_EMERALD: {
    id: 'PETROL_EMERALD',
    title: 'Petrol & Zümrüt',
    subtitle: 'VadePlan imzası',
    swatchPrimary: '#0E4D4F',
    swatchSecondary: '#158062',
    light: {
      ...LIGHT_SHARED,
      primary: '#0E4D4F',
      onPrimary: '#FFFFFF',
      primaryContainer: '#D0ECEB',
      onPrimaryContainer: '#06292A',
      secondary: '#158062',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#CFF4E6',
      onSecondaryContainer: '#043023',
      bg: '#F3F6F4',
      surfaceVariant: '#E4ECE9',
      heroStart: '#0C4244',
      heroEnd: '#14645C',
      catLoan: '#0E4D4F',
    },
    dark: {
      ...DARK_SHARED,
      primary: '#66D1D4',
      onPrimary: '#003638',
      primaryContainer: '#0A4346',
      onPrimaryContainer: '#BCEFEF',
      secondary: '#68DFBA',
      onSecondary: '#003828',
      secondaryContainer: '#0D523E',
      onSecondaryContainer: '#CFF4E6',
      bg: '#0D1415',
      surface: '#151E20',
      surfaceVariant: '#212E31',
      surfaceHigh: '#1B2628',
      heroStart: '#0E383A',
      heroEnd: '#144E49',
      catLoan: '#66D1D4',
    },
  },
  BOSPHORUS_NAVY: {
    id: 'BOSPHORUS_NAVY',
    title: 'Boğaz Laciverti',
    subtitle: 'Kurumsal bankacılık',
    swatchPrimary: '#1B3A6B',
    swatchSecondary: '#21678C',
    light: {
      ...LIGHT_SHARED,
      primary: '#1B3A6B',
      onPrimary: '#FFFFFF',
      primaryContainer: '#D6E3FA',
      onPrimaryContainer: '#0A1D3D',
      secondary: '#21678C',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#CDE9F8',
      onSecondaryContainer: '#062A3E',
      bg: '#F3F5F9',
      surfaceVariant: '#E3E8F1',
      surfaceHigh: '#F7F9FC',
      heroStart: '#142C54',
      heroEnd: '#234D86',
      catLoan: '#1B3A6B',
    },
    dark: {
      ...DARK_SHARED,
      primary: '#93B8F8',
      onPrimary: '#0B254D',
      primaryContainer: '#18335E',
      onPrimaryContainer: '#D6E3FA',
      secondary: '#7ECBF0',
      onSecondary: '#063249',
      secondaryContainer: '#134663',
      onSecondaryContainer: '#CDE9F8',
      bg: '#0C1018',
      surface: '#141B26',
      surfaceVariant: '#1F2A3A',
      surfaceHigh: '#1A2330',
      heroStart: '#132544',
      heroEnd: '#1D3B69',
      catLoan: '#93B8F8',
    },
  },
  EMERALD_VAULT: {
    id: 'EMERALD_VAULT',
    title: 'Zümrüt Kasa',
    subtitle: 'Varlık & birikim',
    swatchPrimary: '#145A3E',
    swatchSecondary: '#0E7C6B',
    light: {
      ...LIGHT_SHARED,
      primary: '#145A3E',
      onPrimary: '#FFFFFF',
      primaryContainer: '#CDEEDB',
      onPrimaryContainer: '#052E1D',
      secondary: '#0E7C6B',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#C8EFE8',
      onSecondaryContainer: '#03312A',
      bg: '#F2F7F4',
      surfaceVariant: '#E1EDE6',
      heroStart: '#0F4831',
      heroEnd: '#166F52',
      catLoan: '#145A3E',
    },
    dark: {
      ...DARK_SHARED,
      primary: '#72DAA8',
      onPrimary: '#043824',
      primaryContainer: '#104932',
      onPrimaryContainer: '#CDEEDB',
      secondary: '#6AD9C8',
      onSecondary: '#003730',
      secondaryContainer: '#0C4F45',
      onSecondaryContainer: '#C8EFE8',
      bg: '#0D1415',
      surface: '#151E20',
      surfaceVariant: '#212E31',
      surfaceHigh: '#1B2628',
      heroStart: '#0D3A28',
      heroEnd: '#145742',
      catLoan: '#72DAA8',
    },
  },
  BURGUNDY_RESERVE: {
    id: 'BURGUNDY_RESERVE',
    title: 'Bordo Rezerv',
    subtitle: 'Özel bankacılık',
    swatchPrimary: '#7B1E3A',
    swatchSecondary: '#9F5320',
    light: {
      ...LIGHT_SHARED,
      primary: '#7B1E3A',
      onPrimary: '#FFFFFF',
      primaryContainer: '#F9D8E1',
      onPrimaryContainer: '#3E0819',
      secondary: '#9F5320',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#FCE2CE',
      onSecondaryContainer: '#3B1A05',
      bg: '#F8F4F5',
      surfaceVariant: '#EEE4E7',
      surfaceHigh: '#FBF8F9',
      heroStart: '#5D142B',
      heroEnd: '#8C2A45',
      catLoan: '#7B1E3A',
    },
    dark: {
      ...DARK_SHARED,
      primary: '#F29BB3',
      onPrimary: '#4D0C21',
      primaryContainer: '#61172E',
      onPrimaryContainer: '#F9D8E1',
      secondary: '#F1B284',
      onSecondary: '#492206',
      secondaryContainer: '#6B3512',
      onSecondaryContainer: '#FCE2CE',
      bg: '#140E11',
      surface: '#1D1519',
      surfaceVariant: '#2B2025',
      surfaceHigh: '#241B1F',
      heroStart: '#4A1023',
      heroEnd: '#6F2038',
      catLoan: '#F29BB3',
    },
  },
  AMBER_GOLD: {
    id: 'AMBER_GOLD',
    title: 'Altın Kehribar',
    subtitle: 'Altın & emtia',
    swatchPrimary: '#7A4300',
    swatchSecondary: '#8F6510',
    light: {
      ...LIGHT_SHARED,
      primary: '#7A4300',
      onPrimary: '#FFFFFF',
      primaryContainer: '#FCE3C2',
      onPrimaryContainer: '#341A00',
      secondary: '#8F6510',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#FAECCB',
      onSecondaryContainer: '#332100',
      bg: '#F9F6F1',
      surfaceVariant: '#EEE8DC',
      surfaceHigh: '#FCF9F5',
      heroStart: '#5A3100',
      heroEnd: '#94580B',
      catLoan: '#7A4300',
    },
    dark: {
      ...DARK_SHARED,
      primary: '#F5BA70',
      onPrimary: '#422100',
      primaryContainer: '#5D3200',
      onPrimaryContainer: '#FCE3C2',
      secondary: '#E8C46E',
      onSecondary: '#3E2B00',
      secondaryContainer: '#594008',
      onSecondaryContainer: '#FAECCB',
      bg: '#14110D',
      surface: '#1E1913',
      surfaceVariant: '#2D251C',
      surfaceHigh: '#251F17',
      heroStart: '#472600',
      heroEnd: '#704208',
      catLoan: '#F5BA70',
    },
  },
  OBSIDIAN_GRAPHITE: {
    id: 'OBSIDIAN_GRAPHITE',
    title: 'Obsidyen Grafit',
    subtitle: 'Minimal monokrom',
    swatchPrimary: '#2F3B46',
    swatchSecondary: '#4B6073',
    light: {
      ...LIGHT_SHARED,
      primary: '#2F3B46',
      onPrimary: '#FFFFFF',
      primaryContainer: '#DAE2EA',
      onPrimaryContainer: '#141C24',
      secondary: '#4B6073',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#E0E8F0',
      onSecondaryContainer: '#1B2732',
      bg: '#F4F5F7',
      surfaceVariant: '#E5E8EC',
      surfaceHigh: '#F9FAFB',
      heroStart: '#222B33',
      heroEnd: '#3B4A58',
      catLoan: '#2F3B46',
    },
    dark: {
      ...DARK_SHARED,
      primary: '#B5C4D4',
      onPrimary: '#1B252E',
      primaryContainer: '#2A3642',
      onPrimaryContainer: '#DAE2EA',
      secondary: '#9EB3C7',
      onSecondary: '#182532',
      secondaryContainer: '#324252',
      onSecondaryContainer: '#E0E8F0',
      bg: '#0E1013',
      surface: '#171A1E',
      surfaceVariant: '#23282E',
      surfaceHigh: '#1D2126',
      heroStart: '#1A2229',
      heroEnd: '#2C3945',
      catLoan: '#B5C4D4',
    },
  },
};

export const PALETTE_LIST: PaletteMeta[] = [
  VADE_PALETTES.PETROL_EMERALD,
  VADE_PALETTES.BOSPHORUS_NAVY,
  VADE_PALETTES.EMERALD_VAULT,
  VADE_PALETTES.BURGUNDY_RESERVE,
  VADE_PALETTES.AMBER_GOLD,
  VADE_PALETTES.OBSIDIAN_GRAPHITE,
];

export const DENSITY_SPACING: Record<
  UiDensity,
  { label: string; subtitle: string; cardPad: string; gap: string; sectionGap: string }
> = {
  COMPACT: {
    label: 'Kompakt',
    subtitle: 'Daha fazla bilgi',
    cardPad: '14px',
    gap: '10px',
    sectionGap: '14px',
  },
  STANDARD: {
    label: 'Standart',
    subtitle: 'Dengeli görünüm',
    cardPad: '18px',
    gap: '12px',
    sectionGap: '20px',
  },
  SPACIOUS: {
    label: 'Ferah',
    subtitle: 'Geniş boşluklar',
    cardPad: '22px',
    gap: '16px',
    sectionGap: '26px',
  },
};

export const FONT_SCALE_META: Record<FontScaleOption, { label: string; scale: number }> = {
  SMALL: { label: '%90', scale: 0.9 },
  STANDARD: { label: '%100', scale: 1.0 },
  LARGE: { label: '%112', scale: 1.12 },
  EXTRA_LARGE: { label: '%125', scale: 1.25 },
};

export const THEME_MODE_LABELS: Record<AppThemeMode, string> = {
  SYSTEM: 'Sistem',
  LIGHT: 'Açık',
  DARK: 'Koyu',
  AMOLED: 'AMOLED',
};

export function resolveIsDark(mode: AppThemeMode, systemPrefersDark: boolean): boolean {
  if (mode === 'SYSTEM') return systemPrefersDark;
  return mode === 'DARK' || mode === 'AMOLED';
}

export function applyThemeToDocument(
  prefs: Pick<AppPreferencesDoc, 'themeMode' | 'accentPalette' | 'uiDensity' | 'fontScale'>,
  systemPrefersDark: boolean,
): void {
  const root = document.documentElement;
  const isDark = resolveIsDark(prefs.themeMode, systemPrefersDark);
  const isAmoled = prefs.themeMode === 'AMOLED';
  const palette = VADE_PALETTES[prefs.accentPalette] ?? VADE_PALETTES.PETROL_EMERALD;
  const base = isDark ? palette.dark : palette.light;

  const t: PaletteTokens = isAmoled
    ? {
        ...base,
        bg: '#000000',
        surface: '#0A0D0E',
        surfaceVariant: '#141A1C',
        surfaceHigh: '#101517',
        outline: '#2B363A',
        outlineVariant: '#1D2629',
      }
    : base;

  const density = DENSITY_SPACING[prefs.uiDensity] ?? DENSITY_SPACING.STANDARD;
  const fontScale = FONT_SCALE_META[prefs.fontScale]?.scale ?? 1.0;

  root.style.colorScheme = isDark ? 'dark' : 'light';
  root.dataset.theme = isAmoled ? 'amoled' : isDark ? 'dark' : 'light';
  root.dataset.palette = prefs.accentPalette;

  const vars: Record<string, string> = {
    '--primary': t.primary,
    '--on-primary': t.onPrimary,
    '--primary-container': t.primaryContainer,
    '--on-primary-container': t.onPrimaryContainer,
    '--secondary': t.secondary,
    '--on-secondary': t.onSecondary,
    '--secondary-container': t.secondaryContainer,
    '--on-secondary-container': t.onSecondaryContainer,
    '--tertiary': t.tertiary,
    '--on-tertiary': t.onTertiary,
    '--tertiary-container': t.tertiaryContainer,
    '--on-tertiary-container': t.onTertiaryContainer,
    '--error': t.error,
    '--on-error': t.onError,
    '--error-container': t.errorContainer,
    '--on-error-container': t.onErrorContainer,
    '--bg': t.bg,
    '--surface': t.surface,
    '--surface-variant': t.surfaceVariant,
    '--surface-high': t.surfaceHigh,
    '--on-surface': t.onSurface,
    '--on-surface-variant': t.onSurfaceVariant,
    '--outline': t.outline,
    '--outline-variant': t.outlineVariant,
    '--hero-start': t.heroStart,
    '--hero-end': t.heroEnd,
    '--hero-text': t.heroText,
    '--hero-subtext': t.heroSubtext,
    '--paid': t.paid,
    '--paid-container': t.paidContainer,
    '--due-soon': t.dueSoon,
    '--due-soon-container': t.dueSoonContainer,
    '--overdue': t.overdue,
    '--overdue-container': t.overdueContainer,
    '--cat-loan': t.catLoan,
    '--cat-overdraft': t.catOverdraft,
    '--cat-advance': t.catAdvance,
    '--cat-card': t.catCard,
    '--cat-other': t.catOther,
    '--card-pad': density.cardPad,
    '--item-gap': density.gap,
    '--section-gap': density.sectionGap,
    '--font-scale': String(fontScale),
  };

  for (const [k, v] of Object.entries(vars)) {
    root.style.setProperty(k, v);
  }

  const themeMeta = document.querySelector('meta[name="theme-color"]');
  if (themeMeta) {
    themeMeta.setAttribute('content', isAmoled ? '#000000' : t.heroStart);
  }
}
