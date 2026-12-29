import React, { useEffect, useState } from 'react';
import {
  addMonthsEpochDay,
  calculatePureLoanSchedule,
  epochDayToInputDate,
  formatCurrency,
  inputDateToEpochDay,
  round2,
  todayEpochDay,
} from '../lib/format';
import {
  ASSET_TYPE_META,
  DEBT_CATEGORY_META,
  FAVORITE_INSTITUTIONS,
  GOAL_CURRENCY_META,
  INCOME_CATEGORY_META,
  LEDGER_CURRENCY_META,
  PLAN_TYPE_LABELS,
  POLICY_CATEGORY_META,
  type AnnualExpenseCategory,
  type AnnualRecurrence,
  type AnyRecordPayload,
  type AssetPayload,
  type DebtCategory,
  type DebtPayload,
  type EntityType,
  type FinancialRecordDoc,
  type GoalCurrency,
  type GoalPayload,
  type IncomeCategory,
  type IncomeFrequency,
  type IncomePayload,
  type InstallmentPayload,
  type LedgerCurrency,
  type LedgerDirection,
  type LedgerPayload,
  type PlanType,
  type PolicyPayload,
  type SavingsAssetType,
} from '../types';
import { ModalDialog } from './AppIcon';

interface RecordFormModalProps {
  open: boolean;
  entityType: EntityType;
  editing: FinancialRecordDoc | null;
  onClose: () => void;
  onSave: (entityType: EntityType, payload: AnyRecordPayload, existing?: FinancialRecordDoc | null) => Promise<void>;
}

