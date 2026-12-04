export type ContactInput = { name: string; email: string; subject: string; message: string; website?: string };
export type ContactErrors = Partial<Record<'name' | 'email' | 'subject' | 'message', string>>;

export const LIMITS = { name: 100, email: 200, subject: 150, messageMin: 10, message: 2000 } as const;
export const COOLDOWN_MS = 60_000;
export const MIN_FILL_MS = 3_000;

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

export function validateContact(i: ContactInput): ContactErrors {
  const e: ContactErrors = {};
  const name = i.name.trim(), email = i.email.trim(), subject = i.subject.trim(), message = i.message.trim();
  if (!name) e.name = 'Please enter your name';
  else if (name.length > LIMITS.name) e.name = `Name must be at most ${LIMITS.name} characters`;
  if (!email) e.email = 'Please enter your email address';
  else if (email.length > LIMITS.email || !EMAIL.test(email)) e.email = 'Please enter a valid email address';
  if (!subject) e.subject = 'Please enter a subject';
  else if (subject.length > LIMITS.subject) e.subject = `Subject must be at most ${LIMITS.subject} characters`;
  if (!message) e.message = 'Please enter a message';
  else if (message.length < LIMITS.messageMin) e.message = `Message must be at least ${LIMITS.messageMin} characters`;
  else if (message.length > LIMITS.message) e.message = `Message must be at most ${LIMITS.message} characters`;
  return e;
}

export type SpamVerdict = { ok: true } | { ok: false; reason: 'honeypot' | 'too-fast' | 'cooldown'; waitMs?: number };

/** Cheap, client-side abuse checks. The real limits are enforced by firestore.rules. */
export function spamCheck(i: ContactInput, openedAt: number, now: number, lastSentAt: number | null): SpamVerdict {
  if (i.website && i.website.trim() !== '') return { ok: false, reason: 'honeypot' };
  if (now - openedAt < MIN_FILL_MS) return { ok: false, reason: 'too-fast' };
  if (lastSentAt && now - lastSentAt < COOLDOWN_MS) return { ok: false, reason: 'cooldown', waitMs: COOLDOWN_MS - (now - lastSentAt) };
  return { ok: true };
}

export function mailtoLink(to: string, i: ContactInput) {
  const q = new URLSearchParams({ subject: i.subject.trim(), body: `${i.message.trim()}\n\n${i.name.trim()} <${i.email.trim()}>` });
  return `mailto:${to}?${q.toString().replace(/\+/g, '%20')}`;
}

const LAST_KEY = 'shambahub.contact.lastSentAt';
export const readLastSent = (): number | null => {
  try { const v = Number(localStorage.getItem(LAST_KEY)); return Number.isFinite(v) && v > 0 ? v : null; } catch { return null; }
};
export const writeLastSent = (t: number) => { try { localStorage.setItem(LAST_KEY, String(t)); } catch { /* storage blocked: rules still limit rate */ } };
