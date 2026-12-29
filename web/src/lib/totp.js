import crypto from 'node:crypto';

const BASE32_ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
const BASE32_LOOKUP = new Map(
  [...BASE32_ALPHABET].map((ch, idx) => [ch, idx])
);

const APP_CODE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
const APP_CODE_REGEX = /^VP-[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{4}-[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{4}$/;

export const ALLOWED_ENTITY_TYPES = Object.freeze([
  'DEBT',
  'POLICY',
  'INCOME',
  'ASSET',
  'GOAL',
  'LEDGER',
]);

const ENTITY_TYPE_SET = new Set(ALLOWED_ENTITY_TYPES);
const SYNC_KEY_REGEX = /^[a-zA-Z0-9_-]{1,80}$/;
const FORBIDDEN_TAX_KEYS = new Set(['includekkdfbsmv', 'kkdf', 'bsmv']);

/**
 * Encodes a Buffer or Uint8Array to uppercase RFC 4648 Base32 without padding.
 * @param {Buffer|Uint8Array} buf
 * @returns {string}
 */
export function base32Encode(buf) {
  const bytes = Buffer.isBuffer(buf) ? buf : Buffer.from(buf);
  if (bytes.length === 0) return '';

  let bits = 0;
  let value = 0;
  let output = '';

  for (let i = 0; i < bytes.length; i++) {
    value = (value << 8) | bytes[i];
    bits += 8;
    while (bits >= 5) {
      output += BASE32_ALPHABET[(value >>> (bits - 5)) & 31];
      bits -= 5;
    }
  }

  if (bits > 0) {
    output += BASE32_ALPHABET[(value << (5 - bits)) & 31];
  }

  return output;
}

/**
 * Decodes an RFC 4648 Base32 string (ignoring whitespace, hyphens, and '=' padding) to a Buffer.
 * @param {string} str
 * @returns {Buffer}
 */
export function base32Decode(str) {
  if (typeof str !== 'string') {
    throw new TypeError('Base32 input must be a string');
  }

  const cleaned = str.replace(/[\s=-]+/g, '').toUpperCase();
  if (cleaned.length === 0) return Buffer.alloc(0);

  let bits = 0;
  let value = 0;
  const out = [];

  for (let i = 0; i < cleaned.length; i++) {
    const ch = cleaned[i];
    const idx = BASE32_LOOKUP.get(ch);
    if (idx === undefined) {
      throw new Error(`Invalid Base32 character: ${ch}`);
    }
    value = (value << 5) | idx;
    bits += 5;
    if (bits >= 8) {
      out.push((value >>> (bits - 8)) & 0xff);
      bits -= 8;
    }
  }

  return Buffer.from(out);
}

/**
 * Generates a random Base32-encoded TOTP shared secret without padding.
 * @param {number} [bytes=20]
 * @returns {string}
 */
export function generateTotpSecret(bytes = 20) {
  return base32Encode(crypto.randomBytes(bytes));
}

function generateHotpForStep(key, step, digits = 6) {
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(step), 0);

  const hmac = crypto.createHmac('sha1', key).update(counter).digest();
  const offset = hmac[hmac.length - 1] & 0x0f;
  const binary =
    ((hmac[offset] & 0x7f) << 24) |
    ((hmac[offset + 1] & 0xff) << 16) |
    ((hmac[offset + 2] & 0xff) << 8) |
    (hmac[offset + 3] & 0xff);

  const mod = 10 ** digits;
  return String(binary % mod).padStart(digits, '0');
}

/**
 * Generates an RFC 6238 HMAC-SHA1 TOTP code.
 * Matches Android RFC 6238 implementation (SHA-1, 30s period, 6 digits, big-endian 8-byte counter).
 * @param {string} secretBase32
 * @param {number} [epochMs=Date.now()]
 * @param {number} [stepSeconds=30]
 * @param {number} [digits=6]
 * @returns {string}
 */
export function generateTotp(secretBase32, epochMs = Date.now(), stepSeconds = 30, digits = 6) {
  const key = base32Decode(secretBase32);
  const step = Math.floor(epochMs / 1000 / stepSeconds);
  if (step < 0) {
    throw new RangeError('epochMs must be non-negative');
  }
  return generateHotpForStep(key, step, digits);
}

/**
 * Verifies a 6-digit RFC 6238 TOTP code with constant-time comparison and anti-replay protection.
 * @param {string} secretBase32
 * @param {string} code
 * @param {number} [epochMs=Date.now()]
 * @param {number} [lastUsedStep=-1]
 * @param {number} [windowSteps=1]
 * @returns {{ valid: boolean, step: number | null, reason?: 'FORMAT'|'MISMATCH'|'REPLAY' }}
 */
export function verifyTotp(
  secretBase32,
  code,
  epochMs = Date.now(),
  lastUsedStep = -1,
  windowSteps = 1
) {
  if (typeof code !== 'string') {
    return { valid: false, step: null, reason: 'FORMAT' };
  }
  const normalized = code.trim();
  if (!/^\d{6}$/.test(normalized)) {
    return { valid: false, step: null, reason: 'FORMAT' };
  }

  let key;
  try {
    key = base32Decode(secretBase32);
  } catch {
    return { valid: false, step: null, reason: 'MISMATCH' };
  }
  if (key.length === 0) {
    return { valid: false, step: null, reason: 'MISMATCH' };
  }

  const currentStep = Math.floor(epochMs / 1000 / 30);
  const providedBuf = Buffer.from(normalized, 'utf8');

  let matchedValidStep = null;
  let matchedReplayStep = null;

  for (let delta = -windowSteps; delta <= windowSteps; delta++) {
    const candidateStep = currentStep + delta;
    if (candidateStep < 0) continue;

    const expected = generateHotpForStep(key, candidateStep, 6);
    const expectedBuf = Buffer.from(expected, 'utf8');

    const matches = crypto.timingSafeEqual(expectedBuf, providedBuf);
    if (matches) {
      if (candidateStep <= lastUsedStep) {
        if (matchedReplayStep === null || candidateStep > matchedReplayStep) {
          matchedReplayStep = candidateStep;
        }
      } else {
        if (
          matchedValidStep === null ||
          Math.abs(candidateStep - currentStep) < Math.abs(matchedValidStep - currentStep)
        ) {
          matchedValidStep = candidateStep;
        }
      }
    }
  }

  if (matchedValidStep !== null) {
    return { valid: true, step: matchedValidStep };
  }
  if (matchedReplayStep !== null) {
    return { valid: false, step: matchedReplayStep, reason: 'REPLAY' };
  }
  return { valid: false, step: null, reason: 'MISMATCH' };
}

/**
 * Generates an unambiguous app code in VP-XXXX-XXXX format.
 * Uses 32-character Crockford-style alphabet so byte & 31 has zero modulo bias.
 * @returns {string}
 */
export function generateAppCode() {
  const bytes = crypto.randomBytes(8);
  let part1 = '';
  let part2 = '';
  for (let i = 0; i < 4; i++) {
    part1 += APP_CODE_ALPHABET[bytes[i] & 31];
  }
  for (let i = 4; i < 8; i++) {
    part2 += APP_CODE_ALPHABET[bytes[i] & 31];
  }
  return `VP-${part1}-${part2}`;
}

/**
 * Generates a cryptographically secure 32-byte hex device token.
 * @returns {string}
 */
export function generateDeviceToken() {
  return crypto.randomBytes(32).toString('hex');
}

/**
 * Returns the lowercase SHA-256 hex digest of a UTF-8 string.
 * @param {string} str
 * @returns {string}
 */
export function sha256Hex(str) {
  return crypto.createHash('sha256').update(String(str), 'utf8').digest('hex');
}

/**
 * Validates exact VP-XXXX-XXXX format using unambiguous characters.
 * @param {string} str
 * @returns {boolean}
 */
export function isValidAppCode(str) {
  return typeof str === 'string' && APP_CODE_REGEX.test(str);
}

function isPlainObject(value) {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) {
    return false;
  }
  const proto = Object.getPrototypeOf(value);
  return proto === Object.prototype || proto === null;
}