export function RecordFormModal({
  open,
  entityType,
  editing,
  onClose,
  onSave,
}: RecordFormModalProps) {
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Debt fields
  const [debtTitle, setDebtTitle] = useState('');
  const [debtInstitution, setDebtInstitution] = useState('');
  const [debtCategory, setDebtCategory] = useState<DebtCategory>('LOAN');
  const [planType, setPlanType] = useState<PlanType>('INSTALLMENT');
  const [debtInputMode, setDebtInputMode] = useState<'PRINCIPAL' | 'TOTAL' | 'PER_INSTALLMENT'>('TOTAL');
  const [debtAmount, setDebtAmount] = useState('');
  const [debtInstallments, setDebtInstallments] = useState('12');
  const [debtRate, setDebtRate] = useState('0');
  const [debtFirstDue, setDebtFirstDue] = useState(epochDayToInputDate(todayEpochDay()));
  const [debtAutoPay, setDebtAutoPay] = useState(false);
  const [debtTags, setDebtTags] = useState('');
  const [debtNotes, setDebtNotes] = useState('');

  // Policy fields
  const [polTitle, setPolTitle] = useState('');
  const [polCat, setPolCat] = useState<AnnualExpenseCategory>('TRAFFIC_INSURANCE');
  const [polRecurrence, setPolRecurrence] = useState<AnnualRecurrence>('YEARLY');
  const [polAmount, setPolAmount] = useState('');
  const [polDue, setPolDue] = useState(epochDayToInputDate(todayEpochDay() + 30));
  const [polCompany, setPolCompany] = useState('');
  const [polInstallments, setPolInstallments] = useState('1');
  const [polNotes, setPolNotes] = useState('');

  // Income fields
  const [incTitle, setIncTitle] = useState('');
  const [incSource, setIncSource] = useState('');
  const [incCat, setIncCat] = useState<IncomeCategory>('SALARY');
  const [incFreq, setIncFreq] = useState<IncomeFrequency>('MONTHLY_RECURRING');
  const [incAmount, setIncAmount] = useState('');
  const [incDate, setIncDate] = useState(epochDayToInputDate(todayEpochDay()));
  const [incActive, setIncActive] = useState(true);
  const [incNotes, setIncNotes] = useState('');

  // Asset fields
  const [assetTitle, setAssetTitle] = useState('');
  const [assetType, setAssetType] = useState<SavingsAssetType>('GOLD_24K');
  const [assetQty, setAssetQty] = useState('');
  const [assetPurchaseUnit, setAssetPurchaseUnit] = useState('');
  const [assetCustomUnit, setAssetCustomUnit] = useState('');
  const [assetLocation, setAssetLocation] = useState('');
  const [assetNotes, setAssetNotes] = useState('');

  // Goal fields
  const [goalTitle, setGoalTitle] = useState('');
  const [goalCurrency, setGoalCurrency] = useState<GoalCurrency>('TRY');
  const [goalTarget, setGoalTarget] = useState('');
  const [goalCurrent, setGoalCurrent] = useState('0');
  const [goalDate, setGoalDate] = useState('');
  const [goalNotes, setGoalNotes] = useState('');

  // Ledger fields
  const [ledPerson, setLedPerson] = useState('');
  const [ledDir, setLedDir] = useState<LedgerDirection>('RECEIVABLE');
  const [ledCur, setLedCur] = useState<LedgerCurrency>('TRY');
  const [ledAmount, setLedAmount] = useState('');
  const [ledDue, setLedDue] = useState('');
  const [ledSettled, setLedSettled] = useState(false);
  const [ledNotes, setLedNotes] = useState('');

  useEffect(() => {
    if (!open) return;
    setError(null);
    const todayStr = epochDayToInputDate(todayEpochDay());

    if (entityType === 'DEBT') {
      const p = editing?.payload as DebtPayload | undefined;
      setDebtTitle(p?.title ?? '');
      setDebtInstitution(p?.institution ?? '');
      setDebtCategory(p?.category ?? 'LOAN');
      setPlanType(p?.planType ?? 'INSTALLMENT');
      setDebtInputMode('TOTAL');
      setDebtAmount(p ? String(p.totalAmount || '') : '');
      setDebtInstallments(p ? String(Math.max(1, p.installmentCount || 1)) : '12');
      setDebtRate(p?.monthlyInterestRate ? String(p.monthlyInterestRate) : '0');
      setDebtFirstDue(p ? epochDayToInputDate(p.firstDueDateEpochDay) : todayStr);
      setDebtAutoPay(Boolean(p?.isAutoPay));
      setDebtTags(p?.tags ?? '');
      setDebtNotes(p?.notes ?? '');
    } else if (entityType === 'POLICY') {
      const p = editing?.payload as PolicyPayload | undefined;
      setPolTitle(p?.title ?? '');
      setPolCat(p?.category ?? 'TRAFFIC_INSURANCE');
      setPolRecurrence(p?.recurrence ?? 'YEARLY');
      setPolAmount(p ? String(p.amount || '') : '');
      setPolDue(p ? epochDayToInputDate(p.nextDueDateEpochDay) : epochDayToInputDate(todayEpochDay() + 30));
      setPolCompany(p?.companyName ?? '');
      setPolInstallments(String(Math.max(1, Math.min(24, p?.installmentCount ?? 1))));
      setPolNotes(p?.notes ?? '');
    } else if (entityType === 'INCOME') {
      const p = editing?.payload as IncomePayload | undefined;
      setIncTitle(p?.title ?? '');
      setIncSource(p?.source ?? '');
      setIncCat(p?.category ?? 'SALARY');
      setIncFreq(p?.frequency ?? 'MONTHLY_RECURRING');
      setIncAmount(p ? String(p.amount || '') : '');
      setIncDate(p ? epochDayToInputDate(p.dateEpochDay) : todayStr);
      setIncActive(p ? Boolean(p.isActive) : true);
      setIncNotes(p?.notes ?? '');
    } else if (entityType === 'ASSET') {
      const p = editing?.payload as AssetPayload | undefined;
      setAssetTitle(p?.title ?? '');
      setAssetType(p?.assetType ?? 'GOLD_24K');
      setAssetQty(p ? String(p.quantity || '') : '');
      setAssetPurchaseUnit(p?.purchaseUnitPriceTry ? String(p.purchaseUnitPriceTry) : '');
      setAssetCustomUnit(p?.customUnitPriceTry ? String(p.customUnitPriceTry) : '');
      setAssetLocation(p?.locationOrCustody ?? '');
      setAssetNotes(p?.notes ?? '');
    } else if (entityType === 'GOAL') {
      const p = editing?.payload as GoalPayload | undefined;
      setGoalTitle(p?.title ?? '');
      setGoalCurrency(p?.currency ?? 'TRY');
      setGoalTarget(p ? String(p.targetAmount || '') : '');
      setGoalCurrent(p ? String(p.currentAmount ?? 0) : '0');
      setGoalDate(p?.targetDateEpochDay ? epochDayToInputDate(p.targetDateEpochDay) : '');
      setGoalNotes(p?.notes ?? '');
    } else if (entityType === 'LEDGER') {
      const p = editing?.payload as LedgerPayload | undefined;
      setLedPerson(p?.personName ?? '');
      setLedDir(p?.direction ?? 'RECEIVABLE');
      setLedCur(p?.currency ?? 'TRY');
      setLedAmount(p ? String(p.amount || '') : '');
      setLedDue(p?.dueDateEpochDay ? epochDayToInputDate(p.dueDateEpochDay) : '');
      setLedSettled(Boolean(p?.isSettled));
      setLedNotes(p?.notes ?? '');
    }
  }, [open, entityType, editing]);

  const parseNum = (s: string) => {
    const clean = s.trim().replace(/\s/g, '').replace(',', '.');
    const n = Number(clean);
    return Number.isFinite(n) ? n : NaN;
  };

  // Live pure-interest preview (ZERO KKDF / BSMV)
  const debtAmtNum = parseNum(debtAmount);
  const debtCountNum = Math.max(1, Math.min(360, Math.round(parseNum(debtInstallments) || 1)));
  const debtRateNum = Math.max(0, parseNum(debtRate) || 0);
  const purePreview =
    entityType === 'DEBT' && debtInputMode === 'PRINCIPAL' && debtAmtNum > 0
      ? calculatePureLoanSchedule(debtAmtNum, debtRateNum, debtCountNum)
      : null;

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setSaving(true);
    try {
      if (entityType === 'DEBT') {
        if (!debtTitle.trim()) {
          setError('Borç başlığı zorunludur.');
          return;
        }
        const amt = parseNum(debtAmount);
        if (!Number.isFinite(amt) || amt <= 0) {
          setError('Geçerli bir tutar girin.');
          return;
        }
        const count = planType === 'INSTALLMENT' ? Math.max(1, Math.min(120, Math.round(parseNum(debtInstallments) || 1))) : 1;
        const firstDue = inputDateToEpochDay(debtFirstDue);
        let totalAmount = amt;
        let principalAmount = 0;
        let perInst = round2(amt / count);

        if (debtInputMode === 'PRINCIPAL' && planType === 'INSTALLMENT') {
          const calc = calculatePureLoanSchedule(amt, debtRateNum, count);
          principalAmount = round2(amt);
          totalAmount = calc.totalRepayment;
          perInst = calc.monthlyInstallment;
        } else if (debtInputMode === 'PER_INSTALLMENT' && planType === 'INSTALLMENT') {
          perInst = round2(amt);
          totalAmount = round2(perInst * count);
        } else {
          totalAmount = round2(amt);
          perInst = round2(totalAmount / count);
        }

        const existingPayload = editing?.payload as DebtPayload | undefined;
        let installments: InstallmentPayload[];
        if (
          existingPayload &&
          existingPayload.installments?.length === count &&
          debtInputMode === 'TOTAL' &&
          Math.abs(existingPayload.totalAmount - totalAmount) < 0.01 &&
          existingPayload.firstDueDateEpochDay === firstDue
        ) {
          installments = existingPayload.installments;
        } else {
          installments = [];
          let running = 0;
          for (let i = 0; i < count; i++) {
            const isLast = i === count - 1;
            const itemAmt = isLast ? round2(totalAmount - running) : perInst;
            running += itemAmt;
            const prevPaid = existingPayload?.installments?.[i]?.isPaid ?? false;
            installments.push({
              installmentNumber: i + 1,
              totalInstallments: count,
              amount: Math.max(0, itemAmt),
              dueDateEpochDay: addMonthsEpochDay(firstDue, i),
              isPaid: prevPaid,
              paidAtMillis: prevPaid ? existingPayload?.installments?.[i]?.paidAtMillis ?? Date.now() : null,
            });
          }
        }

        const payload: DebtPayload = {
          ...(existingPayload ?? {}),
          title: debtTitle.trim(),
          institution: debtInstitution.trim(),
          category: debtCategory,
          planType,
          totalAmount,
          installmentCount: count,
          firstDueDateEpochDay: firstDue,
          maturityDateEpochDay: installments[installments.length - 1]?.dueDateEpochDay ?? firstDue,
          isAutoPay: debtAutoPay,
          tags: debtTags.trim(),
          notes: debtNotes.trim(),
          principalAmount,
          monthlyInterestRate: round2(debtRateNum),
          originalTermMonths: existingPayload?.originalTermMonths ?? count,
          priorPaidInstallments: existingPayload?.priorPaidInstallments ?? 0,
          isArchived: existingPayload?.isArchived ?? false,
          createdAtMillis: existingPayload?.createdAtMillis ?? Date.now(),
          installments,
        };
        await onSave('DEBT', payload, editing);
      } else if (entityType === 'POLICY') {
        if (!polTitle.trim()) {
          setError('Poliçe veya gider adı zorunludur.');
          return;
        }
        const amt = parseNum(polAmount);
        if (!Number.isFinite(amt) || amt <= 0) {
          setError('Geçerli bir poliçe tutarı girin.');
          return;
        }
        const meta = POLICY_CATEGORY_META[polCat];
        const instCnt = Math.max(1, Math.min(24, Math.round(parseNum(polInstallments) || 1)));
        const existingPol = editing?.payload as PolicyPayload | undefined;
        const payload: PolicyPayload = {
          ...(existingPol ?? {}),
          title: polTitle.trim(),
          category: polCat,
          recurrence: polRecurrence,
          amount: round2(amt),
          nextDueDateEpochDay: inputDateToEpochDay(polDue),
          warningDaysBefore: existingPol?.category === polCat && existingPol?.warningDaysBefore
            ? existingPol.warningDaysBefore
            : meta.legalDays,
          tags: existingPol?.tags || meta.defaultTag,
          notes: polNotes.trim(),
          installmentCount: instCnt,
          companyName: polCompany.trim(),
          createdAtMillis: existingPol?.createdAtMillis ?? Date.now(),
        };
        await onSave('POLICY', payload, editing);
      } else if (entityType === 'INCOME') {
        if (!incTitle.trim()) {
          setError('Gelir başlığı zorunludur.');
          return;
        }
        const amt = parseNum(incAmount);
        if (!Number.isFinite(amt) || amt <= 0) {
          setError('Geçerli bir gelir tutarı girin.');
          return;
        }
        const payload: IncomePayload = {
          title: incTitle.trim(),
          source: incSource.trim(),
          category: incCat,
          frequency: incFreq,
          amount: round2(amt),
          dateEpochDay: inputDateToEpochDay(incDate),
          isActive: incActive,
          notes: incNotes.trim(),
          createdAtMillis: (editing?.payload as IncomePayload | undefined)?.createdAtMillis ?? Date.now(),
        };
        await onSave('INCOME', payload, editing);
      } else if (entityType === 'ASSET') {
        if (!assetTitle.trim()) {
          setError('Varlık adı zorunludur.');
          return;
        }
        const qty = parseNum(assetQty);
        if (!Number.isFinite(qty) || qty <= 0) {
          setError('Geçerli bir miktar girin.');
          return;
        }
        const purchaseUnit = assetPurchaseUnit.trim() ? parseNum(assetPurchaseUnit) : null;
        const customUnit = assetCustomUnit.trim() ? parseNum(assetCustomUnit) : null;
        const payload: AssetPayload = {
          title: assetTitle.trim(),
          assetType,
          quantity: qty,
          purchaseUnitPriceTry: purchaseUnit && purchaseUnit > 0 ? round2(purchaseUnit) : null,
          customUnitPriceTry: customUnit && customUnit > 0 ? round2(customUnit) : null,
          locationOrCustody: assetLocation.trim(),
          notes: assetNotes.trim(),
          createdAtMillis: (editing?.payload as AssetPayload | undefined)?.createdAtMillis ?? Date.now(),
        };
        await onSave('ASSET', payload, editing);
      } else if (entityType === 'GOAL') {
        if (!goalTitle.trim()) {
          setError('Hedef adı zorunludur.');
          return;
        }
        const target = parseNum(goalTarget);
        const current = parseNum(goalCurrent || '0');
        if (!Number.isFinite(target) || target <= 0) {
          setError('Geçerli bir hedef tutarı girin.');
          return;
        }
        const payload: GoalPayload = {
          title: goalTitle.trim(),
          currency: goalCurrency,
          targetAmount: round2(target),
          currentAmount: Number.isFinite(current) && current >= 0 ? round2(current) : 0,
          targetDateEpochDay: goalDate ? inputDateToEpochDay(goalDate) : null,
          notes: goalNotes.trim(),
          createdAtMillis: (editing?.payload as GoalPayload | undefined)?.createdAtMillis ?? Date.now(),
        };
        await onSave('GOAL', payload, editing);
      } else if (entityType === 'LEDGER') {
        if (!ledPerson.trim()) {
          setError('Kişi adı zorunludur.');
          return;
        }
        const amt = parseNum(ledAmount);
        if (!Number.isFinite(amt) || amt <= 0) {
          setError('Geçerli bir tutar girin.');
          return;
        }
        const payload: LedgerPayload = {
          personName: ledPerson.trim(),
          direction: ledDir,
          currency: ledCur,
          amount: round2(amt),
          dueDateEpochDay: ledDue ? inputDateToInputEpochSafe(ledDue) : null,
          isSettled: ledSettled,
          notes: ledNotes.trim(),
          createdAtMillis: (editing?.payload as LedgerPayload | undefined)?.createdAtMillis ?? Date.now(),
        };
        await onSave('LEDGER', payload, editing);
      }
      onClose();
    } catch {
      setError('Kayıt kaydedilirken bir sorun oluştu.');
    } finally {
      setSaving(false);
    }
  }

  const titleMap: Record<EntityType, string> = {
    DEBT: editing ? 'Borcu Düzenle' : 'Yeni Borç Ekle',
    POLICY: editing ? 'Sigorta / Yıllık Gideri Düzenle' : 'Yeni Sigorta / Yıllık Gider',
    INCOME: editing ? 'Geliri Düzenle' : 'Yeni Gelir Ekle',
    ASSET: editing ? 'Varlığı Düzenle' : 'Yeni Varlık Ekle',
    GOAL: editing ? 'Hedefi Düzenle' : 'Yeni Hedef Ekle',
    LEDGER: editing ? 'Kişi Kaydını Düzenle' : 'Yeni Alacak / Verecek',
  };

  const formId = `vade-form-${entityType}`;

  return (
    <ModalDialog
      open={open}
      onClose={onClose}
      title={titleMap[entityType]}
      footer={
        <>
          <button type="button" className="btn btn-tonal" onClick={onClose}>
            İptal
          </button>
          <button type="submit" form={formId} className="btn btn-primary" disabled={saving}>
            {saving ? 'Kaydediliyor...' : 'Kaydet'}
          </button>
        </>
      }
    >
      <form id={formId} className="stack" onSubmit={handleSubmit}>
        {error ? <div className="alert-box alert-error">{error}</div> : null}

        {entityType === 'DEBT' ? (
          <div className="form-grid">
            <div className="field form-full">
              <label htmlFor="debtTitle">Başlık</label>
              <input
                id="debtTitle"
                className="input"
                placeholder="Örn. İhtiyaç Kredisi"
                value={debtTitle}
                onChange={(e) => setDebtTitle(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="debtCat">Kategori</label>
              <select
                id="debtCat"
                className="select"
                value={debtCategory}
                onChange={(e) => {
                  const next = e.target.value as DebtCategory;
                  setDebtCategory(next);
                  setPlanType(DEBT_CATEGORY_META[next].defaultPlanType);
                }}
              >
                {Object.entries(DEBT_CATEGORY_META).map(([k, m]) => (
                  <option key={k} value={k}>
                    {m.label}
                  </option>
                ))}
              </select>
            </div>

            <div className="field">
              <label htmlFor="planType">Plan Tipi</label>
              <select
                id="planType"
                className="select"
                value={planType}
                onChange={(e) => setPlanType(e.target.value as PlanType)}
              >
                {Object.entries(PLAN_TYPE_LABELS).map(([k, label]) => (
                  <option key={k} value={k}>
                    {label}
                  </option>
                ))}
              </select>
            </div>

            <div className="field form-full">
              <label htmlFor="debtInst">Kurum / Banka</label>
              <input
                id="debtInst"
                list="favorite-banks"
                className="input"
                placeholder="Örn. Garanti BBVA"
                value={debtInstitution}
                onChange={(e) => setDebtInstitution(e.target.value)}
              />
              <datalist id="favorite-banks">
                {FAVORITE_INSTITUTIONS.map((b) => (
                  <option key={b} value={b} />
                ))}
              </datalist>
            </div>

            {planType === 'INSTALLMENT' ? (
              <div className="field form-full">
                <label>Tutar Giriş Şekli</label>
                <div className="filter-pills">
                  {(
                    [
                      ['TOTAL', 'Toplam Borç'],
                      ['PRINCIPAL', 'Ana Paradan'],
                      ['PER_INSTALLMENT', 'Aylık Taksit'],
                    ] as const
                  ).map(([id, label]) => (
                    <button
                      key={id}
                      type="button"
                      className={`filter-pill ${debtInputMode === id ? 'active' : ''}`}
                      onClick={() => setDebtInputMode(id)}
                    >
                      {label}
                    </button>
                  ))}
                </div>
              </div>
            ) : null}

            <div className="field">
              <label htmlFor="debtAmt">
                {debtInputMode === 'PRINCIPAL'
                  ? 'Ana Para (₺)'
                  : debtInputMode === 'PER_INSTALLMENT'
                    ? 'Taksit Tutarı (₺)'
                    : 'Toplam Tutar (₺)'}
              </label>
              <input
                id="debtAmt"
                type="number"
                step="0.01"
                min="0"
                className="input mono"
                value={debtAmount}
                onChange={(e) => setDebtAmount(e.target.value)}
                required
              />
            </div>

            {planType === 'INSTALLMENT' ? (
              <div className="field">
                <label htmlFor="debtCount">Taksit Sayısı</label>
                <input
                  id="debtCount"
                  type="number"
                  min="1"
                  max="120"
                  className="input mono"
                  value={debtInstallments}
                  onChange={(e) => setDebtInstallments(e.target.value)}
                />
              </div>
            ) : null}

            <div className="field">
              <label htmlFor="debtRate">Aylık Saf Faiz (%)</label>
              <input
                id="debtRate"
                type="number"
                step="0.01"
                min="0"
                max="30"
                className="input mono"
                value={debtRate}
                onChange={(e) => setDebtRate(e.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="debtFirstDue">İlk Vade Tarihi</label>
              <input
                id="debtFirstDue"
                type="date"
                className="input"
                value={debtFirstDue}
                onChange={(e) => setDebtFirstDue(e.target.value)}
                required
              />
            </div>

            {purePreview ? (
              <div className="alert-box alert-info form-full">
                <span>
                  Aylık taksit: <strong className="num">{formatCurrency(purePreview.monthlyInstallment)}</strong>{' '}
                  &middot; Toplam geri ödeme:{' '}
                  <strong className="num">{formatCurrency(purePreview.totalRepayment)}</strong>{' '}
                  (Saf faiz: <strong className="num">{formatCurrency(purePreview.totalInterest)}</strong>)
                </span>
              </div>
            ) : null}

            <div className="field">
              <label htmlFor="debtTags">Etiket</label>
              <input
                id="debtTags"
                className="input"
                placeholder="Örn. Ev, Araba"
                value={debtTags}
                onChange={(e) => setDebtTags(e.target.value)}
              />
            </div>

            <div className="field" style={{ justifyContent: 'flex-end' }}>
              <label className="switch-row" style={{ margin: 0 }}>
                <span style={{ fontSize: '0.84rem', fontWeight: 600 }}>Otomatik Ödeme</span>
                <input
                  type="checkbox"
                  checked={debtAutoPay}
                  onChange={(e) => setDebtAutoPay(e.target.checked)}
                />
              </label>
            </div>

            <div className="field form-full">
              <label htmlFor="debtNotes">Not</label>
              <textarea
                id="debtNotes"
                className="textarea"
                value={debtNotes}
                onChange={(e) => setDebtNotes(e.target.value)}
              />
            </div>
          </div>
        ) : null}

        {entityType === 'POLICY' ? (
          <div className="form-grid">
            <div className="field form-full">
              <label htmlFor="polTitle">Poliçe / Gider Adı</label>
              <input
                id="polTitle"
                className="input"
                placeholder="Örn. 34 ABC 123 Trafik Sigortası"
                value={polTitle}
                onChange={(e) => setPolTitle(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="polCat">Tür (Kanuni Süre)</label>
              <select
                id="polCat"
                className="select"
                value={polCat}
                onChange={(e) => {
                  const next = e.target.value as AnnualExpenseCategory;
                  setPolCat(next);
                  setPolRecurrence(POLICY_CATEGORY_META[next].defaultRecurrence);
                }}
              >
                {Object.entries(POLICY_CATEGORY_META).map(([k, m]) => (
                  <option key={k} value={k}>
                    {m.shortLabel} ({m.legalDays}g)
                  </option>
                ))}
              </select>
            </div>

            <div className="field">
              <label htmlFor="polRec">Yenileme Dönemi</label>
              <select
                id="polRec"
                className="select"
                value={polRecurrence}
                onChange={(e) => setPolRecurrence(e.target.value as AnnualRecurrence)}
              >
                <option value="YEARLY">Yılda 1 Kez</option>
                <option value="SEMI_ANNUAL">6 Ayda 1 (Yılda 2)</option>
              </select>
            </div>

            <div className="alert-box alert-info form-full">
              <span>
                <strong>Kanuni süre: {POLICY_CATEGORY_META[polCat].legalDays} gün.</strong>{' '}
                {POLICY_CATEGORY_META[polCat].ruleSummary}
              </span>
            </div>

            <div className="field">
              <label htmlFor="polAmt">Tutar (₺)</label>
              <input
                id="polAmt"
                type="number"
                step="0.01"
                min="0"
                className="input mono"
                value={polAmount}
                onChange={(e) => setPolAmount(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="polInst">Taksit Sayısı</label>
              <select
                id="polInst"
                className="select"
                value={polInstallments}
                onChange={(e) => setPolInstallments(e.target.value)}
              >
                <option value="1">Peşin</option>
                {[2, 3, 4, 6, 8, 9, 10, 12, 18, 24].map((n) => (
                  <option key={n} value={n}>
                    {n} Taksit
                  </option>
                ))}
              </select>
            </div>

            <div className="field">
              <label htmlFor="polDue">Bitiş / Yenileme Tarihi</label>
              <input
                id="polDue"
                type="date"
                className="input"
                value={polDue}
                onChange={(e) => setPolDue(e.target.value)}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="polCompany">Sigorta Şirketi</label>
              <input
                id="polCompany"
                className="input"
                placeholder="Örn. Allianz, Anadolu"
                value={polCompany}
                onChange={(e) => setPolCompany(e.target.value)}
              />
            </div>

            <div className="field form-full">
              <label htmlFor="polNotes">Not</label>
              <textarea
                id="polNotes"
                className="textarea"
                value={polNotes}
                onChange={(e) => setPolNotes(e.target.value)}
              />
            </div>
          </div>
        ) : null}

        {entityType === 'INCOME' ? (
          <div className="form-grid">
            <div className="field form-full">
              <label htmlFor="incTitle">Gelir Adı</label>
              <input
                id="incTitle"
                className="input"
                placeholder="Örn. Aylık Maaş"
                value={incTitle}
                onChange={(e) => setIncTitle(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="incCat">Kategori</label>
              <select
                id="incCat"
                className="select"
                value={incCat}
                onChange={(e) => {
                  const next = e.target.value as IncomeCategory;
                  setIncCat(next);
                  setIncFreq(INCOME_CATEGORY_META[next].defaultFrequency);
                }}
              >
                {Object.entries(INCOME_CATEGORY_META).map(([k, m]) => (
                  <option key={k} value={k}>
                    {m.label}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="incFreq">Sıklık</label>
              <select
                id="incFreq"
                className="select"
                value={incFreq}
                onChange={(e) => setIncFreq(e.target.value as IncomeFrequency)}
              >
                <option value="MONTHLY_RECURRING">Aylık Düzenli</option>
                <option value="ONE_TIME">Tek Seferlik</option>
              </select>
            </div>
            <div className="field">
              <label htmlFor="incAmt">Tutar (₺)</label>
              <input
                id="incAmt"
                type="number"
                step="0.01"
                min="0"
                className="input mono"
                value={incAmount}
                onChange={(e) => setIncAmount(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="incDate">Tarih</label>
              <input
                id="incDate"
                type="date"
                className="input"
                value={incDate}
                onChange={(e) => setIncDate(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="incSrc">Kaynak</label>
              <input
                id="incSrc"
                className="input"
                placeholder="Örn. Şirket / Kiracı"
                value={incSource}
                onChange={(e) => setIncSource(e.target.value)}
              />
            </div>
            <div className="field" style={{ justifyContent: 'flex-end' }}>
              <label className="switch-row" style={{ margin: 0 }}>
                <span style={{ fontSize: '0.84rem', fontWeight: 600 }}>Aktif</span>
                <input
                  type="checkbox"
                  checked={incActive}
                  onChange={(e) => setIncActive(e.target.checked)}
                />
              </label>
            </div>
            <div className="field form-full">
              <label htmlFor="incNotes">Not</label>
              <textarea
                id="incNotes"
                className="textarea"
                value={incNotes}
                onChange={(e) => setIncNotes(e.target.value)}
              />
            </div>
          </div>
        ) : null}

        {entityType === 'ASSET' ? (
          <div className="form-grid">
            <div className="field form-full">
              <label htmlFor="assetTitle">Varlık Adı</label>
              <input
                id="assetTitle"
                className="input"
                placeholder="Örn. Fiziki Gram Altın"
                value={assetTitle}
                onChange={(e) => setAssetTitle(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="assetType">Tür</label>
              <select
                id="assetType"
                className="select"
                value={assetType}
                onChange={(e) => setAssetType(e.target.value as SavingsAssetType)}
              >
                {Object.entries(ASSET_TYPE_META).map(([k, m]) => (
                  <option key={k} value={k}>
                    {m.label}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="assetQty">Adet / Gram</label>
              <input
                id="assetQty"
                type="number"
                step="any"
                min="0"
                className="input mono"
                value={assetQty}
                onChange={(e) => setAssetQty(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="assetPurchase">Alış Birim Fiyatı (₺)</label>
              <input
                id="assetPurchase"
                type="number"
                step="0.01"
                min="0"
                className="input mono"
                value={assetPurchaseUnit}
                onChange={(e) => setAssetPurchaseUnit(e.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="assetCustom">Özel Güncel Fiyat (₺)</label>
              <input
                id="assetCustom"
                type="number"
                step="0.01"
                min="0"
                className="input mono"
                value={assetCustomUnit}
                onChange={(e) => setAssetCustomUnit(e.target.value)}
              />
            </div>
            <div className="field form-full">
              <label htmlFor="assetLoc">Konum / Saklama</label>
              <input
                id="assetLoc"
                className="input"
                placeholder="Örn. Banka Kasası / Ev"
                value={assetLocation}
                onChange={(e) => setAssetLocation(e.target.value)}
              />
            </div>
            <div className="field form-full">
              <label htmlFor="assetNotes">Not</label>
              <textarea
                id="assetNotes"
                className="textarea"
                value={assetNotes}
                onChange={(e) => setAssetNotes(e.target.value)}
              />
            </div>
          </div>
        ) : null}

        {entityType === 'GOAL' ? (
          <div className="form-grid">
            <div className="field form-full">
              <label htmlFor="goalTitle">Hedef Adı</label>
              <input
                id="goalTitle"
                className="input"
                placeholder="Örn. Acil Durum Fonu"
                value={goalTitle}
                onChange={(e) => setGoalTitle(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="goalCur">Para Birimi</label>
              <select
                id="goalCur"
                className="select"
                value={goalCurrency}
                onChange={(e) => setGoalCurrency(e.target.value as GoalCurrency)}
              >
                {Object.entries(GOAL_CURRENCY_META).map(([k, m]) => (
                  <option key={k} value={k}>
                    {m.label}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="goalTarget">Hedef Tutar</label>
              <input
                id="goalTarget"
                type="number"
                step="0.01"
                min="0"
                className="input mono"
                value={goalTarget}
                onChange={(e) => setGoalTarget(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="goalCurrent">Mevcut Birikim</label>
              <input
                id="goalCurrent"
                type="number"
                step="0.01"
                min="0"
                className="input mono"
                value={goalCurrent}
                onChange={(e) => setGoalCurrent(e.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="goalDate">Hedef Tarihi (Ops.)</label>
              <input
                id="goalDate"
                type="date"
                className="input"
                value={goalDate}
                onChange={(e) => setGoalDate(e.target.value)}
              />
            </div>
            <div className="field form-full">
              <label htmlFor="goalNotes">Not</label>
              <textarea
                id="goalNotes"
                className="textarea"
                value={goalNotes}
                onChange={(e) => setGoalNotes(e.target.value)}
              />
            </div>
          </div>
        ) : null}

        {entityType === 'LEDGER' ? (
          <div className="form-grid">
            <div className="field form-full">
              <label htmlFor="ledPerson">Kişi Adı</label>
              <input
                id="ledPerson"
                className="input"
                placeholder="Örn. Ahmet Yılmaz"
                value={ledPerson}
                onChange={(e) => setLedPerson(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="ledDir">Yön</label>
              <select
                id="ledDir"
                className="select"
                value={ledDir}
                onChange={(e) => setLedDir(e.target.value as LedgerDirection)}
              >
                <option value="RECEIVABLE">Alacağım Var</option>
                <option value="PAYABLE">Borcum Var</option>
              </select>
            </div>
            <div className="field">
              <label htmlFor="ledCur">Birim</label>
              <select
                id="ledCur"
                className="select"
                value={ledCur}
                onChange={(e) => setLedCur(e.target.value as LedgerCurrency)}
              >
                {Object.entries(LEDGER_CURRENCY_META).map(([k, m]) => (
                  <option key={k} value={k}>
                    {m.label}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="ledAmt">Tutar / Miktar</label>
              <input
                id="ledAmt"
                type="number"
                step="any"
                min="0"
                className="input mono"
                value={ledAmount}
                onChange={(e) => setLedAmount(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="ledDue">Söz Verilen Tarih (Ops.)</label>
              <input
                id="ledDue"
                type="date"
                className="input"
                value={ledDue}
                onChange={(e) => setLedDue(e.target.value)}
              />
            </div>
            <div className="field form-full">
              <label className="switch-row" style={{ margin: 0 }}>
                <span style={{ fontSize: '0.84rem', fontWeight: 600 }}>Kapatıldı / Ödendi</span>
                <input
                  type="checkbox"
                  checked={ledSettled}
                  onChange={(e) => setLedSettled(e.target.checked)}
                />
              </label>
            </div>
            <div className="field form-full">
              <label htmlFor="ledNotes">Not</label>
              <textarea
                id="ledNotes"
                className="textarea"
                value={ledNotes}
                onChange={(e) => setLedNotes(e.target.value)}
              />
            </div>
          </div>
        ) : null}
      </form>
    </ModalDialog>
  );
}

function inputDateToInputEpochSafe(s: string): number | null {
  return /^\d{4}-\d{2}-\d{2}$/.test(s) ? inputDateToEpochDay(s) : null;
}

interface RenewPolicyModalProps {
  policy: FinancialRecordDoc<PolicyPayload> | null;
  onClose: () => void;
  onConfirm: (policy: FinancialRecordDoc<PolicyPayload>, nextAmount: number, nextDue: number, nextInst: number, nextCompany: string) => Promise<void>;
}

export function RenewPolicyModal({ policy, onClose, onConfirm }: RenewPolicyModalProps) {
  const [amount, setAmount] = useState('');
  const [due, setDue] = useState('');
  const [instCount, setInstCount] = useState('1');
  const [company, setCompany] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!policy) return;
    const months = policy.payload.recurrence === 'SEMI_ANNUAL' ? 6 : 12;
    const baseDay = Math.max(policy.payload.nextDueDateEpochDay, todayEpochDay());
    setAmount(String(policy.payload.amount));
    setDue(epochDayToInputDate(addMonthsEpochDay(baseDay, months)));
    setInstCount(String(Math.max(1, Math.min(24, policy.payload.installmentCount ?? 1))));
    setCompany(policy.payload.companyName ?? '');
  }, [policy]);

  if (!policy) return null;

  return (
    <ModalDialog
      open={Boolean(policy)}
      onClose={onClose}
      title="Poliçeyi Yenile"
      footer={
        <>
          <button type="button" className="btn btn-tonal" onClick={onClose}>
            İptal
          </button>
          <button
            type="button"
            className="btn btn-primary"
            disabled={saving}
            onClick={async () => {
              const num = Number(amount.replace(',', '.'));
              if (!Number.isFinite(num) || num <= 0) return;
              setSaving(true);
              try {
                await onConfirm(
                  policy,
                  round2(num),
                  inputDateToEpochDay(due),
                  Math.max(1, Math.min(24, Number(instCount) || 1)),
                  company.trim(),
                );
                onClose();
              } finally {
                setSaving(false);
              }
            }}
          >
            {saving ? 'Güncelleniyor...' : 'Yenilendi Olarak Kaydet'}
          </button>
        </>
      }
    >
      <div className="alert-box alert-info">
        <span>
          <strong>{policy.payload.title}</strong> bir sonraki döneme taşınacak. Yeni tutar, taksit
          sayısı ve bitiş tarihini onaylayın.
        </span>
      </div>
      <div className="form-grid">
        <div className="field">
          <label htmlFor="renAmt">Yeni Poliçe Tutarı (₺)</label>
          <input
            id="renAmt"
            type="number"
            step="0.01"
            className="input mono"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="renInst">Taksit Sayısı</label>
          <select
            id="renInst"
            className="select"
            value={instCount}
            onChange={(e) => setInstCount(e.target.value)}
          >
            <option value="1">Peşin</option>
            {[2, 3, 4, 6, 8, 9, 10, 12, 18, 24].map((n) => (
              <option key={n} value={n}>
                {n} Taksit
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="renDue">Yeni Bitiş Tarihi</label>
          <input
            id="renDue"
            type="date"
            className="input"
            value={due}
            onChange={(e) => setDue(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="renComp">Sigorta Şirketi</label>
          <input
            id="renComp"
            className="input"
            value={company}
            onChange={(e) => setCompany(e.target.value)}
          />
        </div>
      </div>
    </ModalDialog>
  );
}

interface ConfirmDeleteModalProps {
  record: FinancialRecordDoc | null;
  onClose: () => void;
  onConfirm: (record: FinancialRecordDoc) => Promise<void>;
}

export function ConfirmDeleteModal({ record, onClose, onConfirm }: ConfirmDeleteModalProps) {
  const [deleting, setDeleting] = useState(false);
  if (!record) return null;
  const label =
    'title' in record.payload
      ? record.payload.title
      : 'personName' in record.payload
        ? record.payload.personName
        : 'kayıt';

  return (
    <ModalDialog
      open={Boolean(record)}
      onClose={onClose}
      title="Kaydı Sil"
      footer={
        <>
          <button type="button" className="btn btn-tonal" onClick={onClose}>
            Vazgeç
          </button>
          <button
            type="button"
            className="btn btn-danger"
            disabled={deleting}
            onClick={async () => {
              setDeleting(true);
              try {
                await onConfirm(record);
                onClose();
              } finally {
                setDeleting(false);
              }
            }}
          >
            {deleting ? 'Siliniyor...' : 'Evet, Sil'}
          </button>
        </>
      }
    >
      <p style={{ margin: 0, lineHeight: 1.5 }}>
        <strong>{label}</strong> kaydı silinecek ve telefonunuzdaki uygulamadan da otomatik olarak
        kaldırılacak. Devam etmek istiyor musunuz?
      </p>
    </ModalDialog>
  );
}
