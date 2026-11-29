import 'server-only';
import { logger } from './logger';
import { hosts } from './config';

const ME_URL = `${process.env.MEMBERS_API_URL ?? `${hosts.member}/members`}/me`;

type Claims = Record<string, unknown>;

/**
 * Reads the payload of a JWT WITHOUT verifying it. Only for display (a greeting): the backend verifies the token
 * on every API call, and nothing here grants access.
 */
export function tokenClaims(token: string): Claims {
  try {
    const part = token.split('.')[1];
    if (!part) return {};
    const json = Buffer.from(part.replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8');
    const claims = JSON.parse(json);
    return claims && typeof claims === 'object' ? claims : {};
  } catch {
    return {};
  }
}

const clean = (v: unknown) => (typeof v === 'string' && v.trim() ? v.trim().slice(0, 50) : null);

/** The signed-in user has no member record (GET /members/me answered 404). */
export class MemberNotFoundError extends Error {}
/** The access token was rejected (401). */
export class SessionExpiredError extends Error {}
/** The token is valid but not allowed to read its own member (403). */
export class ForbiddenError extends Error {}
/** The member service failed (5xx). */
export class ServerError extends Error {}
const PAGE_ERRORS = [MemberNotFoundError, SessionExpiredError, ForbiddenError, ServerError];

/**
 * Calls GET /members/me with the Bearer token (the member service takes the email from the token's `sub`).
 * Returns the member's first name, or null when the lookup fails for a reason the page can live without (unreachable, other statuses).
 * Throws MemberNotFoundError (404), SessionExpiredError (401), ForbiddenError (403) and ServerError (5xx) so the page can react.
 */
export async function fetchMyFirstName(token: string): Promise<string | null> {
  try {
    const res = await fetch(ME_URL, { headers: { Authorization: `Bearer ${token}` }, cache: 'no-store' });
    if (res.status === 404) throw new MemberNotFoundError();
    if (res.status === 401) throw new SessionExpiredError();
    if (res.status === 403) throw new ForbiddenError();
    if (res.status >= 500) throw new ServerError();
    if (!res.ok) {
      logger.warn('profile: /members/me failed', { status: res.status });
      return null;
    }
    return clean((await res.json())?.firstName);
  } catch (e) {
    if (PAGE_ERRORS.some((E) => e instanceof E)) throw e;
    logger.warn('profile: /members/me unreachable', { error: e });
    return null;
  }
}
