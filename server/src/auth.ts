import { randomBytes, scryptSync, timingSafeEqual } from 'node:crypto';

/**
 * Slaptažodžių maiša (NFR5). Naudojama scrypt funkcija su atsitiktine druska;
 * saugomas tik formatas „scrypt$<druska>$<maiša>“, pats slaptažodis niekur nesaugomas.
 */
const KEY_LEN = 64;

export function hashPassword(password: string): string {
  const salt = randomBytes(16).toString('hex');
  const hash = scryptSync(password, salt, KEY_LEN).toString('hex');
  return `scrypt$${salt}$${hash}`;
}

export function verifyPassword(password: string, stored: string): boolean {
  const [alg, salt, hash] = stored.split('$');
  if (alg !== 'scrypt' || !salt || !hash) return false;
  const expected = Buffer.from(hash, 'hex');
  const actual = scryptSync(password, salt, expected.length);
  return actual.length === expected.length && timingSafeEqual(actual, expected);
}

/** Atsitiktinis sesijos raktas. */
export const newToken = (): string => randomBytes(32).toString('hex');

export const MIN_PASSWORD_LENGTH = 8;
export const USERNAME_RE = /^[\p{L}\p{N}._-]{3,40}$/u;
