import { describe, expect, it } from 'vitest';
import fs from 'node:fs';
import { COOLDOWN_MS, MIN_FILL_MS, mailtoLink, spamCheck, validateContact } from './contact';
import { about, config, faqs, legal, modules, routeMeta, steps } from './content';
import { knownIcons } from '../components/icons';

const ok = { name: 'Ada', email: 'ada@example.com', subject: 'Hello', message: 'I would like some help please.' };

describe('contact validation', () => {
  it('accepts a valid message', () => expect(validateContact(ok)).toEqual({}));
  it('requires every field', () => {
    const e = validateContact({ name: ' ', email: '', subject: '', message: '' });
    expect(Object.keys(e).sort()).toEqual(['email', 'message', 'name', 'subject']);
  });
  it.each(['nope', 'a@b', 'a b@c.com', '@x.com', 'a@@x.com'])('rejects email %s', (email) => expect(validateContact({ ...ok, email }).email).toBeTruthy());
  it('enforces length limits', () => {
    expect(validateContact({ ...ok, message: 'short' }).message).toBeTruthy();
    expect(validateContact({ ...ok, message: 'x'.repeat(2001) }).message).toBeTruthy();
    expect(validateContact({ ...ok, subject: 'x'.repeat(151) }).subject).toBeTruthy();
    expect(validateContact({ ...ok, name: 'x'.repeat(101) }).name).toBeTruthy();
  });
});

describe('spam protection', () => {
  const t0 = 1_000_000;
  it('flags a filled honeypot', () => expect(spamCheck({ ...ok, website: 'http://spam' }, t0, t0 + 60_000, null)).toMatchObject({ ok: false, reason: 'honeypot' }));
  it('flags instant submissions', () => expect(spamCheck(ok, t0, t0 + MIN_FILL_MS - 1, null)).toMatchObject({ ok: false, reason: 'too-fast' }));
  it('enforces a cooldown between messages', () => {
    expect(spamCheck(ok, t0, t0 + 10_000, t0 + 5_000)).toMatchObject({ ok: false, reason: 'cooldown' });
    expect(spamCheck(ok, t0, t0 + 10_000 + COOLDOWN_MS, t0 + 5_000)).toEqual({ ok: true });
  });
  it('passes a normal human submission', () => expect(spamCheck({ ...ok, website: '' }, t0, t0 + 20_000, null)).toEqual({ ok: true }));
});

describe('mailto fallback', () => {
  it('encodes subject and body safely', () => {
    const h = mailtoLink('help@example.com', { ...ok, subject: 'Hi & bye', message: 'a\nb' });
    expect(h.startsWith('mailto:help@example.com?')).toBe(true);
    expect(h).toContain('subject=Hi%20%26%20bye');
    expect(h).not.toContain('+');
  });
});

describe('site content', () => {
  it('has the 12 modules in order with known icons', () => {
    expect(modules.map((m) => m.name)).toEqual(['Overview and Farm Insights', 'Crop Management', 'Livestock Management', 'Farm Operations', 'Finance', 'People and Workforce', 'Marketplace', 'Planning and Tasks', 'Farm Intelligence', 'Reports and Analytics', 'Notifications', 'Settings']);
    for (const m of modules) { expect(knownIcons).toContain(m.icon); expect(m.capabilities.length).toBeGreaterThan(0); }
  });
  it('has six journey steps and the required tagline', () => {
    expect(steps).toHaveLength(6);
    expect(config.tagline).toBe('One platform. Every farm. Smarter farming.');
  });
  it('covers every required legal section', () => {
    const names = (d: keyof typeof legal) => legal[d].sections.map((s) => s.heading);
    for (const h of ['Information we collect', 'How we use information', 'Access permissions', 'External service providers', 'AI processing and data handling', 'Data retention', 'Your rights', 'Account deletion and data requests', 'Contact']) expect(names('privacy')).toContain(h);
    for (const h of ['Acceptance of terms', 'Account registration', 'User responsibilities', 'Acceptable use', 'Marketplace responsibilities', 'AI-generated recommendations', 'Platform availability', 'Third-party integrations', 'Suspension and termination', 'Limitation of liability', 'Updates to the terms', 'Contact']) expect(names('terms')).toContain(h);
    for (const h of ['Essential storage', 'User preferences', 'Analytics', 'Managing cookies and storage']) expect(names('cookies')).toContain(h);
  });
  it('says AI advice is informational and not professional advice', () => {
    const t = JSON.stringify(legal.terms);
    for (const w of ['veterinary', 'agronomic', 'financial']) expect(t).toContain(w);
  });
  it('does not claim certifications or compliance it cannot back up', () => {
    const all = JSON.stringify({ legal, about, faqs }).toLowerCase();
    for (const w of ['iso 27001', 'soc 2', 'gdpr compliant', 'fully compliant', 'bank-grade', 'military-grade', 'award', 'founded by', 'registered company']) expect(all).not.toContain(w);
  });
  it('help centre only describes things the app does', () => {
    expect(faqs.find((f) => f.q.includes('verification'))!.a).toContain('does not send verification emails');
    expect(faqs.find((f) => f.q.includes('forgot'))!.a).toContain('does not send email');
  });
  it('has metadata for every route and no duplicate titles', () => {
    const paths = routeMeta.map((r) => r.path);
    for (const p of ['/', '/about', '/features', '/how-it-works', '/contact', '/privacy', '/terms', '/cookies', '/help', '/login', '/register', '/forgot-password']) expect(paths).toContain(p);
    expect(new Set(routeMeta.map((r) => r.title)).size).toBe(routeMeta.length);
    for (const r of routeMeta) { expect(r.description.length).toBeGreaterThan(30); expect(r.description.length).toBeLessThan(200); }
  });
  it('referenced public images exist', () => {
    for (const f of ['hero.webp', 'logo-192.webp', 'logo-512.webp', 'favicon.png', 'og-image.jpg']) expect(fs.existsSync(`public/${f}`)).toBe(true);
  });
});
