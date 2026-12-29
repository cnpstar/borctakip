import { useCallback, useEffect, useMemo, useState } from 'react';
import type { User } from 'firebase/auth';
import {
  BarChart3,
  Calendar,
  CheckCircle2,
  Eye,
  EyeOff,
  Home,
  Palette,
  Sliders,
  Target,
  Wallet,
} from 'lucide-react';
import {
  logoutWebSession,
  saveAppPreferences,
  saveFinancialRecord,
  softDeleteFinancialRecord,
  subscribeAppPreferences,
  subscribeAuth,
  subscribeFinancialRecords,
  subscribeVaultLink,
} from './firebase';
import {
  currentYearMonth,
  extractAppCodeFromLocation,
  makeWebSyncKey,
  round2,
  type YearMonthKey,
} from './lib/format';
import { applyThemeToDocument } from './theme';
import {
  DEFAULT_PREFERENCES,
  type AnyRecordPayload,
  type AppPreferencesDoc,
  type AppTab,
  type AssetPayload,
  type DebtPayload,
  type EntityType,
  type FinanceSegment,
  type FinancialRecordDoc,
  type GoalPayload,
  type IncomePayload,
  type LedgerPayload,
  type PolicyPayload,
  type VaultLinkDoc,
} from './types';
import { VadePlanLogo } from './components/AppIcon';
import { CalendarTab } from './components/CalendarTab';
import { DashboardTab } from './components/DashboardTab';
import { FinanceTab } from './components/FinanceTab';
import { GoalsTab } from './components/GoalsTab';
import { LoginGate } from './components/LoginGate';
import {
  ConfirmDeleteModal,
  RecordFormModal,
  RenewPolicyModal,
} from './components/RecordModals';
import { ReportsTab } from './components/ReportsTab';
import { SettingsDrawer } from './components/SettingsDrawer';

const NAV_ITEMS: { id: AppTab; label: string; icon: React.ReactNode }[] = [
  { id: 'HOME', label: 'Özet', icon: <Home size={19} /> },
  { id: 'FINANCE', label: 'Finans', icon: <Wallet size={19} /> },
  { id: 'SCHEDULE', label: 'Takvim', icon: <Calendar size={19} /> },
  { id: 'GOALS', label: 'Hedefler', icon: <Target size={19} /> },
  { id: 'REPORTS', label: 'Raporlar', icon: <BarChart3 size={19} /> },
];

