import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import {
  base32Encode,
  base32Decode,
  generateTotpSecret,
  generateTotp,
  verifyTotp,
  generateAppCode,
  generateDeviceToken,
  sha256Hex,
  isValidAppCode,
  validateSyncRecord,
  stripForbiddenTaxFields,
  ALLOWED_ENTITY_TYPES,
} from '../src/lib/totp.js';
import { sanitizePreferences, clampUpdatedAtMs } from '../server.js';

// RFC 6238 Appendix B ASCII seed: "12345678901234567890"
const RFC_SECRET_BASE32 = base32Encode(Buffer.from('12345678901234567890', 'ascii'));

describe('Base32 encode/decode', () => {
  it('round-trips arbitrary byte arrays and empty buffers', () => {
    assert.equal(base32Encode(Buffer.alloc(0)), '');
    assert.deepEqual(base32Decode(''), Buffer.alloc(0));

    const samples = [
      Buffer.from('f'),
      Buffer.from('fo'),
      Buffer.from('foo'),
      Buffer.from('foob'),
      Buffer.from('fooba'),
      Buffer.from('foobar'),
      crypto.randomBytes(20),
      crypto.randomBytes(37),
    ];

    for (const buf of samples) {
      const encoded = base32Encode(buf);
      assert.equal(encoded.includes('='), false, 'Should not include padding');
      assert.equal(encoded, encoded.toUpperCase(), 'Should be uppercase');
      assert.deepEqual(base32Decode(encoded), buf);
    }
  });

  it('matches RFC 4648 test vectors without padding', () => {
    assert.equal(base32Encode(Buffer.from('foobar')), 'MZXW6YTBOI');
    assert.equal(base32Encode(Buffer.from('12345678901234567890')), 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ');
  });

  it('tolerates lowercase, spaces, hyphens, and padding when decoding', () => {
    const decoded = base32Decode('mzxw6-ytboi===');
    assert.equal(decoded.toString('utf8'), 'foobar');
  });

  it('rejects invalid Base32 characters', () => {
    assert.throws(() => base32Decode('INVALID!1'), /Invalid Base32 character/);
  });
});

describe('RFC 6238 TOTP generation', () => {
  const vectors = [
    { t: 59, expected8: '94287082', expected6: '287082' },
    { t: 1111111109, expected8: '07081804', expected6: '081804' },
    { t: 1111111111, expected8: '14050471', expected6: '050471' },
    { t: 1234567890, expected8: '89005924', expected6: '005924' },
    { t: 2000000000, expected8: '69279037', expected6: '279037' },
  ];

  for (const { t, expected8, expected6 } of vectors) {
    it(`matches RFC 6238 SHA-1 vector at t=${t}`, () => {
      assert.equal(generateTotp(RFC_SECRET_BASE32, t * 1000, 30, 8), expected8);
      assert.equal(generateTotp(RFC_SECRET_BASE32, t * 1000, 30, 6), expected6);
    });
  }

  it('generates 20-byte (32 char) unique Base32 secrets by default', () => {
    const s1 = generateTotpSecret();
    const s2 = generateTotpSecret();
    assert.equal(s1.length, 32);
    assert.equal(s2.length, 32);
    assert.notEqual(s1, s2);
    assert.equal(base32Decode(s1).length, 20);
  });
});

describe('verifyTotp (window drift + anti-replay)', () => {
  const baseEpochMs = 1_234_567_890 * 1000;
  const baseStep = Math.floor(baseEpochMs / 1000 / 30);

  it('accepts exact current step', () => {
    const code = generateTotp(RFC_SECRET_BASE32, baseEpochMs);
    const res = verifyTotp(RFC_SECRET_BASE32, code, baseEpochMs, -1, 1);
    assert.deepEqual(res, { valid: true, step: baseStep });
  });

  it('accepts ±1 step window drift and rejects ±2 steps', () => {
    const prevCode = generateTotp(RFC_SECRET_BASE32, baseEpochMs - 30_000);
    const nextCode = generateTotp(RFC_SECRET_BASE32, baseEpochMs + 30_000);
    const oldCode = generateTotp(RFC_SECRET_BASE32, baseEpochMs - 60_000);
    const futureCode = generateTotp(RFC_SECRET_BASE32, baseEpochMs + 60_000);

    assert.deepEqual(verifyTotp(RFC_SECRET_BASE32, prevCode, baseEpochMs, -1, 1), {
      valid: true,
      step: baseStep - 1,
    });
    assert.deepEqual(verifyTotp(RFC_SECRET_BASE32, nextCode, baseEpochMs, -1, 1), {
      valid: true,
      step: baseStep + 1,
    });
    assert.deepEqual(verifyTotp(RFC_SECRET_BASE32, oldCode, baseEpochMs, -1, 1), {
      valid: false,
      step: null,
      reason: 'MISMATCH',
    });
    assert.deepEqual(verifyTotp(RFC_SECRET_BASE32, futureCode, baseEpochMs, -1, 1), {
      valid: false,
      step: null,
      reason: 'MISMATCH',
    });
  });

  it('enforces anti-replay when step <= lastUsedStep', () => {
    const code = generateTotp(RFC_SECRET_BASE32, baseEpochMs);
    const replaySame = verifyTotp(RFC_SECRET_BASE32, code, baseEpochMs, baseStep, 1);
    assert.deepEqual(replaySame, { valid: false, step: baseStep, reason: 'REPLAY' });

    const replayOlder = verifyTotp(RFC_SECRET_BASE32, code, baseEpochMs, baseStep + 1, 1);
    assert.deepEqual(replayOlder, { valid: false, step: baseStep, reason: 'REPLAY' });

    const nextCode = generateTotp(RFC_SECRET_BASE32, baseEpochMs + 30_000);
    const acceptedNewer = verifyTotp(RFC_SECRET_BASE32, nextCode, baseEpochMs, baseStep, 1);
    assert.deepEqual(acceptedNewer, { valid: true, step: baseStep + 1 });
  });

  it('rejects malformed codes with FORMAT reason', () => {
    for (const bad of ['', '12345', '1234567', '12ab56', null, undefined]) {
      const res = verifyTotp(RFC_SECRET_BASE32, bad, baseEpochMs, -1, 1);
      assert.equal(res.valid, false);
      assert.equal(res.step, null);
      assert.equal(res.reason, 'FORMAT');
    }
  });
});

describe('App codes & device tokens', () => {
  it('generates valid VP-XXXX-XXXX app codes without ambiguous characters', () => {
    for (let i = 0; i < 50; i++) {
      const code = generateAppCode();
      assert.equal(isValidAppCode(code), true, `Expected valid appCode: ${code}`);
      assert.equal(/[IO01]/.test(code.slice(3)), false, `Ambiguous char in ${code}`);
    }
  });

  it('validates app code format strictly', () => {
    assert.equal(isValidAppCode('VP-ABCD-2345'), true);
    assert.equal(isValidAppCode('vp-abcd-2345'), false);
    assert.equal(isValidAppCode('VP-AB0D-2345'), false);
    assert.equal(isValidAppCode('VP-AB1D-2345'), false);
    assert.equal(isValidAppCode('VP-ABID-2345'), false);
    assert.equal(isValidAppCode('VP-ABOD-2345'), false);
    assert.equal(isValidAppCode('XX-ABCD-2345'), false);
    assert.equal(isValidAppCode('VP-ABC-2345'), false);
  });

  it('generates 64-char hex device tokens and deterministic SHA-256 digests', () => {
    const t1 = generateDeviceToken();
    const t2 = generateDeviceToken();
    assert.match(t1, /^[0-9a-f]{64}$/);
    assert.notEqual(t1, t2);
    assert.equal(
      sha256Hex('hello'),
      '2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824'
    );
  });
});

describe('validateSyncRecord & tax field stripping', () => {
  it('accepts valid records for every allowed entity type', () => {
    for (const entityType of ALLOWED_ENTITY_TYPES) {
      const res = validateSyncRecord({
        syncKey: `item_${entityType.toLowerCase()}-1`,
        entityType,
        payload: { title: 'Test', amount: 1500 },
        deleted: false,
        updatedAtMs: 1700000000000,
      });
      assert.equal(res.valid, true);
      assert.equal(res.record.entityType, entityType);
    }
  });

  it('rejects invalid entityType and invalid syncKey', () => {
    assert.equal(
      validateSyncRecord({
        syncKey: 'ok_key',
        entityType: 'UNKNOWN',
        payload: {},
      }).error,
      'INVALID_ENTITY_TYPE'
    );

    for (const badKey of ['', 'has space', 'slash/key', 'a'.repeat(81)]) {
      assert.equal(
        validateSyncRecord({
          syncKey: badKey,
          entityType: 'DEBT',
          payload: {},
        }).error,
        'INVALID_SYNC_KEY'
      );
    }
  });

  it('rejects KKDF/BSMV fields at top-level or nested inside payload', () => {
    for (const key of ['includeKkdfBsmv', 'kkdf', 'bsmv', 'KKDF', 'BSMV']) {
      const nested = validateSyncRecord({
        syncKey: 'debt_1',
        entityType: 'DEBT',
        payload: { title: 'Kredi', nested: { [key]: true } },
      });
      assert.equal(nested.valid, false);
      assert.equal(nested.error, 'FORBIDDEN_FIELD');

      const topLevel = validateSyncRecord({
        syncKey: 'debt_1',
        entityType: 'DEBT',
        [key]: 15,
        payload: { title: 'Kredi' },
      });
      assert.equal(topLevel.valid, false);
      assert.equal(topLevel.error, 'FORBIDDEN_FIELD');
    }
  });

  it('strips KKDF/BSMV fields cleanly before validation', () => {
    const raw = {
      syncKey: 'debt_2',
      entityType: 'DEBT',
      includeKkdfBsmv: true,
      payload: {
        title: 'İhtiyaç Kredisi',
        rate: 3.49,
        kkdf: 15,
        bsmv: 15,
        meta: { includeKkdfBsmv: false, bank: 'X' },
      },
    };
    const cleaned = stripForbiddenTaxFields(raw);
    const res = validateSyncRecord(cleaned);
    assert.equal(res.valid, true);
    assert.deepEqual(res.record.payload, {
      title: 'İhtiyaç Kredisi',
      rate: 3.49,
      meta: { bank: 'X' },
    });
  });
});

describe('sanitizePreferences & clampUpdatedAtMs', () => {
  it('preserves valid allow-listed preference fields and drops extra keys', () => {
    const out = sanitizePreferences({
      themeMode: 'AMOLED',
      accentPalette: 'BOSPHORUS_NAVY',
      uiDensity: 'COMPACT',
      fontScale: 'LARGE',
      showDecimals: false,
      privacyMode: true,
      privacyMaskStyle: 'ASTERISKS',
      moduleVisibility: {
        showPersonalLedger: false,
        showSavingsAssets: true,
        showAnnualExpenses: false,
        extraSecretFlag: true,
      },
      ownerId: 'spoofed',
      admin: true,
      includeKkdfBsmv: true,
    });

    assert.deepEqual(out, {
      themeMode: 'AMOLED',
      accentPalette: 'BOSPHORUS_NAVY',
      uiDensity: 'COMPACT',
      fontScale: 'LARGE',
      showDecimals: false,
      privacyMode: true,
      privacyMaskStyle: 'ASTERISKS',
      moduleVisibility: {
        showPersonalLedger: false,
        showSavingsAssets: true,
        showAnnualExpenses: false,
      },
    });
  });

  it('falls back to safe defaults on invalid enums or non-boolean values', () => {
    const out = sanitizePreferences({
      themeMode: 'NEON_PINK',
      accentPalette: 'INVALID',
      uiDensity: 123,
      fontScale: 'HUGE',
      showDecimals: 'yes',
      privacyMode: 1,
      privacyMaskStyle: 'BLANK',
      moduleVisibility: {
        showPersonalLedger: 'nope',
        showSavingsAssets: null,
        showAnnualExpenses: undefined,
      },
    });

    assert.deepEqual(out, {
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
    });
  });

  it('clamps updatedAtMs to [0, now + 300_000] integers', () => {
    const now = 1_700_000_000_000;
    assert.equal(clampUpdatedAtMs(now - 5000.7, now), now - 5001);
    assert.equal(clampUpdatedAtMs(now + 10_000, now), now + 10_000);
    assert.equal(clampUpdatedAtMs(now + 999_999_999, now), now + 300_000);
    assert.equal(clampUpdatedAtMs(-100, now), now);
    assert.equal(clampUpdatedAtMs('not-a-number', now), now);
    assert.equal(Number.isInteger(clampUpdatedAtMs(now + 123.45, now)), true);
  });
});
