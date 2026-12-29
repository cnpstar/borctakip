import { initializeApp } from 'firebase/app';
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut,
  type User,
} from 'firebase/auth';
import {
  collection,
  doc,
  getFirestore,
  onSnapshot,
  query,
  serverTimestamp,
  setDoc,
  where,
  type Unsubscribe,
} from 'firebase/firestore';
import firebaseConfig from '../firebase-applet-config.json';
import {
  DEFAULT_PREFERENCES,
  type AnyRecordPayload,
  type AppPreferencesDoc,
  type EntityType,
  type FinancialRecordDoc,
  type VaultLinkDoc,
} from './types';

// Normalize 127.0.0.1 to localhost so Firebase Google Auth domain matches cleanly in local dev
if (typeof window !== 'undefined' && window.location.hostname === '127.0.0.1') {
  const next = window.location.href.replace('://127.0.0.1', '://localhost');
  window.location.replace(next);
}

const app = initializeApp(firebaseConfig);
export const auth = getAuth(app);
export const db = getFirestore(app, firebaseConfig.firestoreDatabaseId);

export enum OperationType {
  CREATE = 'create',
  UPDATE = 'update',
  DELETE = 'delete',
  LIST = 'list',
  GET = 'get',
  WRITE = 'write',
}

export interface FirestoreErrorInfo {
  error: string;
  operationType: OperationType;
  path: string | null;
  authInfo: {
    userId: string | undefined;
    email: string | null | undefined;
    emailVerified: boolean | undefined;
    isAnonymous: boolean | undefined;
    tenantId: string | null | undefined;
    providerInfo: {
      providerId: string;
      displayName: string | null;
      email: string | null;
      photoUrl: string | null;
    }[];
  };
}

export function handleFirestoreError(
  error: unknown,
  operationType: OperationType,
  path: string | null,
): void {
  const errInfo: FirestoreErrorInfo = {
    error: error instanceof Error ? error.message : String(error),
    authInfo: {
      userId: auth.currentUser?.uid,
      email: auth.currentUser?.email,
      emailVerified: auth.currentUser?.emailVerified,
      isAnonymous: auth.currentUser?.isAnonymous,
      tenantId: auth.currentUser?.tenantId,
      providerInfo:
        auth.currentUser?.providerData.map((provider) => ({
          providerId: provider.providerId,
          displayName: provider.displayName,
          email: provider.email,
          photoUrl: provider.photoURL,
        })) ?? [],
    },
    operationType,
    path,
  };
  console.error('Firestore Error:', JSON.stringify(errInfo));
}

export function subscribeAuth(cb: (user: User | null) => void): Unsubscribe {
  return onAuthStateChanged(auth, cb);
}

export async function signInWithGooglePopup(): Promise<User> {
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: 'select_account' });
  const cred = await signInWithPopup(auth, provider);
  return cred.user;
}

export async function signOutUser(): Promise<void> {
  await signOut(auth);
}

export interface VerifyTotpResponse {
  ok: boolean;
  appCode?: string;
  totpVerifiedUntilMs?: number;
  linkedEmail?: string;
  backfilledCount?: number;
  error?: string;
  lockedUntilMs?: number;
  status: number;
}

export async function verifyTotpWithServer(
  appCode: string,
  code: string,
): Promise<VerifyTotpResponse> {
  const user = auth.currentUser;
  if (!user) {
    return { ok: false, status: 401, error: 'Önce Google ile giriş yapın.' };
  }
  const idToken = await user.getIdToken();
  const res = await fetch('/api/web/verify-totp', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${idToken}`,
    },
    body: JSON.stringify({ appCode, code }),
  });
  let body: Record<string, unknown> = {};
  try {
    body = (await res.json()) as Record<string, unknown>;
  } catch {
    body = {};
  }
  if (!res.ok) {
    return {
      ok: false,
      status: res.status,
      error: typeof body.error === 'string' ? body.error : 'Doğrulama başarısız oldu.',
      lockedUntilMs: typeof body.lockedUntilMs === 'number' ? body.lockedUntilMs : undefined,
    };
  }
  return {
    ok: true,
    status: res.status,
    appCode: typeof body.appCode === 'string' ? body.appCode : appCode,
    totpVerifiedUntilMs:
      typeof body.totpVerifiedUntilMs === 'number' ? body.totpVerifiedUntilMs : undefined,
    linkedEmail: typeof body.linkedEmail === 'string' ? body.linkedEmail : undefined,
    backfilledCount: typeof body.backfilledCount === 'number' ? body.backfilledCount : 0,
  };
}

export async function logoutWebSession(): Promise<void> {
  const user = auth.currentUser;
  if (user) {
    try {
      const idToken = await user.getIdToken();
      await fetch('/api/web/logout', {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${idToken}`,
        },
      });
    } catch {
      // Proceed to Firebase signOut even if logout endpoint is briefly unreachable
    }
    await signOut(auth);
  }
}

