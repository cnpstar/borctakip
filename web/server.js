import express from 'express';
import crypto from 'node:crypto';
import { readFileSync, existsSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { initializeApp, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, FieldValue, Timestamp } from 'firebase-admin/firestore';
import {
  generateTotpSecret,
  verifyTotp,
  generateAppCode,
  generateDeviceToken,
  sha256Hex,
  isValidAppCode,
  validateSyncRecord,
  stripForbiddenTaxFields,
} from './src/lib/totp.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const firebaseConfigPath = path.join(__dirname, 'firebase-applet-config.json');
const firebaseConfig = JSON.parse(readFileSync(firebaseConfigPath, 'utf8'));

const adminApp = getApps().length
  ? getApps()[0]
  : initializeApp({ projectId: firebaseConfig.projectId });
const adminAuth = getAuth(adminApp);
const db = getFirestore(adminApp, firebaseConfig.firestoreDatabaseId);

const DEVICES_COL = 'device_registry';
const VAULT_LINKS_COL = 'vault_links';
const RECORDS_COL = 'financial_records';
const PREFS_COL = 'app_preferences';

const MAX_BATCH_SIZE = 400;
const TOTP_SESSION_MS = 12 * 60 * 60 * 1000;
const FAILED_WINDOW_MS = 10 * 60 * 1000;
const LOCKOUT_MS = 15 * 60 * 1000;
const MAX_FAILED_ATTEMPTS = 5;
const SSE_HEARTBEAT_MS = 25 * 1000;
const MAX_FUTURE_SKEW_MS = 300_000;

const ALLOWED_THEME_MODES = new Set(['SYSTEM', 'LIGHT', 'DARK', 'AMOLED']);
const ALLOWED_ACCENT_PALETTES = new Set([
  'PETROL_EMERALD',
  'BOSPHORUS_NAVY',
  'EMERALD_VAULT',
  'BURGUNDY_RESERVE',
  'AMBER_GOLD',
  'OBSIDIAN_GRAPHITE',
]);
const ALLOWED_UI_DENSITIES = new Set(['COMPACT', 'STANDARD', 'SPACIOUS']);
const ALLOWED_FONT_SCALES = new Set(['SMALL', 'STANDARD', 'LARGE', 'EXTRA_LARGE']);
const ALLOWED_PRIVACY_MASK_STYLES = new Set(['DOTS', 'ASTERISKS', 'LABEL']);

export const DEFAULT_PREFERENCES = Object.freeze({
  themeMode: 'SYSTEM',
  accentPalette: 'PETROL_EMERALD',
  uiDensity: 'STANDARD',
  fontScale: 'STANDARD',
  showDecimals: true,
  privacyMode: false,
  privacyMaskStyle: 'DOTS',
  moduleVisibility: Object.freeze({
    showPersonalLedger: true,
    showSavingsAssets: true,
    showAnnualExpenses: true,
  }),
});

export function clampUpdatedAtMs(value, now = Date.now()) {
  const numeric = Number(value);
  const base = Number.isFinite(numeric) && numeric > 0 ? numeric : now;
  return Math.min(Math.max(0, Math.floor(base)), now + MAX_FUTURE_SKEW_MS);
}

export function sanitizePreferences(input) {
  const src = isPlainObject(input) ? input : {};
  const rawVis = isPlainObject(src.moduleVisibility) ? src.moduleVisibility : {};

  return {
    themeMode: ALLOWED_THEME_MODES.has(src.themeMode)
      ? src.themeMode
      : DEFAULT_PREFERENCES.themeMode,
    accentPalette: ALLOWED_ACCENT_PALETTES.has(src.accentPalette)
      ? src.accentPalette
      : DEFAULT_PREFERENCES.accentPalette,
    uiDensity: ALLOWED_UI_DENSITIES.has(src.uiDensity)
      ? src.uiDensity
      : DEFAULT_PREFERENCES.uiDensity,
    fontScale: ALLOWED_FONT_SCALES.has(src.fontScale)
      ? src.fontScale
      : DEFAULT_PREFERENCES.fontScale,
    showDecimals: typeof src.showDecimals === 'boolean'
      ? src.showDecimals
      : DEFAULT_PREFERENCES.showDecimals,
    privacyMode: typeof src.privacyMode === 'boolean'
      ? src.privacyMode
      : DEFAULT_PREFERENCES.privacyMode,
    privacyMaskStyle: ALLOWED_PRIVACY_MASK_STYLES.has(src.privacyMaskStyle)
      ? src.privacyMaskStyle
      : DEFAULT_PREFERENCES.privacyMaskStyle,
    moduleVisibility: {
      showPersonalLedger: typeof rawVis.showPersonalLedger === 'boolean'
        ? rawVis.showPersonalLedger
        : DEFAULT_PREFERENCES.moduleVisibility.showPersonalLedger,
      showSavingsAssets: typeof rawVis.showSavingsAssets === 'boolean'
        ? rawVis.showSavingsAssets
        : DEFAULT_PREFERENCES.moduleVisibility.showSavingsAssets,
      showAnnualExpenses: typeof rawVis.showAnnualExpenses === 'boolean'
        ? rawVis.showAnnualExpenses
        : DEFAULT_PREFERENCES.moduleVisibility.showAnnualExpenses,
    },
  };
}

const LOCALHOST_ORIGIN_RE = /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/i;

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', 1);

// Security headers
app.use((_req, res, next) => {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
  res.setHeader('X-Frame-Options', 'SAMEORIGIN');
  next();
});

// Simple CORS allowing same-origin + localhost dev
app.use((req, res, next) => {
  const origin = req.headers.origin;
  if (origin) {
    let isAllowed = LOCALHOST_ORIGIN_RE.test(origin);
    if (!isAllowed) {
      const reqHost = req.get('host');
      if (reqHost) {
        try {
          isAllowed = new URL(origin).host === reqHost;
        } catch {
          isAllowed = false;
        }
      }
    }
    if (isAllowed) {
      res.setHeader('Access-Control-Allow-Origin', origin);
      res.setHeader('Vary', 'Origin');
      res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
      res.setHeader(
        'Access-Control-Allow-Headers',
        'Content-Type, Authorization, X-App-Code, X-Device-Token'
      );
    }
  }

  if (req.method === 'OPTIONS') {
    res.status(204).end();
    return;
  }
  next();
});

app.use(express.json({ limit: '2mb' }));

function normalizeAppCode(value) {
  return typeof value === 'string' ? value.trim().toUpperCase() : '';
}

function isPlainObject(value) {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) {
    return false;
  }
  const proto = Object.getPrototypeOf(value);
  return proto === Object.prototype || proto === null;
}

