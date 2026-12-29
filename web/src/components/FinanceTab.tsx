import { useMemo, useState } from 'react';
import {
  Check,
  ChevronDown,
  ChevronUp,
  Coins,
  CreditCard,
  Pencil,
  Plus,
  RefreshCw,
  RotateCcw,
  Search,
  ShieldAlert,
  Trash2,
  TrendingUp,
  Users,
} from 'lucide-react';
import {
  formatAssetQuantity,
  formatCurrency,
  formatCurrencyByCode,
  formatDateShort,
  formatRelativeDue,
  todayEpochDay,
} from '../lib/format';
import {
  ASSET_TYPE_META,
  DEBT_CATEGORY_META,
  INCOME_CATEGORY_META,
  PLAN_TYPE_LABELS,
  POLICY_CATEGORY_META,
  type AppPreferencesDoc,
  type AssetPayload,
  type DebtPayload,
  type FinanceSegment,
  type FinancialRecordDoc,
  type IncomePayload,
  type LedgerPayload,
  type PolicyPayload,
} from '../types';

interface FinanceTabProps {
  segment: FinanceSegment;
  onChangeSegment: (seg: FinanceSegment) => void;
  prefs: AppPreferencesDoc;
  debts: FinancialRecordDoc<DebtPayload>[];
  incomes: FinancialRecordDoc<IncomePayload>[];
  assets: FinancialRecordDoc<AssetPayload>[];
  policies: FinancialRecordDoc<PolicyPayload>[];
  ledgers: FinancialRecordDoc<LedgerPayload>[];
  onAdd: (type: 'DEBT' | 'INCOME' | 'ASSET' | 'POLICY' | 'LEDGER') => void;
  onEdit: (record: FinancialRecordDoc) => void;
  onDelete: (record: FinancialRecordDoc) => void;
  onToggleInstallmentPaid: (debtDoc: FinancialRecordDoc<DebtPayload>, instIndex: number) => void;
  onToggleIncomeActive: (incomeDoc: FinancialRecordDoc<IncomePayload>) => void;
  onRenewPolicy: (policyDoc: FinancialRecordDoc<PolicyPayload>) => void;
  onToggleLedgerSettled: (ledgerDoc: FinancialRecordDoc<LedgerPayload>) => void;
}