function findForbiddenTaxKey(value, depth = 0) {
  if (depth > 16 || value === null || typeof value !== 'object') {
    return null;
  }
  if (Array.isArray(value)) {
    for (const item of value) {
      const found = findForbiddenTaxKey(item, depth + 1);
      if (found) return found;
    }
    return null;
  }
  for (const key of Object.keys(value)) {
    if (FORBIDDEN_TAX_KEYS.has(key.toLowerCase())) {
      return key;
    }
    const found = findForbiddenTaxKey(value[key], depth + 1);
    if (found) return found;
  }
  return null;
}

/**
 * Recursively strips forbidden KKDF/BSMV tax keys from objects and arrays.
 * @template T
 * @param {T} value
 * @returns {T}
 */
export function stripForbiddenTaxFields(value, depth = 0) {
  if (depth > 16 || value === null || typeof value !== 'object') {
    return value;
  }
  if (Array.isArray(value)) {
    return value.map((item) => stripForbiddenTaxFields(item, depth + 1));
  }
  if (!isPlainObject(value)) {
    return value;
  }
  const cleaned = {};
  for (const [key, val] of Object.entries(value)) {
    if (FORBIDDEN_TAX_KEYS.has(key.toLowerCase())) {
      continue;
    }
    cleaned[key] = stripForbiddenTaxFields(val, depth + 1);
  }
  return cleaned;
}