export function subscribeVaultLink(
  uid: string,
  onData: (link: VaultLinkDoc | null) => void,
  onError?: (err: unknown) => void,
): Unsubscribe {
  const path = `vault_links/${uid}`;
  return onSnapshot(
    doc(db, 'vault_links', uid),
    (snap) => {
      if (!snap.exists()) {
        onData(null);
        return;
      }
      const d = snap.data();
      const rawUntil = d.totpVerifiedUntil;
      let untilMs = 0;
      if (typeof rawUntil === 'number') {
        untilMs = rawUntil;
      } else if (rawUntil && typeof rawUntil.toMillis === 'function') {
        untilMs = rawUntil.toMillis();
      }
      onData({
        ownerId: String(d.ownerId ?? uid),
        appCode: String(d.appCode ?? ''),
        linkedEmail: typeof d.linkedEmail === 'string' ? d.linkedEmail : undefined,
        revoked: Boolean(d.revoked),
        totpVerifiedUntilMs: untilMs,
      });
    },
    (error) => {
      handleFirestoreError(error, OperationType.GET, path);
      onError?.(error);
    },
  );
}

export function subscribeFinancialRecords(
  uid: string,
  appCode: string,
  onData: (records: FinancialRecordDoc[]) => void,
  onError?: (err: unknown) => void,
): Unsubscribe {
  const path = 'financial_records';
  const q = query(
    collection(db, 'financial_records'),
    where('ownerId', '==', uid),
    where('appCode', '==', appCode),
  );
  return onSnapshot(
    q,
    (snap) => {
      const list: FinancialRecordDoc[] = [];
      snap.forEach((docSnap) => {
        const d = docSnap.data();
        if (!d || typeof d !== 'object') return;
        const payload = d.payload;
        if (!payload || typeof payload !== 'object') return;
        list.push({
          docId: docSnap.id,
          ownerId: String(d.ownerId ?? uid),
          appCode: String(d.appCode ?? ''),
          syncKey: String(d.syncKey ?? docSnap.id),
          entityType: String(d.entityType ?? 'DEBT') as EntityType,
          payload: payload as AnyRecordPayload,
          deleted: Boolean(d.deleted),
          source: d.source === 'web' ? 'web' : 'android',
          updatedAtMs: typeof d.updatedAtMs === 'number' ? d.updatedAtMs : 0,
        });
      });
      onData(list);
    },
    (error) => {
      handleFirestoreError(error, OperationType.LIST, path);
      onError?.(error);
    },
  );
}