export function App() {
  const [authReady, setAuthReady] = useState(false);
  const [user, setUser] = useState<User | null>(null);
  const [vaultLink, setVaultLink] = useState<VaultLinkDoc | null>(null);
  const [vaultChecked, setVaultChecked] = useState(false);
  const [lockoutReason, setLockoutReason] = useState<string | null>(null);
  const [urlAppCode] = useState(() => extractAppCodeFromLocation());

  const [records, setRecords] = useState<FinancialRecordDoc[]>([]);
  const [prefs, setPrefs] = useState<AppPreferencesDoc>(DEFAULT_PREFERENCES);
  const [systemPrefersDark, setSystemPrefersDark] = useState(() =>
    typeof window !== 'undefined'
      ? window.matchMedia('(prefers-color-scheme: dark)').matches
      : false,
  );

  const [activeTab, setActiveTab] = useState<AppTab>('HOME');
  const [financeSegment, setFinanceSegment] = useState<FinanceSegment>('DEBTS');
  const [selectedMonth, setSelectedMonth] = useState<YearMonthKey>(() => currentYearMonth());
  const [settingsOpen, setSettingsOpen] = useState(false);

  // Modals state
  const [formModal, setFormModal] = useState<{
    open: boolean;
    type: EntityType;
    editing: FinancialRecordDoc | null;
  }>({ open: false, type: 'DEBT', editing: null });
  const [renewTarget, setRenewTarget] = useState<FinancialRecordDoc<PolicyPayload> | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<FinancialRecordDoc | null>(null);

  const [toast, setToast] = useState<string | null>(null);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = window.setTimeout(() => setToast(null), 2800);
    return () => window.clearTimeout(t);
  }, [toast]);

  // Listen to OS dark mode changes cleanly
  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const handler = (e: MediaQueryListEvent) => setSystemPrefersDark(e.matches);
    mq.addEventListener('change', handler);
    return () => mq.removeEventListener('change', handler);
  }, []);

  // Apply VadePlan theme tokens immediately
  useEffect(() => {
    applyThemeToDocument(prefs, systemPrefersDark);
  }, [prefs, systemPrefersDark]);

  // STRICT: Attach vault_links listener strictly inside onAuthStateChanged
  useEffect(() => {
    let unsubVault: (() => void) | null = null;
    const unsubAuth = subscribeAuth((nextUser) => {
      if (unsubVault) {
        unsubVault();
        unsubVault = null;
      }
      setUser(nextUser);
      setAuthReady(true);
      setVaultLink(null);
      setRecords([]);
      if (!nextUser) {
        setVaultChecked(true);
        setLockoutReason(null);
        return;
      }
      setVaultChecked(false);
      unsubVault = subscribeVaultLink(
        nextUser.uid,
        (link) => {
          setVaultLink(link);
          setVaultChecked(true);
          if (link && link.revoked) {
            setLockoutReason(
              'Web oturumunuz Android uygulamasından kapatıldı. Devam etmek için yeni AUTH kodu girin.',
            );
          } else if (link && link.totpVerifiedUntilMs > 0 && link.totpVerifiedUntilMs <= Date.now()) {
            setLockoutReason('Oturum süreniz doldu. Lütfen 6 haneli AUTH kodunu tekrar doğrulayın.');
          } else if (link && !link.revoked && link.totpVerifiedUntilMs > Date.now()) {
            setLockoutReason(null);
          }
        },
        () => {
          setVaultChecked(true);
        },
      );
    });
    return () => {
      if (unsubVault) unsubVault();
      unsubAuth();
    };
  }, []);

  const isSessionActive = useMemo(() => {
    if (!user || !vaultLink) return false;
    return !vaultLink.revoked && Boolean(vaultLink.appCode) && vaultLink.totpVerifiedUntilMs > Date.now();
  }, [user, vaultLink]);

  // Re-check expiration periodically so an expired session immediately locks
  useEffect(() => {
    if (!vaultLink || vaultLink.revoked || vaultLink.totpVerifiedUntilMs <= 0) return;
    const delay = vaultLink.totpVerifiedUntilMs - Date.now();
    if (delay <= 0) return;
    const timer = window.setTimeout(() => {
      setVaultLink((prev) => (prev ? { ...prev } : prev));
      setLockoutReason('Oturum süreniz doldu. Lütfen 6 haneli AUTH kodunu tekrar doğrulayın.');
    }, Math.min(delay + 1000, 2_147_483_000));
    return () => window.clearTimeout(timer);
  }, [vaultLink]);

  // STRICT: Attach financial_records & app_preferences listeners ONLY when session is active
  const linkedAppCode = vaultLink?.appCode ?? '';
  useEffect(() => {
    if (!user || !isSessionActive || !linkedAppCode) {
      setRecords([]);
      return;
    }
    const unsubRecords = subscribeFinancialRecords(user.uid, linkedAppCode, (list) => {
      setRecords(list);
    });
    const unsubPrefs = subscribeAppPreferences(user.uid, (remotePrefs) => {
      setPrefs(remotePrefs);
    });
    return () => {
      unsubRecords();
      unsubPrefs();
    };
  }, [user, isSessionActive, linkedAppCode]);

  // Categorized record lists
  const debts = useMemo(
    () => records.filter((r): r is FinancialRecordDoc<DebtPayload> => r.entityType === 'DEBT'),
    [records],
  );
  const policies = useMemo(
    () => records.filter((r): r is FinancialRecordDoc<PolicyPayload> => r.entityType === 'POLICY'),
    [records],
  );
  const incomes = useMemo(
    () => records.filter((r): r is FinancialRecordDoc<IncomePayload> => r.entityType === 'INCOME'),
    [records],
  );
  const assets = useMemo(
    () => records.filter((r): r is FinancialRecordDoc<AssetPayload> => r.entityType === 'ASSET'),
    [records],
  );
  const goals = useMemo(
    () => records.filter((r): r is FinancialRecordDoc<GoalPayload> => r.entityType === 'GOAL'),
    [records],
  );
  const ledgers = useMemo(
    () => records.filter((r): r is FinancialRecordDoc<LedgerPayload> => r.entityType === 'LEDGER'),
    [records],
  );

  const activeAppCode = vaultLink?.appCode || urlAppCode;

  // Preference update helper (syncs immediately to Firestore)
  const handleUpdatePrefs = useCallback(
    (next: AppPreferencesDoc) => {
      setPrefs(next);
      if (user && isSessionActive && linkedAppCode) {
        void saveAppPreferences(user.uid, linkedAppCode, next).catch(() => {
          showToast('Tercihler eşitlenirken hata oluştu.');
        });
      }
    },
    [user, isSessionActive, linkedAppCode, showToast],
  );

  // Record save handler
  const handleSaveRecord = useCallback(
    async (
      entityType: EntityType,
      payload: AnyRecordPayload,
      existing?: FinancialRecordDoc | null,
    ) => {
      if (!user || !activeAppCode) return;
      const syncKey = existing?.syncKey ?? makeWebSyncKey(entityType.toLowerCase());
      await saveFinancialRecord({
        uid: user.uid,
        appCode: activeAppCode,
        syncKey,
        entityType,
        payload,
        deleted: false,
      });
      showToast(existing ? 'Kayıt güncellendi.' : 'Yeni kayıt eklendi.');
    },
    [user, activeAppCode, showToast],
  );

  const handleDeleteRecord = useCallback(
    async (record: FinancialRecordDoc) => {
      if (!user) return;
      await softDeleteFinancialRecord(user.uid, record);
      showToast('Kayıt silindi.');
    },
    [user, showToast],
  );

  const handleToggleInstallmentPaid = useCallback(
    async (debtDoc: FinancialRecordDoc<DebtPayload>, instIndex: number) => {
      if (!user || !activeAppCode) return;
      const insts = [...(debtDoc.payload.installments ?? [])];
      const cur = insts[instIndex];
      if (!cur) return;
      const nextPaid = !cur.isPaid;
      insts[instIndex] = {
        ...cur,
        isPaid: nextPaid,
        paidAtMillis: nextPaid ? Date.now() : null,
      };
      await saveFinancialRecord({
        uid: user.uid,
        appCode: activeAppCode,
        syncKey: debtDoc.syncKey,
        entityType: 'DEBT',
        payload: { ...debtDoc.payload, installments: insts },
      });
      showToast(nextPaid ? 'Taksit ödendi olarak işaretlendi.' : 'Ödeme geri alındı.');
    },
    [user, activeAppCode, showToast],
  );

  const handleToggleIncomeActive = useCallback(
    async (incomeDoc: FinancialRecordDoc<IncomePayload>) => {
      if (!user || !activeAppCode) return;
      await saveFinancialRecord({
        uid: user.uid,
        appCode: activeAppCode,
        syncKey: incomeDoc.syncKey,
        entityType: 'INCOME',
        payload: { ...incomeDoc.payload, isActive: !incomeDoc.payload.isActive },
      });
      showToast(!incomeDoc.payload.isActive ? 'Gelir aktifleştirildi.' : 'Gelir duraklatıldı.');
    },
    [user, activeAppCode, showToast],
  );

  const handleToggleLedgerSettled = useCallback(
    async (ledgerDoc: FinancialRecordDoc<LedgerPayload>) => {
      if (!user || !activeAppCode) return;
      await saveFinancialRecord({
        uid: user.uid,
        appCode: activeAppCode,
        syncKey: ledgerDoc.syncKey,
        entityType: 'LEDGER',
        payload: { ...ledgerDoc.payload, isSettled: !ledgerDoc.payload.isSettled },
      });
      showToast(!ledgerDoc.payload.isSettled ? 'Kayıt kapatıldı.' : 'Kayıt tekrar açıldı.');
    },
    [user, activeAppCode, showToast],
  );

  const handleContributeGoal = useCallback(
    async (goalDoc: FinancialRecordDoc<GoalPayload>, extraAmount: number) => {
      if (!user || !activeAppCode) return;
      await saveFinancialRecord({
        uid: user.uid,
        appCode: activeAppCode,
        syncKey: goalDoc.syncKey,
        entityType: 'GOAL',
        payload: {
          ...goalDoc.payload,
          currentAmount: round2((goalDoc.payload.currentAmount || 0) + extraAmount),
        },
      });
      showToast('Katkı eklendi.');
    },
    [user, activeAppCode, showToast],
  );

  const handleConfirmRenewPolicy = useCallback(
    async (
      policy: FinancialRecordDoc<PolicyPayload>,
      nextAmount: number,
      nextDue: number,
      nextInst: number,
      nextCompany: string,
    ) => {
      if (!user || !activeAppCode) return;
      await saveFinancialRecord({
        uid: user.uid,
        appCode: activeAppCode,
        syncKey: policy.syncKey,
        entityType: 'POLICY',
        payload: {
          ...policy.payload,
          amount: nextAmount,
          nextDueDateEpochDay: nextDue,
          installmentCount: nextInst,
          companyName: nextCompany,
        },
      });
      showToast('Poliçe yeni döneme yenilendi.');
    },
    [user, activeAppCode, showToast],
  );

  const handleLogout = useCallback(async () => {
    setSettingsOpen(false);
    await logoutWebSession();
    setRecords([]);
    setVaultLink(null);
    setLockoutReason(null);
  }, []);

  if (!authReady || (user && !vaultChecked)) {
    return (
      <div className="loading-screen">
        <VadePlanLogo size={52} />
        <div className="spinner" />
        <span style={{ fontSize: '0.88rem', fontWeight: 600 }}>VadePlan yükleniyor...</span>
      </div>
    );
  }

  if (!user || !isSessionActive) {
    return (
      <LoginGate
        user={user}
        initialAppCode={urlAppCode || vaultLink?.appCode || ''}
        lockoutReason={lockoutReason}
        onVerified={(verifiedCode) => {
          setLockoutReason(null);
          setVaultLink((prev) => ({
            ownerId: user?.uid ?? '',
            appCode: verifiedCode,
            linkedEmail: user?.email ?? prev?.linkedEmail,
            revoked: false,
            totpVerifiedUntilMs: Date.now() + 12 * 60 * 60 * 1000,
          }));
          showToast('Bağlantı doğrulandı.');
        }}
      />
    );
  }

  const pageTitleMap: Record<AppTab, string> = {
    HOME: 'Özet',
    FINANCE: 'Finans',
    SCHEDULE: 'Takvim',
    GOALS: 'Hedefler & Simülatör',
    REPORTS: 'Raporlar',
  };

  return (
    <div className="app-shell">
      {/* Desktop Sidebar Rail */}
      <aside className="sidebar" aria-label="Ana menü">
        <div className="sidebar-brand">
          <VadePlanLogo size={38} />
          <div>
            <div className="sidebar-brand-name">VadePlan</div>
            <div className="sidebar-brand-tag mono">{activeAppCode}</div>
          </div>
        </div>

        <nav className="sidebar-nav">
          {NAV_ITEMS.map((item) => (
            <button
              key={item.id}
              type="button"
              className={`sidebar-nav-btn ${activeTab === item.id ? 'active' : ''}`}
              onClick={() => setActiveTab(item.id)}
            >
              {item.icon}
              {item.label}
            </button>
          ))}
        </nav>

        <div className="sidebar-footer">
          <div className="sync-badge" style={{ justifyContent: 'center' }}>
            <span className="sync-dot" />
            Canlı Eşitleniyor
          </div>
          <button
            type="button"
            className="sidebar-nav-btn"
            onClick={() => setSettingsOpen(true)}
          >
            <Palette size={18} />
            Kişiselleştirme
          </button>
        </div>
      </aside>

      {/* Main Column */}
      <div className="main-column">
        <header className="topbar">
          <div className="topbar-brand topbar-brand-mobile">
            <VadePlanLogo size={34} />
            <div>
              <div className="topbar-title">VadePlan</div>
              <div className="topbar-subtitle mono">{activeAppCode}</div>
            </div>
          </div>

          <div className="topbar-heading-desktop">
            <h1 style={{ margin: 0, fontSize: '1.18rem', fontWeight: 800, letterSpacing: '-0.02em' }}>
              {pageTitleMap[activeTab]}
            </h1>
          </div>

          <div className="topbar-actions">
            <button
              type="button"
              className={`icon-btn ${prefs.privacyMode ? 'active' : ''}`}
              aria-label={prefs.privacyMode ? 'Tutarları göster' : 'Gizlilik modunu aç'}
              title={prefs.privacyMode ? 'Tutarları göster' : 'Tutarları gizle'}
              onClick={() => handleUpdatePrefs({ ...prefs, privacyMode: !prefs.privacyMode })}
            >
              {prefs.privacyMode ? <EyeOff size={18} /> : <Eye size={18} />}
            </button>

            <button
              type="button"
              className="icon-btn"
              aria-label="Kişiselleştirme ve ayarlar"
              title="Kişiselleştirme"
              onClick={() => setSettingsOpen(true)}
            >
              <Sliders size={18} />
            </button>
          </div>
        </header>

        <main className="content-wrap">
          {activeTab === 'HOME' ? (
            <DashboardTab
              selectedMonth={selectedMonth}
              onChangeMonth={setSelectedMonth}
              prefs={prefs}
              debts={debts}
              incomes={incomes}
              assets={assets}
              policies={policies}
              ledgers={ledgers}
              onToggleInstallmentPaid={handleToggleInstallmentPaid}
              onQuickAdd={(type) => setFormModal({ open: true, type, editing: null })}
              onRenewPolicy={(pol) => setRenewTarget(pol)}
              onOpenFinanceSegment={(seg) => {
                setFinanceSegment(seg);
                setActiveTab('FINANCE');
              }}
            />
          ) : null}

          {activeTab === 'FINANCE' ? (
            <FinanceTab
              segment={financeSegment}
              onChangeSegment={setFinanceSegment}
              prefs={prefs}
              debts={debts}
              incomes={incomes}
              assets={assets}
              policies={policies}
              ledgers={ledgers}
              onAdd={(type) => setFormModal({ open: true, type, editing: null })}
              onEdit={(record) => setFormModal({ open: true, type: record.entityType, editing: record })}
              onDelete={(record) => setDeleteTarget(record)}
              onToggleInstallmentPaid={handleToggleInstallmentPaid}
              onToggleIncomeActive={handleToggleIncomeActive}
              onRenewPolicy={(pol) => setRenewTarget(pol)}
              onToggleLedgerSettled={handleToggleLedgerSettled}
            />
          ) : null}

          {activeTab === 'SCHEDULE' ? (
            <CalendarTab
              selectedMonth={selectedMonth}
              onChangeMonth={setSelectedMonth}
              prefs={prefs}
              debts={debts}
              policies={policies}
              onToggleInstallmentPaid={handleToggleInstallmentPaid}
              onRenewPolicy={(pol) => setRenewTarget(pol)}
            />
          ) : null}

          {activeTab === 'GOALS' ? (
            <GoalsTab
              prefs={prefs}
              goals={goals}
              debts={debts}
              onAddGoal={() => setFormModal({ open: true, type: 'GOAL', editing: null })}
              onEditGoal={(goal) => setFormModal({ open: true, type: 'GOAL', editing: goal })}
              onDeleteGoal={(goal) => setDeleteTarget(goal)}
              onContributeGoal={handleContributeGoal}
            />
          ) : null}

          {activeTab === 'REPORTS' ? (
            <ReportsTab prefs={prefs} debts={debts} policies={policies} />
          ) : null}
        </main>
      </div>

      {/* Mobile Bottom Navigation */}
      <nav className="bottom-nav" aria-label="Alt gezinme menüsü">
        {NAV_ITEMS.map((item) => (
          <button
            key={item.id}
            type="button"
            className={`bottom-nav-btn ${activeTab === item.id ? 'active' : ''}`}
            onClick={() => setActiveTab(item.id)}
          >
            <span className="nav-pill">{item.icon}</span>
            <span>{item.label}</span>
          </button>
        ))}
      </nav>

      {/* Modals & Drawer */}
      <SettingsDrawer
        open={settingsOpen}
        onClose={() => setSettingsOpen(false)}
        prefs={prefs}
        onUpdatePrefs={handleUpdatePrefs}
        appCode={activeAppCode}
        userEmail={user.email ?? ''}
        onLogout={handleLogout}
      />

      <RecordFormModal
        open={formModal.open}
        entityType={formModal.type}
        editing={formModal.editing}
        onClose={() => setFormModal((prev) => ({ ...prev, open: false, editing: null }))}
        onSave={handleSaveRecord}
      />

      <RenewPolicyModal
        policy={renewTarget}
        onClose={() => setRenewTarget(null)}
        onConfirm={handleConfirmRenewPolicy}
      />

      <ConfirmDeleteModal
        record={deleteTarget}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleDeleteRecord}
      />

      {toast ? (
        <div className="toast" role="status" aria-live="polite">
          <CheckCircle2 size={17} style={{ color: 'var(--paid)' }} />
          {toast}
        </div>
      ) : null}
    </div>
  );
}
export default App;