/**
 * Validates a sync record strictly (rejecting forbidden KKDF/BSMV fields and invalid entity types).
 * @param {unknown} rec
 * @returns {{ valid: true, record: { syncKey: string, entityType: string, payload: Record<string, unknown>, deleted: boolean, updatedAtMs: number } } | { valid: false, error: string, message: string, field?: string }}
 */
export function validateSyncRecord(rec) {
  if (!isPlainObject(rec)) {
    return {
      valid: false,
      error: 'INVALID_RECORD',
      message: 'Sync record must be a plain object.',
    };
  }

  if (typeof rec.syncKey !== 'string' || !SYNC_KEY_REGEX.test(rec.syncKey)) {
    return {
      valid: false,
      error: 'INVALID_SYNC_KEY',
      message: 'syncKey must match /^[a-zA-Z0-9_-]{1,80}$/.',
      field: 'syncKey',
    };
  }

  if (typeof rec.entityType !== 'string' || !ENTITY_TYPE_SET.has(rec.entityType)) {
    return {
      valid: false,
      error: 'INVALID_ENTITY_TYPE',
      message: `entityType must be one of: ${ALLOWED_ENTITY_TYPES.join(', ')}.`,
      field: 'entityType',
    };
  }

  const forbiddenKey = findForbiddenTaxKey(rec);
  if (forbiddenKey) {
    return {
      valid: false,
      error: 'FORBIDDEN_FIELD',
      message: `Forbidden field "${forbiddenKey}" is not allowed.`,
      field: forbiddenKey,
    };
  }

  const deleted = Boolean(rec.deleted);
  let payload = rec.payload;
  if (payload === undefined || payload === null) {
    if (deleted) {
      payload = {};
    } else {
      return {
        valid: false,
        error: 'INVALID_PAYLOAD',
        message: 'payload must be a plain object.',
        field: 'payload',
      };
    }
  } else if (!isPlainObject(payload)) {
    return {
      valid: false,
      error: 'INVALID_PAYLOAD',
      message: 'payload must be a plain object.',
      field: 'payload',
    };
  }

  let updatedAtMs;
  if (rec.updatedAtMs === undefined || rec.updatedAtMs === null) {
    updatedAtMs = Date.now();
  } else if (
    typeof rec.updatedAtMs !== 'number' ||
    !Number.isFinite(rec.updatedAtMs) ||
    rec.updatedAtMs < 0
  ) {
    return {
      valid: false,
      error: 'INVALID_UPDATED_AT',
      message: 'updatedAtMs must be a finite non-negative number.',
      field: 'updatedAtMs',
    };
  } else {
    updatedAtMs = Math.trunc(rec.updatedAtMs);
  }

  return {
    valid: true,
    record: {
      syncKey: rec.syncKey,
      entityType: rec.entityType,
      payload,
      deleted,
      updatedAtMs,
    },
  };
}