export function subscribeAppPreferences(
  uid: string,
  onData: (prefs: AppPreferencesDoc) => void,
): Unsubscribe {
  const path = `app_preferences/${uid}`;
  return onSnapshot(
    doc(db, 'app_preferences', uid),
    (snap) => {
      if (!snap.exists()) return;
      const d = snap.data();
      const mv = (d.moduleVisibility ?? {}) as Record<string, unknown>;
      onData({
        themeMode: (d.themeMode ?? DEFAULT_PREFERENCES.themeMode) as AppPreferencesDoc['themeMode'],
        accentPalette: (d.accentPalette ??
          DEFAULT_PREFERENCES.accentPalette) as AppPreferencesDoc['accentPalette'],
        uiDensity: (d.uiDensity ?? DEFAULT_PREFERENCES.uiDensity) as AppPreferencesDoc['uiDensity'],
        fontScale: (d.fontScale ?? DEFAULT_PREFERENCES.fontScale) as AppPreferencesDoc['fontScale'],
        showDecimals:
          typeof d.showDecimals === 'boolean' ? d.showDecimals : DEFAULT_PREFERENCES.showDecimals,
        privacyMode:
          typeof d.privacyMode === 'boolean' ? d.privacyMode : DEFAULT_PREFERENCES.privacyMode,
        privacyMaskStyle: (d.privacyMaskStyle ??
          DEFAULT_PREFERENCES.privacyMaskStyle) as AppPreferencesDoc['privacyMaskStyle'],
        moduleVisibility: {
          showPersonalLedger:
            typeof mv.showPersonalLedger === 'boolean' ? mv.showPersonalLedger : true,
          showSavingsAssets:
            typeof mv.showSavingsAssets === 'boolean' ? mv.showSavingsAssets : true,
          showAnnualExpenses:
            typeof mv.showAnnualExpenses === 'boolean' ? mv.showAnnualExpenses : true,
        },
        source: d.source === 'web' ? 'web' : 'android',
        updatedAtMs: typeof d.updatedAtMs === 'number' ? d.updatedAtMs : 0,
      });
    },
    (error) => {
      handleFirestoreError(error, OperationType.GET, path);
    },
  );
}

/**
 * Strips any legacy tax keys before persisting to Firestore so payloads remain 100% pure.
 */
function stripTaxFields<T>(obj: T): T {
  if (obj === null || typeof obj !== 'object') return obj;
  if (Array.isArray(obj)) {
    return obj.map((item) => stripTaxFields(item)) as unknown as T;
  }
  const out: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(obj as Record<string, unknown>)) {
    const lk = k.toLowerCase();
    if (lk.includes('kkdf') || lk.includes('bsmv')) continue;
    out[k] = v === undefined ? null : stripTaxFields(v);
  }
  return out as T;
}

export async function saveFinancialRecord(params: {
  uid: string;
  appCode: string;
  syncKey: string;
  entityType: EntityType;
  payload: AnyRecordPayload;
  deleted?: boolean;
}): Promise<void> {
  const docId = `${params.appCode}__${params.syncKey}`;
  const path = `financial_records/${docId}`;
  const cleanPayload = stripTaxFields(params.payload);
  try {
    await setDoc(doc(db, 'financial_records', docId), {
      ownerId: params.uid,
      appCode: params.appCode,
      syncKey: params.syncKey,
      entityType: params.entityType,
      payload: cleanPayload,
      deleted: Boolean(params.deleted),
      source: 'web',
      updatedAtMs: Math.floor(Date.now()),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
    throw error;
  }
}

export async function softDeleteFinancialRecord(
  uid: string,
  record: FinancialRecordDoc,
): Promise<void> {
  await saveFinancialRecord({
    uid,
    appCode: record.appCode,
    syncKey: record.syncKey,
    entityType: record.entityType,
    payload: record.payload,
    deleted: true,
  });
}

export async function saveAppPreferences(
  uid: string,
  appCode: string,
  prefs: AppPreferencesDoc,
): Promise<void> {
  const path = `app_preferences/${uid}`;
  try {
    await setDoc(doc(db, 'app_preferences', uid), {
      ownerId: uid,
      appCode,
      themeMode: prefs.themeMode,
      accentPalette: prefs.accentPalette,
      uiDensity: prefs.uiDensity,
      fontScale: prefs.fontScale,
      showDecimals: Boolean(prefs.showDecimals),
      privacyMode: Boolean(prefs.privacyMode),
      privacyMaskStyle: prefs.privacyMaskStyle,
      moduleVisibility: {
        showPersonalLedger: Boolean(prefs.moduleVisibility.showPersonalLedger),
        showSavingsAssets: Boolean(prefs.moduleVisibility.showSavingsAssets),
        showAnnualExpenses: Boolean(prefs.moduleVisibility.showAnnualExpenses),
      },
      source: 'web',
      updatedAtMs: Math.floor(Date.now()),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
    throw error;
  }
}