function safeCompareHex(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false;
  if (a.length === 0 || a.length !== b.length) return false;
  const bufA = Buffer.from(a, 'utf8');
  const bufB = Buffer.from(b, 'utf8');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function resolveWebUrl(req, appCode) {
  const configured = process.env.PUBLIC_WEB_URL?.trim();
  if (configured) {
    return `${configured.replace(/\/+$/, '')}/v/${appCode}`;
  }
  const host = req.get('host') || `localhost:${Number(process.env.PORT || 8080)}`;
  const protocol = req.protocol === 'https' || req.get('x-forwarded-proto') === 'https'
    ? 'https'
    : 'http';
  return `${protocol}://${host}/v/${appCode}`;
}

function serializeRecord(data) {
  return {
    appCode: data.appCode,
    syncKey: data.syncKey,
    entityType: data.entityType,
    payload: data.payload || {},
    deleted: Boolean(data.deleted),
    source: data.source || 'android',
    updatedAtMs: Number(data.updatedAtMs || 0),
  };
}

function serializePreferences(data) {
  if (!data || typeof data !== 'object') return null;
  const { ownerId: _ownerId, updatedAt: _updatedAt, ...rest } = data;
  return rest;
}

async function revokeOwnerVaultLink(ownerUid) {
  if (!ownerUid) return false;
  const linkRef = db.collection(VAULT_LINKS_COL).doc(ownerUid);
  const linkSnap = await linkRef.get();
  if (!linkSnap.exists) return false;
  await linkRef.update({
    revoked: true,
    totpVerifiedUntil: Timestamp.fromMillis(0),
    updatedAt: FieldValue.serverTimestamp(),
  });
  return true;
}

async function requireDeviceAuth(req, res, next) {
  try {
    const appCode = normalizeAppCode(req.get('X-App-Code'));
    const deviceToken = req.get('X-Device-Token');

    if (!isValidAppCode(appCode)) {
      res.status(401).json({ error: 'Geçersiz uygulama kodu.' });
      return;
    }
    if (typeof deviceToken !== 'string' || deviceToken.trim().length < 16) {
      res.status(401).json({ error: 'Cihaz doğrulama anahtarı eksik.' });
      return;
    }

    const ref = db.collection(DEVICES_COL).doc(appCode);
    const snap = await ref.get();
    if (!snap.exists) {
      res.status(401).json({ error: 'Cihaz kaydı bulunamadı.' });
      return;
    }

    const data = snap.data();
    const providedHash = sha256Hex(deviceToken.trim());
    if (!safeCompareHex(providedHash, data.deviceTokenHash)) {
      res.status(401).json({ error: 'Geçersiz cihaz anahtarı.' });
      return;
    }

    req.device = { appCode, data, ref };
    next();
  } catch (err) {
    next(err);
  }
}

async function requireWebAuth(req, res, next) {
  const authHeader = req.get('Authorization') || '';
  if (!authHeader.startsWith('Bearer ')) {
    res.status(401).json({ error: 'Firebase kimlik doğrulama belirteci gerekli.' });
    return;
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken) {
    res.status(401).json({ error: 'Firebase kimlik doğrulama belirteci boş.' });
    return;
  }

  try {
    req.user = await adminAuth.verifyIdToken(idToken);
    next();
  } catch {
    res.status(401).json({ error: 'Oturum doğrulanamadı. Lütfen yeniden giriş yapın.' });
  }
}

// --- API Routes ---

app.get('/api/health', (_req, res) => {
  res.json({ ok: true, service: 'vadeplan-web' });
});

app.post('/api/devices/register', async (req, res, next) => {
  try {
    const body = isPlainObject(req.body) ? req.body : {};
    const existingCode = normalizeAppCode(body.existingAppCode || body.appCode);
    const existingToken = typeof body.existingDeviceToken === 'string'
      ? body.existingDeviceToken.trim()
      : '';
    const deviceName = typeof body.deviceName === 'string'
      ? body.deviceName.trim().slice(0, 80)
      : '';

    if (existingCode && existingToken) {
      if (!isValidAppCode(existingCode)) {
        res.status(400).json({ error: 'Geçersiz uygulama kodu formatı.' });
        return;
      }
      const ref = db.collection(DEVICES_COL).doc(existingCode);
      const snap = await ref.get();
      if (!snap.exists) {
        res.status(401).json({ error: 'Mevcut cihaz kaydı bulunamadı.' });
        return;
      }
      const data = snap.data();
      if (!safeCompareHex(sha256Hex(existingToken), data.deviceTokenHash)) {
        res.status(401).json({ error: 'Cihaz anahtarı doğrulanamadı.' });
        return;
      }
      res.json({
        appCode: existingCode,
        totpSecretBase32: data.totpSecretBase32,
        deviceToken: existingToken,
        webUrl: resolveWebUrl(req, existingCode),
        webAccessEnabled: data.webAccessEnabled !== false,
        linkedEmail: data.ownerEmail || null,
      });
      return;
    }

    const totpSecretBase32 = generateTotpSecret(20);
    const deviceToken = generateDeviceToken();
    const deviceTokenHash = sha256Hex(deviceToken);

    let createdAppCode = null;
    for (let attempt = 0; attempt < 10; attempt++) {
      const candidate = generateAppCode();
      const ref = db.collection(DEVICES_COL).doc(candidate);
      try {
        await ref.create({
          appCode: candidate,
          deviceName,
          totpSecretBase32,
          deviceTokenHash,
          webAccessEnabled: true,
          ownerUid: null,
          ownerEmail: '',
          lastUsedTotpStep: -1,
          failedAttempts: 0,
          failedWindowStartMs: 0,
          lockedUntilMs: 0,
          lastSyncAtMs: 0,
          pendingPreferences: null,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
        createdAppCode = candidate;
        break;
      } catch (err) {
        // ALREADY_EXISTS (gRPC code 6) -> retry with a new app code
        if (err && (err.code === 6 || err.code === 'already-exists')) {
          continue;
        }
        throw err;
      }
    }

    if (!createdAppCode) {
      res.status(503).json({ error: 'Benzersiz uygulama kodu üretilemedi. Tekrar deneyin.' });
      return;
    }

    res.status(201).json({
      appCode: createdAppCode,
      totpSecretBase32,
      deviceToken,
      webUrl: resolveWebUrl(req, createdAppCode),
      webAccessEnabled: true,
      linkedEmail: null,
    });
  } catch (err) {
    next(err);
  }
});

app.get('/api/devices/status', requireDeviceAuth, async (req, res, next) => {
  try {
    const { appCode, data } = req.device;
    const ownerUid = data.ownerUid || null;
    let activeSessionCount = 0;

    if (ownerUid) {
      const linkSnap = await db.collection(VAULT_LINKS_COL).doc(ownerUid).get();
      if (linkSnap.exists) {
        const link = linkSnap.data();
        const verifiedUntilMs = link.totpVerifiedUntil?.toMillis?.() ?? 0;
        if (!link.revoked && link.appCode === appCode && verifiedUntilMs > Date.now()) {
          activeSessionCount = 1;
        }
      }
    }

    res.json({
      appCode,
      webAccessEnabled: data.webAccessEnabled !== false,
      linked: Boolean(ownerUid),
      linkedEmail: data.ownerEmail || null,
      activeSessionCount,
      lastSyncAtMs: Number(data.lastSyncAtMs || 0),
    });
  } catch (err) {
    next(err);
  }
});

app.post('/api/devices/rotate-totp', requireDeviceAuth, async (req, res, next) => {
  try {
    const { appCode, data, ref } = req.device;
    const totpSecretBase32 = generateTotpSecret(20);

    await ref.update({
      totpSecretBase32,
      lastUsedTotpStep: -1,
      failedAttempts: 0,
      failedWindowStartMs: 0,
      lockedUntilMs: 0,
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (data.ownerUid) {
      await revokeOwnerVaultLink(data.ownerUid);
    }

    res.json({ appCode, totpSecretBase32 });
  } catch (err) {
    next(err);
  }
});

app.post('/api/devices/revoke-sessions', requireDeviceAuth, async (req, res, next) => {
  try {
    const { data } = req.device;
    if (data.ownerUid) {
      await revokeOwnerVaultLink(data.ownerUid);
    }
    res.json({ ok: true, revoked: true });
  } catch (err) {
    next(err);
  }
});

app.post('/api/devices/toggle-access', requireDeviceAuth, async (req, res, next) => {
  try {
    const { data, ref } = req.device;
    if (typeof req.body?.enabled !== 'boolean') {
      res.status(400).json({ error: 'enabled alanı boolean olmalıdır.' });
      return;
    }

    const enabled = req.body.enabled;
    await ref.update({
      webAccessEnabled: enabled,
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (!enabled && data.ownerUid) {
      await revokeOwnerVaultLink(data.ownerUid);
    }

    res.json({ ok: true, webAccessEnabled: enabled });
  } catch (err) {
    next(err);
  }
});

app.post('/api/sync/push', requireDeviceAuth, async (req, res, next) => {
  try {
    const { appCode, data: deviceData, ref: deviceRef } = req.device;
    const body = isPlainObject(req.body) ? req.body : {};
    const serverTimeMs = Date.now();

    const rawRecords = body.records;
    if (rawRecords !== undefined && !Array.isArray(rawRecords)) {
      res.status(400).json({ error: 'records alanı bir dizi olmalıdır.' });
      return;
    }

    // Deduplicate by syncKey keeping highest updatedAtMs
    const recordMap = new Map();
    if (Array.isArray(rawRecords)) {
      for (let i = 0; i < rawRecords.length; i++) {
        const sanitized = stripForbiddenTaxFields(rawRecords[i]);
        const validation = validateSyncRecord(sanitized);
        if (!validation.valid) {
          res.status(400).json({
            error: `records[${i}]: ${validation.message}`,
            code: validation.error,
          });
          return;
        }
        const rec = {
          ...validation.record,
          updatedAtMs: clampUpdatedAtMs(validation.record.updatedAtMs, serverTimeMs),
        };
        const prev = recordMap.get(rec.syncKey);
        if (!prev || rec.updatedAtMs >= prev.updatedAtMs) {
          recordMap.set(rec.syncKey, rec);
        }
      }
    }

    const records = Array.from(recordMap.values());
    let pushed = 0;

    for (let i = 0; i < records.length; i += MAX_BATCH_SIZE) {
      const chunk = records.slice(i, i + MAX_BATCH_SIZE);
      const refs = chunk.map((r) => db.collection(RECORDS_COL).doc(`${appCode}__${r.syncKey}`));
      const existingSnaps = await db.getAll(...refs);

      const batch = db.batch();
      let chunkWrites = 0;

      for (let j = 0; j < chunk.length; j++) {
        const rec = chunk[j];
        const snap = existingSnaps[j];
        const existingData = snap.exists ? snap.data() : null;
        const existingUpdatedAtMs = existingData ? Number(existingData.updatedAtMs || 0) : -1;

        if (existingData && rec.updatedAtMs < existingUpdatedAtMs) {
          continue;
        }

        batch.set(refs[j], {
          ownerId: deviceData.ownerUid || existingData?.ownerId || '',
          appCode,
          syncKey: rec.syncKey,
          entityType: rec.entityType,
          payload: rec.payload,
          deleted: rec.deleted,
          source: 'android',
          updatedAtMs: rec.updatedAtMs,
          updatedAt: FieldValue.serverTimestamp(),
        });
        chunkWrites++;
        pushed++;
      }

      if (chunkWrites > 0) {
        await batch.commit();
      }
    }

    const deviceUpdates = {
      lastSyncAtMs: serverTimeMs,
      updatedAt: FieldValue.serverTimestamp(),
    };

    if (body.preferences !== undefined && isPlainObject(body.preferences)) {
      const cleanedPrefs = sanitizePreferences(body.preferences);
      const prefUpdatedAtMs = clampUpdatedAtMs(body.preferences.updatedAtMs, serverTimeMs);

      const prefsPayload = {
        ...cleanedPrefs,
        appCode,
        source: 'android',
        updatedAtMs: prefUpdatedAtMs,
      };

      const existingPendingMs = Number(deviceData.pendingPreferences?.updatedAtMs || 0);
      if (!deviceData.pendingPreferences || prefUpdatedAtMs >= existingPendingMs) {
        deviceUpdates.pendingPreferences = prefsPayload;
      }

      if (deviceData.ownerUid) {
        const prefRef = db.collection(PREFS_COL).doc(deviceData.ownerUid);
        const prefSnap = await prefRef.get();
        const existingPrefMs = prefSnap.exists ? Number(prefSnap.data()?.updatedAtMs || 0) : -1;
        if (!prefSnap.exists || prefUpdatedAtMs >= existingPrefMs) {
          await prefRef.set({
            ...prefsPayload,
            ownerId: deviceData.ownerUid,
            updatedAt: FieldValue.serverTimestamp(),
          });
        }
      }
    }

    await deviceRef.update(deviceUpdates);

    res.json({ ok: true, pushed, serverTimeMs });
  } catch (err) {
    next(err);
  }
});

app.get('/api/sync/pull', requireDeviceAuth, async (req, res, next) => {
  try {
    const { appCode, data: deviceData } = req.device;
    const rawSince = Number(req.query.since ?? 0);
    const since = Number.isFinite(rawSince) && rawSince > 0 ? Math.trunc(rawSince) : 0;

    // Single-field equality query avoids composite index requirement on Starter Tier
    const snap = await db.collection(RECORDS_COL).where('appCode', '==', appCode).get();
    const records = [];
    for (const doc of snap.docs) {
      const data = doc.data();
      if (Number(data.updatedAtMs || 0) >= since) {
        records.push(serializeRecord(data));
      }
    }
    records.sort((a, b) => a.updatedAtMs - b.updatedAtMs);

    let preferences = deviceData.pendingPreferences
      ? serializePreferences(deviceData.pendingPreferences)
      : null;

    if (deviceData.ownerUid) {
      const prefSnap = await db.collection(PREFS_COL).doc(deviceData.ownerUid).get();
      if (prefSnap.exists) {
        preferences = serializePreferences(prefSnap.data());
      }
    }

    res.json({ records, preferences, serverTimeMs: Date.now() });
  } catch (err) {
    next(err);
  }
});

app.get('/api/sync/stream', requireDeviceAuth, (req, res) => {
  const { appCode, data: deviceData } = req.device;

  res.setHeader('Content-Type', 'text/event-stream');
  res.setHeader('Cache-Control', 'no-cache, no-transform');
  res.setHeader('Connection', 'keep-alive');
  res.setHeader('X-Accel-Buffering', 'no');
  res.flushHeaders?.();

  res.write(': connected\n\n');

  let closed = false;
  let initialRecords = true;
  let initialPrefs = true;
  let currentOwnerUid = deviceData.ownerUid || null;
  let unsubPrefs = null;
  let unsubRecords = null;
  let unsubDevice = null;

  const sendEvent = (eventName, payload) => {
    if (closed) return;
    res.write(`event: ${eventName}\ndata: ${JSON.stringify(payload)}\n\n`);
  };

  const attachPrefsListener = (ownerUid) => {
    if (!ownerUid || unsubPrefs) return;
    initialPrefs = true;
    unsubPrefs = db
      .collection(PREFS_COL)
      .doc(ownerUid)
      .onSnapshot(
        (snap) => {
          if (initialPrefs) {
            initialPrefs = false;
            return;
          }
          if (!snap.exists) return;
          const data = snap.data();
          if (data?.source === 'web' || data?.source !== 'android') {
            sendEvent('preferences', serializePreferences(data));
          }
        },
        (err) => {
          console.error('[SSE prefs error]', appCode, err?.message || err);
        }
      );
  };

  const cleanup = () => {
    if (closed) return;
    closed = true;
    clearInterval(heartbeat);
    if (unsubRecords) {
      unsubRecords();
      unsubRecords = null;
    }
    if (unsubPrefs) {
      unsubPrefs();
      unsubPrefs = null;
    }
    if (unsubDevice) {
      unsubDevice();
      unsubDevice = null;
    }
    res.end();
  };

  const heartbeat = setInterval(() => {
    if (!closed) {
      res.write(': heartbeat\n\n');
    }
  }, SSE_HEARTBEAT_MS);

  unsubRecords = db
    .collection(RECORDS_COL)
    .where('appCode', '==', appCode)
    .onSnapshot(
      (snap) => {
        if (initialRecords) {
          initialRecords = false;
          return;
        }
        for (const change of snap.docChanges()) {
          if (change.type === 'added' || change.type === 'modified') {
            const data = change.doc.data();
            sendEvent('record', serializeRecord(data));
          } else if (change.type === 'removed') {
            const data = change.doc.data();
            sendEvent('record', { ...serializeRecord(data), deleted: true });
          }
        }
      },
      (err) => {
        console.error('[SSE records error]', appCode, err?.message || err);
        sendEvent('error', { error: 'Akış bağlantısı kesildi.' });
        cleanup();
      }
    );

  if (currentOwnerUid) {
    attachPrefsListener(currentOwnerUid);
  } else {
    unsubDevice = db
      .collection(DEVICES_COL)
      .doc(appCode)
      .onSnapshot(
        (snap) => {
          if (!snap.exists) return;
          const nextOwner = snap.data()?.ownerUid || null;
          if (nextOwner && !currentOwnerUid) {
            currentOwnerUid = nextOwner;
            attachPrefsListener(nextOwner);
            if (unsubDevice) {
              unsubDevice();
              unsubDevice = null;
            }
          }
        },
        (err) => {
          console.error('[SSE device error]', appCode, err?.message || err);
        }
      );
  }

  req.on('close', cleanup);
});

app.post('/api/web/verify-totp', requireWebAuth, async (req, res, next) => {
  try {
    const body = isPlainObject(req.body) ? req.body : {};
    const appCode = normalizeAppCode(body.appCode);
    const code = String(body.code ?? '').replace(/\s+/g, '');

    if (!isValidAppCode(appCode)) {
      res.status(400).json({ error: 'Geçersiz uygulama kodu formatı (VP-XXXX-XXXX).' });
      return;
    }

    const deviceRef = db.collection(DEVICES_COL).doc(appCode);
    const linkRef = db.collection(VAULT_LINKS_COL).doc(req.user.uid);
    const now = Date.now();

    const txResult = await db.runTransaction(async (tx) => {
      const snap = await tx.get(deviceRef);
      if (!snap.exists) {
        return { status: 404, body: { error: 'Bu uygulama kodu bulunamadı.' } };
      }

      const device = snap.data();
      if (device.webAccessEnabled === false) {
        return { status: 403, body: { error: 'Bu cihaz için web erişimi kapatılmış.' } };
      }

      const lockedUntilMs = Number(device.lockedUntilMs || 0);
      if (lockedUntilMs > now) {
        return {
          status: 429,
          body: {
            error: 'Çok fazla hatalı deneme nedeniyle erişim geçici olarak kilitlendi.',
            lockedUntilMs,
          },
        };
      }

      if (device.ownerUid && device.ownerUid !== req.user.uid) {
        return {
          status: 403,
          body: { error: 'Bu uygulama başka bir Google hesabına bağlı.' },
        };
      }

      const verification = verifyTotp(
        device.totpSecretBase32,
        code,
        now,
        Number(device.lastUsedTotpStep ?? -1),
        1
      );

      if (!verification.valid) {
        const prevWindowStart = Number(device.failedWindowStartMs || 0);
        const withinWindow = prevWindowStart > 0 && now - prevWindowStart <= FAILED_WINDOW_MS;
        const failedWindowStartMs = withinWindow ? prevWindowStart : now;
        const failedAttempts = withinWindow ? Number(device.failedAttempts || 0) + 1 : 1;
        const nextLockedUntilMs = failedAttempts >= MAX_FAILED_ATTEMPTS ? now + LOCKOUT_MS : 0;

        tx.update(deviceRef, {
          failedAttempts,
          failedWindowStartMs,
          lockedUntilMs: nextLockedUntilMs,
          updatedAt: FieldValue.serverTimestamp(),
        });

        if (nextLockedUntilMs > 0) {
          return {
            status: 429,
            body: {
              error: 'Çok fazla hatalı deneme. Lütfen 15 dakika sonra tekrar deneyin.',
              lockedUntilMs: nextLockedUntilMs,
            },
          };
        }

        let errorMessage = '6 haneli doğrulama kodu hatalı.';
        if (verification.reason === 'REPLAY') {
          errorMessage = 'Bu 6 haneli kod zaten kullanıldı. Yeni kodun gelmesini bekleyin.';
        } else if (verification.reason === 'FORMAT') {
          errorMessage = 'Lütfen 6 haneli sayısal doğrulama kodunu girin.';
        }

        return {
          status: 401,
          body: {
            error: errorMessage,
            reason: verification.reason,
          },
        };
      }

      const totpVerifiedUntilMs = now + TOTP_SESSION_MS;
      const linkedEmail = req.user.email || device.ownerEmail || '';

      tx.update(deviceRef, {
        lastUsedTotpStep: verification.step,
        failedAttempts: 0,
        failedWindowStartMs: 0,
        lockedUntilMs: 0,
        ownerUid: req.user.uid,
        ownerEmail: linkedEmail,
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(linkRef, {
        ownerId: req.user.uid,
        appCode,
        linkedEmail,
        revoked: false,
        totpVerifiedUntil: Timestamp.fromMillis(totpVerifiedUntilMs),
        updatedAt: FieldValue.serverTimestamp(),
      });

      return {
        status: 200,
        totpVerifiedUntilMs,
        linkedEmail,
        pendingPreferences: device.pendingPreferences || null,
      };
    });

    if (txResult.status !== 200) {
      res.status(txResult.status).json(txResult.body);
      return;
    }

    // Backfill ownerId on pre-synced financial_records where ownerId is empty
    const recSnap = await db.collection(RECORDS_COL).where('appCode', '==', appCode).get();
    const toBackfill = recSnap.docs.filter((doc) => {
      const ownerId = doc.data()?.ownerId;
      return !ownerId || ownerId === '';
    });

    let backfilledCount = 0;
    for (let i = 0; i < toBackfill.length; i += MAX_BATCH_SIZE) {
      const chunk = toBackfill.slice(i, i + MAX_BATCH_SIZE);
      const batch = db.batch();
      for (const doc of chunk) {
        batch.update(doc.ref, { ownerId: req.user.uid });
      }
      await batch.commit();
      backfilledCount += chunk.length;
    }

    // Initialize or re-bind app_preferences strictly sanitized
    const prefRef = db.collection(PREFS_COL).doc(req.user.uid);
    const prefSnap = await prefRef.get();
    if (!prefSnap.exists && txResult.pendingPreferences && isPlainObject(txResult.pendingPreferences)) {
      const cleaned = sanitizePreferences(txResult.pendingPreferences);
      await prefRef.set({
        ...cleaned,
        ownerId: req.user.uid,
        appCode,
        source: txResult.pendingPreferences.source === 'web' ? 'web' : 'android',
        updatedAtMs: clampUpdatedAtMs(txResult.pendingPreferences.updatedAtMs, now),
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else if (prefSnap.exists && prefSnap.data()?.appCode !== appCode) {
      const existingPrefs = prefSnap.data();
      const cleaned = sanitizePreferences(existingPrefs);
      await prefRef.set({
        ...cleaned,
        ownerId: req.user.uid,
        appCode,
        source: existingPrefs?.source === 'web' ? 'web' : 'android',
        updatedAtMs: clampUpdatedAtMs(now, now),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    res.json({
      ok: true,
      appCode,
      totpVerifiedUntilMs: txResult.totpVerifiedUntilMs,
      linkedEmail: txResult.linkedEmail,
      backfilledCount,
    });
  } catch (err) {
    next(err);
  }
});

app.post('/api/web/logout', requireWebAuth, async (req, res, next) => {
  try {
    await revokeOwnerVaultLink(req.user.uid);
    res.json({ ok: true, revoked: true });
  } catch (err) {
    next(err);
  }
});

// Unknown API routes return JSON 404 instead of SPA index.html
app.all('/api/{*splat}', (_req, res) => {
  res.status(404).json({ error: 'API endpoint bulunamadı.' });
});

// Static dist serving & Express 5 SPA fallback
const distDir = path.join(__dirname, 'dist');
const indexHtmlPath = path.join(distDir, 'index.html');

if (existsSync(distDir)) {
  app.use(express.static(distDir, { index: false }));
}

function serveSpa(_req, res) {
  if (existsSync(indexHtmlPath)) {
    res.sendFile(indexHtmlPath);
    return;
  }
  res.status(503).send('VadePlan web build (dist/index.html) not found.');
}

app.get('/privacy', (_req, res) => {
  const p = path.join(distDir, 'privacy.html');
  if (existsSync(p)) {
    res.sendFile(p);
    return;
  }
  res.status(404).send('Privacy policy not found.');
});

app.get('/terms', (_req, res) => {
  const p = path.join(distDir, 'terms.html');
  if (existsSync(p)) {
    res.sendFile(p);
    return;
  }
  res.status(404).send('Terms of service not found.');
});

app.get('/v/:appCode', serveSpa);
app.get('/{*splat}', serveSpa);

// Error handler
app.use((err, _req, res, _next) => {
  if (err && err.type === 'entity.too.large') {
    res.status(413).json({ error: 'İstek boyutu sınırı (2MB) aşıldı.' });
    return;
  }
  if (err instanceof SyntaxError && 'status' in err && err.status === 400) {
    res.status(400).json({ error: 'Geçersiz JSON gövdesi.' });
    return;
  }
  console.error('[Server error]', err);
  res.status(500).json({ error: 'Sunucu hatası oluştu.' });
});

const port = Number(process.env.PORT || 8080);
const host = process.env.K_SERVICE ? '0.0.0.0' : '127.0.0.1';

const isDirectRun = process.argv[1] && path.resolve(process.argv[1]) === __filename;
if (isDirectRun) {
  app.listen(port, host, () => {
    console.log(`VadePlan server running at http://localhost:${port}`);
  });
}