export function FinanceTab({
  segment,
  onChangeSegment,
  prefs,
  debts,
  incomes,
  assets,
  policies,
  ledgers,
  onAdd,
  onEdit,
  onDelete,
  onToggleInstallmentPaid,
  onToggleIncomeActive,
  onRenewPolicy,
  onToggleLedgerSettled,
}: FinanceTabProps) {
  const today = todayEpochDay();
  const [search, setSearch] = useState('');
  const [debtFilter, setDebtFilter] = useState<'ACTIVE' | 'OVERDUE' | 'PAID' | 'ALL'>('ACTIVE');
  const [ledgerFilter, setLedgerFilter] = useState<'ALL' | 'OPEN' | 'RECEIVABLE' | 'PAYABLE'>('OPEN');
  const [expandedDebtKey, setExpandedDebtKey] = useState<string | null>(null);

  const fmt = (val: number) =>
    formatCurrency(val, {
      showDecimals: prefs.showDecimals,
      privacyMode: prefs.privacyMode,
      maskStyle: prefs.privacyMaskStyle,
    });

  const segments: { id: FinanceSegment; label: string; icon: React.ReactNode; visible: boolean }[] = [
    { id: 'DEBTS', label: 'Borçlar', icon: <CreditCard size={15} />, visible: true },
    { id: 'INCOMES', label: 'Gelirler', icon: <TrendingUp size={15} />, visible: true },
    {
      id: 'ASSETS',
      label: 'Varlıklar',
      icon: <Coins size={15} />,
      visible: prefs.moduleVisibility.showSavingsAssets,
    },
    {
      id: 'POLICIES',
      label: 'Sigorta',
      icon: <ShieldAlert size={15} />,
      visible: prefs.moduleVisibility.showAnnualExpenses,
    },
    {
      id: 'PEOPLE',
      label: 'Kişiler',
      icon: <Users size={15} />,
      visible: prefs.moduleVisibility.showPersonalLedger,
    },
  ];

  const q = search.trim().toLocaleLowerCase('tr-TR');

  const filteredDebts = useMemo(() => {
    return debts
      .filter((d) => !d.deleted)
      .filter((d) => {
        const insts = d.payload.installments ?? [];
        const hasUnpaid = insts.some((i) => !i.isPaid);
        const hasOverdue = insts.some((i) => !i.isPaid && i.dueDateEpochDay < today);
        if (debtFilter === 'ACTIVE' && (d.payload.isArchived || !hasUnpaid)) return false;
        if (debtFilter === 'OVERDUE' && !hasOverdue) return false;
        if (debtFilter === 'PAID' && (hasUnpaid || d.payload.isArchived === false && insts.length === 0))
          return false;
        if (q) {
          const hay = `${d.payload.title} ${d.payload.institution ?? ''} ${d.payload.tags ?? ''}`.toLocaleLowerCase('tr-TR');
          if (!hay.includes(q)) return false;
        }
        return true;
      })
      .sort((a, b) => {
        const aNext = (a.payload.installments ?? []).find((i) => !i.isPaid)?.dueDateEpochDay ?? 999999;
        const bNext = (b.payload.installments ?? []).find((i) => !i.isPaid)?.dueDateEpochDay ?? 999999;
        return aNext - bNext;
      });
  }, [debts, debtFilter, q, today]);

  const filteredIncomes = incomes
    .filter((i) => !i.deleted)
    .filter((i) => !q || `${i.payload.title} ${i.payload.source ?? ''}`.toLocaleLowerCase('tr-TR').includes(q))
    .sort((a, b) => Number(b.payload.isActive) - Number(a.payload.isActive));

  const filteredAssets = assets
    .filter((a) => !a.deleted)
    .filter((a) => !q || `${a.payload.title} ${a.payload.locationOrCustody ?? ''}`.toLocaleLowerCase('tr-TR').includes(q));

  const filteredPolicies = policies
    .filter((p) => !p.deleted)
    .filter((p) => !q || `${p.payload.title} ${p.payload.companyName ?? ''}`.toLocaleLowerCase('tr-TR').includes(q))
    .sort((a, b) => a.payload.nextDueDateEpochDay - b.payload.nextDueDateEpochDay);

  const filteredLedgers = ledgers
    .filter((l) => !l.deleted)
    .filter((l) => {
      if (ledgerFilter === 'OPEN' && l.payload.isSettled) return false;
      if (ledgerFilter === 'RECEIVABLE' && l.payload.direction !== 'RECEIVABLE') return false;
      if (ledgerFilter === 'PAYABLE' && l.payload.direction !== 'PAYABLE') return false;
      if (q && !`${l.payload.personName} ${l.payload.notes ?? ''}`.toLocaleLowerCase('tr-TR').includes(q))
        return false;
      return true;
    })
    .sort((a, b) => Number(a.payload.isSettled) - Number(b.payload.isSettled));

  const addTypeMap: Record<FinanceSegment, 'DEBT' | 'INCOME' | 'ASSET' | 'POLICY' | 'LEDGER'> = {
    DEBTS: 'DEBT',
    INCOMES: 'INCOME',
    ASSETS: 'ASSET',
    POLICIES: 'POLICY',
    PEOPLE: 'LEDGER',
  };

  const addLabelMap: Record<FinanceSegment, string> = {
    DEBTS: 'Borç Ekle',
    INCOMES: 'Gelir Ekle',
    ASSETS: 'Varlık Ekle',
    POLICIES: 'Sigorta Ekle',
    PEOPLE: 'Kişi Ekle',
  };

  return (
    <div className="stack" style={{ gap: 'var(--section-gap)' }}>
      {/* Segment Switcher */}
      <div className="segment-bar" role="tablist" aria-label="Finans bölümleri">
        {segments
          .filter((s) => s.visible)
          .map((s) => (
            <button
              key={s.id}
              type="button"
              role="tab"
              aria-selected={segment === s.id}
              className={`segment-btn ${segment === s.id ? 'active' : ''}`}
              onClick={() => {
                onChangeSegment(s.id);
                setSearch('');
              }}
            >
              {s.icon}
              {s.label}
            </button>
          ))}
      </div>

      {/* Search & Add Row */}
      <div className="row-wrap" style={{ justifyContent: 'space-between' }}>
        <div className="search-box">
          <Search size={16} />
          <input
            type="search"
            className="input"
            placeholder="Ara..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            aria-label="Kayıtlarda ara"
          />
        </div>
        <button
          type="button"
          className="btn btn-primary"
          onClick={() => onAdd(addTypeMap[segment])}
        >
          <Plus size={17} />
          {addLabelMap[segment]}
        </button>
      </div>

      {/* ==================== DEBTS ==================== */}
      {segment === 'DEBTS' ? (
        <div className="stack">
          <div className="filter-pills">
            {(
              [
                ['ACTIVE', 'Aktif'],
                ['OVERDUE', 'Geciken'],
                ['PAID', 'Ödenmiş'],
                ['ALL', 'Tümü'],
              ] as const
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                className={`filter-pill ${debtFilter === id ? 'active' : ''}`}
                onClick={() => setDebtFilter(id)}
              >
                {label}
              </button>
            ))}
          </div>

          {filteredDebts.length === 0 ? (
            <div className="card empty-state">
              <CreditCard size={30} />
              <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>Borç kaydı bulunamadı</div>
              <div style={{ fontSize: '0.84rem' }}>
                Yeni bir kredi, kredi kartı veya fatura ekleyerek başlayabilirsiniz.
              </div>
            </div>
          ) : (
            filteredDebts.map((doc) => {
              const d = doc.payload;
              const cat = DEBT_CATEGORY_META[d.category] ?? DEBT_CATEGORY_META.OTHER;
              const insts = d.installments ?? [];
              const paidTotal = insts.filter((i) => i.isPaid).reduce((s, i) => s + i.amount, 0);
              const totalPlanned = insts.reduce((s, i) => s + i.amount, 0) || d.totalAmount;
              const remaining = Math.max(0, totalPlanned - paidTotal);
              const pct = totalPlanned > 0 ? Math.min(100, (paidTotal / totalPlanned) * 100) : 0;
              const nextUnpaid = insts.find((i) => !i.isPaid);
              const isOverdue = insts.some((i) => !i.isPaid && i.dueDateEpochDay < today);
              const isExpanded = expandedDebtKey === doc.syncKey;

              return (
                <article key={doc.syncKey} className="card stack" style={{ gap: 12 }}>
                  <div className="row-between" style={{ alignItems: 'flex-start' }}>
                    <div className="list-item-main">
                      <div
                        className="item-icon"
                        style={{
                          background: `color-mix(in srgb, ${cat.colorVar} 16%, transparent)`,
                          color: cat.colorVar,
                        }}
                      >
                        <CreditCard size={20} />
                      </div>
                      <div style={{ minWidth: 0 }}>
                        <div className="row-wrap" style={{ gap: 6 }}>
                          <span className="item-title">{d.title}</span>
                          {d.isAutoPay ? <span className="chip chip-primary">Otomatik</span> : null}
                          {isOverdue ? <span className="chip chip-overdue">Gecikmiş</span> : null}
                        </div>
                        <div className="item-meta">
                          <span>{cat.label}</span>
                          {d.institution ? <span>&middot; {d.institution}</span> : null}
                          <span>&middot; {PLAN_TYPE_LABELS[d.planType]}</span>
                          {d.monthlyInterestRate && d.monthlyInterestRate > 0 ? (
                            <span className="chip chip-neutral mono">
                              %{d.monthlyInterestRate.toFixed(2).replace('.', ',')} / ay
                            </span>
                          ) : null}
                        </div>
                      </div>
                    </div>

                    <div className="row-wrap" style={{ gap: 6 }}>
                      <button
                        type="button"
                        className="icon-btn icon-btn-sm"
                        aria-label="Düzenle"
                        onClick={() => onEdit(doc)}
                      >
                        <Pencil size={15} />
                      </button>
                      <button
                        type="button"
                        className="icon-btn icon-btn-sm"
                        aria-label="Sil"
                        onClick={() => onDelete(doc)}
                      >
                        <Trash2 size={15} style={{ color: 'var(--overdue)' }} />
                      </button>
                    </div>
                  </div>

                  <div className="grid-3" style={{ gap: 10 }}>
                    <div>
                      <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>Kalan</div>
                      <div className="num" style={{ fontWeight: 700, fontSize: '1rem' }}>
                        {fmt(remaining)}
                      </div>
                    </div>
                    <div>
                      <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>Ödenen / Toplam</div>
                      <div className="num" style={{ fontWeight: 600, fontSize: '0.88rem' }}>
                        {fmt(paidTotal)} / {fmt(totalPlanned)}
                      </div>
                    </div>
                    <div>
                      <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>Sıradaki Vade</div>
                      <div style={{ fontWeight: 600, fontSize: '0.86rem' }}>
                        {nextUnpaid
                          ? formatRelativeDue(nextUnpaid.dueDateEpochDay, false, today)
                          : 'Tamamlandı'}
                      </div>
                    </div>
                  </div>

                  <div className="progress-track">
                    <div
                      className={`progress-fill ${isOverdue ? 'overdue' : pct >= 100 ? 'paid' : ''}`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>

                  {insts.length > 0 ? (
                    <>
                      <button
                        type="button"
                        className="btn btn-tonal btn-sm"
                        style={{ alignSelf: 'flex-start' }}
                        onClick={() => setExpandedDebtKey(isExpanded ? null : doc.syncKey)}
                      >
                        {isExpanded ? <ChevronUp size={15} /> : <ChevronDown size={15} />}
                        Taksitler ({insts.filter((i) => i.isPaid).length}/{insts.length} ödendi)
                      </button>

                      {isExpanded ? (
                        <div className="stack" style={{ gap: 6 }}>
                          {insts
                            .map((inst, idx) => ({ inst, idx }))
                            .sort((a, b) => a.inst.dueDateEpochDay - b.inst.dueDateEpochDay)
                            .map(({ inst, idx }) => {
                              const over = !inst.isPaid && inst.dueDateEpochDay < today;
                              return (
                                <div key={idx} className="list-item" style={{ padding: '9px 12px' }}>
                                  <div style={{ minWidth: 0 }}>
                                    <div style={{ fontWeight: 600, fontSize: '0.86rem' }}>
                                      Taksit {inst.installmentNumber}/{inst.totalInstallments}
                                    </div>
                                    <div className="item-meta">
                                      <span>{formatDateShort(inst.dueDateEpochDay)}</span>
                                      <span
                                        className={`chip ${
                                          inst.isPaid ? 'chip-paid' : over ? 'chip-overdue' : 'chip-neutral'
                                        }`}
                                      >
                                        {formatRelativeDue(inst.dueDateEpochDay, inst.isPaid, today)}
                                      </span>
                                    </div>
                                  </div>
                                  <div className="row-wrap" style={{ gap: 10 }}>
                                    <span className="num" style={{ fontWeight: 700, fontSize: '0.9rem' }}>
                                      {fmt(inst.amount)}
                                    </span>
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
                      ) : null}
                    </>
                  ) : null}
                </article>
              );
            })
          )}
        </div>
      ) : null}

      {/* ==================== INCOMES ==================== */}
      {segment === 'INCOMES' ? (
        <div className="stack">
          {filteredIncomes.length === 0 ? (
            <div className="card empty-state">
              <TrendingUp size={30} />
              <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>Gelir kaydı yok</div>
              <div style={{ fontSize: '0.84rem' }}>
                Maaş, kira veya ek gelirlerinizi ekleyerek nakit akışınızı izleyin.
              </div>
            </div>
          ) : (
            filteredIncomes.map((doc) => {
              const inc = doc.payload;
              const cat = INCOME_CATEGORY_META[inc.category] ?? INCOME_CATEGORY_META.OTHER;
              return (
                <article key={doc.syncKey} className="card row-between">
                  <div className="list-item-main">
                    <div
                      className="item-icon"
                      style={{
                        background: inc.isActive ? 'var(--paid-container)' : 'var(--surface-variant)',
                        color: inc.isActive ? 'var(--on-secondary-container)' : 'var(--on-surface-variant)',
                      }}
                    >
                      <TrendingUp size={20} />
                    </div>
                    <div style={{ minWidth: 0 }}>
                      <div className="row-wrap" style={{ gap: 6 }}>
                        <span className="item-title" style={{ opacity: inc.isActive ? 1 : 0.6 }}>
                          {inc.title}
                        </span>
                        <span className={`chip ${inc.isActive ? 'chip-paid' : 'chip-neutral'}`}>
                          {inc.isActive ? 'Aktif' : 'Pasif'}
                        </span>
                      </div>
                      <div className="item-meta">
                        <span>{cat.label}</span>
                        <span>&middot; {inc.frequency === 'MONTHLY_RECURRING' ? 'Aylık Düzenli' : 'Tek Seferlik'}</span>
                        <span>&middot; {formatDateShort(inc.dateEpochDay)}</span>
                      </div>
                    </div>
                  </div>
                  <div className="row-wrap" style={{ gap: 8 }}>
                    <strong className="num" style={{ fontSize: '1rem', color: 'var(--paid)' }}>
                      {fmt(inc.amount)}
                    </strong>
                    <button
                      type="button"
                      className="btn btn-tonal btn-sm"
                      onClick={() => onToggleIncomeActive(doc)}
                    >
                      {inc.isActive ? 'Duraklat' : 'Aktifleştir'}
                    </button>
                    <button
                      type="button"
                      className="icon-btn icon-btn-sm"
                      aria-label="Düzenle"
                      onClick={() => onEdit(doc)}
                    >
                      <Pencil size={15} />
                    </button>
                    <button
                      type="button"
                      className="icon-btn icon-btn-sm"
                      aria-label="Sil"
                      onClick={() => onDelete(doc)}
                    >
                      <Trash2 size={15} style={{ color: 'var(--overdue)' }} />
                    </button>
                  </div>
                </article>
              );
            })
          )}
        </div>
      ) : null}

      {/* ==================== ASSETS ==================== */}
      {segment === 'ASSETS' ? (
        <div className="stack">
          {filteredAssets.length === 0 ? (
            <div className="card empty-state">
              <Coins size={30} />
              <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>Varlık kaydı yok</div>
              <div style={{ fontSize: '0.84rem' }}>
                Altın, gümüş, döviz veya nakit birikimlerinizi ekleyerek takip edin.
              </div>
            </div>
          ) : (
            <div className="grid-2">
              {filteredAssets.map((doc) => {
                const a = doc.payload;
                const meta = ASSET_TYPE_META[a.assetType] ?? ASSET_TYPE_META.GOLD_24K;
                const unitPrice = a.customUnitPriceTry || a.purchaseUnitPriceTry || 0;
                const totalEst = unitPrice * a.quantity;
                return (
                  <article key={doc.syncKey} className="card stack" style={{ gap: 10 }}>
                    <div className="row-between">
                      <div className="list-item-main">
                        <div
                          className="item-icon"
                          style={{
                            background: 'var(--tertiary-container)',
                            color: 'var(--on-tertiary-container)',
                          }}
                        >
                          <Coins size={20} />
                        </div>
                        <div style={{ minWidth: 0 }}>
                          <div className="item-title">{a.title}</div>
                          <div className="item-meta">
                            <span className="chip chip-warn">{meta.group}</span>
                            <span>{meta.shortLabel}</span>
                          </div>
                        </div>
                      </div>
                      <div className="row-wrap" style={{ gap: 4 }}>
                        <button
                          type="button"
                          className="icon-btn icon-btn-sm"
                          aria-label="Düzenle"
                          onClick={() => onEdit(doc)}
                        >
                          <Pencil size={15} />
                        </button>
                        <button
                          type="button"
                          className="icon-btn icon-btn-sm"
                          aria-label="Sil"
                          onClick={() => onDelete(doc)}
                        >
                          <Trash2 size={15} style={{ color: 'var(--overdue)' }} />
                        </button>
                      </div>
                    </div>

                    <div className="row-between">
                      <div>
                        <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>Miktar</div>
                        <div className="num" style={{ fontWeight: 700, fontSize: '1.02rem' }}>
                          {prefs.privacyMode ? '••••' : formatAssetQuantity(a.quantity, a.assetType)}
                        </div>
                      </div>
                      <div style={{ textAlign: 'right' }}>
                        <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>
                          {a.customUnitPriceTry ? 'Güncel Değer' : 'Alış Maliyeti'}
                        </div>
                        <div className="num" style={{ fontWeight: 700, fontSize: '1.02rem' }}>
                          {totalEst > 0 ? fmt(totalEst) : '—'}
                        </div>
                      </div>
                    </div>
                    {a.locationOrCustody ? (
                      <div style={{ fontSize: '0.76rem', color: 'var(--on-surface-variant)' }}>
                        Konum: {a.locationOrCustody}
                      </div>
                    ) : null}
                  </article>
                );
              })}
            </div>
          )}
        </div>
      ) : null}

      {/* ==================== POLICIES / INSURANCE ==================== */}
      {segment === 'POLICIES' ? (
        <div className="stack">
          {filteredPolicies.length === 0 ? (
            <div className="card empty-state">
              <ShieldAlert size={30} />
              <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>Sigorta veya yıllık gider yok</div>
              <div style={{ fontSize: '0.84rem' }}>
                Trafik (14g), Kasko (30g), DASK (60g) veya Konut poliçelerinizi kanuni yenileme
                süreleriyle takip edin.
              </div>
            </div>
          ) : (
            filteredPolicies.map((doc) => {
              const p = doc.payload;
              const meta = POLICY_CATEGORY_META[p.category] ?? POLICY_CATEGORY_META.OTHER;
              const warnDays =
                p.warningDaysBefore && p.warningDaysBefore > 0 ? p.warningDaysBefore : meta.legalDays;
              const daysLeft = p.nextDueDateEpochDay - today;
              const inWindow = daysLeft <= warnDays;
              const isOver = daysLeft < 0;
              const instCount = Math.max(1, Math.min(24, p.installmentCount ?? 1));
              const cycleDays = p.recurrence === 'SEMI_ANNUAL' ? 180 : 365;
              const cyclePct = Math.max(0, Math.min(100, ((cycleDays - daysLeft) / cycleDays) * 100));
              const monthlyReserve =
                (p.amount * (p.recurrence === 'SEMI_ANNUAL' ? 2 : 1)) / 12;

              return (
                <article key={doc.syncKey} className="card stack" style={{ gap: 12 }}>
                  <div className="row-between" style={{ alignItems: 'flex-start' }}>
                    <div className="list-item-main">
                      <div
                        className="item-icon"
                        style={{
                          background: isOver
                            ? 'var(--overdue-container)'
                            : inWindow
                              ? 'var(--due-soon-container)'
                              : 'var(--tertiary-container)',
                          color: isOver
                            ? 'var(--on-error-container)'
                            : 'var(--on-tertiary-container)',
                        }}
                      >
                        <ShieldAlert size={20} />
                      </div>
                      <div style={{ minWidth: 0 }}>
                        <div className="row-wrap" style={{ gap: 6 }}>
                          <span className="item-title">{p.title}</span>
                          <span className="chip chip-primary">{meta.shortLabel}</span>
                          <span className="chip chip-neutral">Kanuni: {meta.legalDays}g</span>
                          <span className="chip chip-neutral">
                            {instCount <= 1 ? 'Peşin' : `${instCount} Taksit`}
                          </span>
                        </div>
                        <div className="item-meta">
                          {p.companyName ? <span>{p.companyName} &middot;</span> : null}
                          <span>Bitiş: {formatDateShort(p.nextDueDateEpochDay)}</span>
                          <span
                            className={`chip ${
                              isOver ? 'chip-overdue' : inWindow ? 'chip-warn' : 'chip-paid'
                            }`}
                          >
                            {isOver
                              ? `${Math.abs(daysLeft)} gün gecikti`
                              : daysLeft === 0
                                ? 'Bugün son gün'
                                : `${daysLeft} gün kaldı`}
                          </span>
                        </div>
                      </div>
                    </div>

                    <div className="row-wrap" style={{ gap: 6 }}>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={() => onRenewPolicy(doc)}
                      >
                        <RefreshCw size={14} />
                        Yenilendi
                      </button>
                      <button
                        type="button"
                        className="icon-btn icon-btn-sm"
                        aria-label="Düzenle"
                        onClick={() => onEdit(doc)}
                      >
                        <Pencil size={15} />
                      </button>
                      <button
                        type="button"
                        className="icon-btn icon-btn-sm"
                        aria-label="Sil"
                        onClick={() => onDelete(doc)}
                      >
                        <Trash2 size={15} style={{ color: 'var(--overdue)' }} />
                      </button>
                    </div>
                  </div>

                  <div className="grid-3" style={{ gap: 10 }}>
                    <div>
                      <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>Poliçe Tutarı</div>
                      <div className="num" style={{ fontWeight: 700 }}>{fmt(p.amount)}</div>
                    </div>
                    <div>
                      <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>
                        {instCount > 1 ? 'Taksit Tutarı' : 'Ödeme Şekli'}
                      </div>
                      <div className="num" style={{ fontWeight: 600 }}>
                        {instCount > 1 ? fmt(p.amount / instCount) : 'Peşin'}
                      </div>
                    </div>
                    <div>
                      <div style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)' }}>Aylık Yedek</div>
                      <div className="num" style={{ fontWeight: 600 }}>{fmt(monthlyReserve)}</div>
                    </div>
                  </div>

                  <div>
                    <div className="row-between" style={{ fontSize: '0.72rem', color: 'var(--on-surface-variant)', marginBottom: 4 }}>
                      <span>Dönem İlerlemesi ({cycleDays} gün)</span>
                      <span>%{Math.round(cyclePct)}</span>
                    </div>
                    <div className="progress-track">
                      <div
                        className={`progress-fill ${isOver ? 'overdue' : inWindow ? 'warn' : ''}`}
                        style={{ width: `${cyclePct}%` }}
                      />
                    </div>
                  </div>
                </article>
              );
            })
          )}
        </div>
      ) : null}

      {/* ==================== PEOPLE / LEDGER ==================== */}
      {segment === 'PEOPLE' ? (
        <div className="stack">
          <div className="filter-pills">
            {(
              [
                ['OPEN', 'Açık'],
                ['RECEIVABLE', 'Alacaklarım'],
                ['PAYABLE', 'Borçlarım'],
                ['ALL', 'Tümü'],
              ] as const
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                className={`filter-pill ${ledgerFilter === id ? 'active' : ''}`}
                onClick={() => setLedgerFilter(id)}
              >
                {label}
              </button>
            ))}
          </div>

          {filteredLedgers.length === 0 ? (
            <div className="card empty-state">
              <Users size={30} />
              <div style={{ fontWeight: 700, color: 'var(--on-surface)' }}>Kişi kaydı bulunamadı</div>
              <div style={{ fontSize: '0.84rem' }}>
                Arkadaş veya aile arası alacak/verecek kayıtlarınızı burada tutabilirsiniz.
              </div>
            </div>
          ) : (
            filteredLedgers.map((doc) => {
              const l = doc.payload;
              const isRec = l.direction === 'RECEIVABLE';
              return (
                <article key={doc.syncKey} className="card row-between">
                  <div className="list-item-main">
                    <div
                      className="item-icon"
                      style={{
                        background: l.isSettled
                          ? 'var(--surface-variant)'
                          : isRec
                            ? 'var(--paid-container)'
                            : 'var(--overdue-container)',
                        color: l.isSettled
                          ? 'var(--on-surface-variant)'
                          : isRec
                            ? 'var(--on-secondary-container)'
                            : 'var(--on-error-container)',
                      }}
                    >
                      <Users size={19} />
                    </div>
                    <div style={{ minWidth: 0 }}>
                      <div className="row-wrap" style={{ gap: 6 }}>
                        <span
                          className="item-title"
                          style={{ textDecoration: l.isSettled ? 'line-through' : 'none', opacity: l.isSettled ? 0.65 : 1 }}
                        >
                          {l.personName}
                        </span>
                        <span className={`chip ${isRec ? 'chip-paid' : 'chip-overdue'}`}>
                          {isRec ? 'Alacak' : 'Verecek'}
                        </span>
                        {l.isSettled ? <span className="chip chip-neutral">Kapatıldı</span> : null}
                      </div>
                      <div className="item-meta">
                        {l.dueDateEpochDay ? <span>Vade: {formatDateShort(l.dueDateEpochDay)}</span> : null}
                        {l.notes ? <span>&middot; {l.notes}</span> : null}
                      </div>
                    </div>
                  </div>
                  <div className="row-wrap" style={{ gap: 8 }}>
                    <strong
                      className="num"
                      style={{
                        color: l.isSettled
                          ? 'var(--on-surface-variant)'
                          : isRec
                            ? 'var(--paid)'
                            : 'var(--overdue)',
                      }}
                    >
                      {formatCurrencyByCode(
                        l.amount,
                        l.currency,
                        prefs.privacyMode,
                        prefs.privacyMaskStyle,
                        prefs.showDecimals,
                      )}
                    </strong>
                    <button
                      type="button"
                      className={`btn btn-sm ${l.isSettled ? 'btn-tonal' : 'btn-success'}`}
                      onClick={() => onToggleLedgerSettled(doc)}
                    >
                      {l.isSettled ? 'Tekrar Aç' : 'Kapatıldı'}
                    </button>
                    <button
                      type="button"
                      className="icon-btn icon-btn-sm"
                      aria-label="Düzenle"
                      onClick={() => onEdit(doc)}
                    >
                      <Pencil size={15} />
                    </button>
                    <button
                      type="button"
                      className="icon-btn icon-btn-sm"
                      aria-label="Sil"
                      onClick={() => onDelete(doc)}
                    >
                      <Trash2 size={15} style={{ color: 'var(--overdue)' }} />
                    </button>
                  </div>
                </article>
              );
            })
          )}
        </div>
      ) : null}
    </div>
  );
}
