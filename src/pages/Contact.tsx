import { useRef, useState, type FormEvent } from 'react';
import { Mail, MapPin, Phone, CheckCircle2, AlertTriangle } from 'lucide-react';
import { location, phone, supportEmail } from '../lib/content';
import { LIMITS, mailtoLink, readLastSent, spamCheck, validateContact, writeLastSent, type ContactErrors, type ContactInput } from '../lib/contact';
import { firebaseConfigured } from '../lib/env';
import { PageHeader } from './Page';

type Status = { kind: 'idle' } | { kind: 'sending' } | { kind: 'sent' } | { kind: 'error'; text: string } | { kind: 'mailto'; href: string };
const TBC = 'To be confirmed';
const field = 'mt-1 block w-full rounded-lg border border-stone-300 bg-white px-3 py-2.5 text-stone-900 shadow-sm focus:border-brand-700';

export default function Contact() {
  const openedAt = useRef(Date.now());
  const [v, setV] = useState<ContactInput>({ name: '', email: '', subject: '', message: '', website: '' });
  const [errors, setErrors] = useState<ContactErrors>({});
  const [status, setStatus] = useState<Status>({ kind: 'idle' });
  const set = (k: keyof ContactInput) => (e: { target: { value: string } }) => setV((p) => ({ ...p, [k]: e.target.value }));

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    const errs = validateContact(v);
    setErrors(errs);
    if (Object.keys(errs).length) return;
    const verdict = spamCheck(v, openedAt.current, Date.now(), readLastSent());
    if (!verdict.ok) {
      // A filled honeypot gets a fake success so bots learn nothing; humans who are too quick or repeat get a hint.
      if (verdict.reason === 'honeypot') { setStatus({ kind: 'sent' }); return; }
      setStatus({ kind: 'error', text: verdict.reason === 'cooldown' ? `Please wait ${Math.ceil((verdict.waitMs ?? 0) / 1000)} seconds before sending another message.` : 'That was very quick. Please check your message and try again.' });
      if (verdict.reason === 'too-fast') openedAt.current = Date.now() - 2000;
      return;
    }
    if (!firebaseConfigured) {
      if (supportEmail) setStatus({ kind: 'mailto', href: mailtoLink(supportEmail, v) });
      else setStatus({ kind: 'error', text: 'Messages cannot be sent from this site yet because contact details have not been configured.' });
      return;
    }
    setStatus({ kind: 'sending' });
    try {
      const { sendContactMessage } = await import('../lib/firebase'); // loads the Firebase SDK only when a message is sent
      await sendContactMessage(v);
      writeLastSent(Date.now());
      setStatus({ kind: 'sent' });
      setV({ name: '', email: '', subject: '', message: '', website: '' });
    } catch (err) {
      const code = (err as { code?: string }).code ?? '';
      setStatus({ kind: 'error', text: code.includes('permission-denied') ? 'We could not accept that message right now. If you just sent one, please wait a minute and try again.' : 'Your message could not be sent. Check your connection and try again.' });
    }
  }

  const err = (k: keyof ContactErrors) => errors[k] && <p id={`${k}-err`} className="mt-1 text-sm text-red-700" role="alert">{errors[k]}</p>;
  const a = (k: keyof ContactErrors) => ({ 'aria-invalid': !!errors[k], 'aria-describedby': errors[k] ? `${k}-err` : undefined });

  return (
    <>
      <PageHeader title="Contact us" intro="Questions, feedback or support requests: send us a message." />
      <div className="container-x grid gap-10 pb-16 lg:grid-cols-3">
        <form onSubmit={onSubmit} noValidate className="space-y-5 rounded-2xl border border-stone-200 bg-white p-6 shadow-sm lg:col-span-2" aria-label="Contact form">
          <div className="grid gap-5 sm:grid-cols-2">
            <div><label htmlFor="name" className="font-medium text-stone-800">Name</label>
              <input id="name" name="name" autoComplete="name" maxLength={LIMITS.name} value={v.name} onChange={set('name')} className={field} {...a('name')} />{err('name')}</div>
            <div><label htmlFor="email" className="font-medium text-stone-800">Email</label>
              <input id="email" name="email" type="email" autoComplete="email" maxLength={LIMITS.email} value={v.email} onChange={set('email')} className={field} {...a('email')} />{err('email')}</div>
          </div>
          <div><label htmlFor="subject" className="font-medium text-stone-800">Subject</label>
            <input id="subject" name="subject" maxLength={LIMITS.subject} value={v.subject} onChange={set('subject')} className={field} {...a('subject')} />{err('subject')}</div>
          <div><label htmlFor="message" className="font-medium text-stone-800">Message</label>
            <textarea id="message" name="message" rows={6} maxLength={LIMITS.message} value={v.message} onChange={set('message')} className={field} {...a('message')} />
            <p className="mt-1 text-xs text-stone-500">{v.message.length}/{LIMITS.message}</p>{err('message')}</div>
          {/* Honeypot: invisible to people and assistive tech, tempting to bots. */}
          <div aria-hidden="true" style={{ position: 'absolute', left: '-10000px', width: 1, height: 1, overflow: 'hidden' }}>
            <label>Leave this field empty<input tabIndex={-1} autoComplete="off" name="website" value={v.website} onChange={set('website')} /></label>
          </div>
          <div className="flex flex-wrap items-center gap-4">
            <button className="btn btn-primary" type="submit" disabled={status.kind === 'sending'}>{status.kind === 'sending' ? 'Sending…' : 'Send message'}</button>
            <p className="text-xs text-stone-500">By sending this form you agree to our handling of your message as described in the privacy policy.</p>
          </div>
          <div aria-live="polite">
            {status.kind === 'sent' && <p className="flex items-start gap-2 rounded-lg bg-brand-50 p-3 text-brand-900"><CheckCircle2 className="mt-0.5 shrink-0" size={18} aria-hidden />Thank you. Your message has been sent and we will reply by email.</p>}
            {status.kind === 'error' && <p className="flex items-start gap-2 rounded-lg bg-red-50 p-3 text-red-800"><AlertTriangle className="mt-0.5 shrink-0" size={18} aria-hidden />{status.text}</p>}
            {status.kind === 'mailto' && <p className="rounded-lg bg-harvest-light p-3 text-stone-800">Online sending is not set up on this site. <a className="font-semibold underline" href={status.href}>Open your email app</a> to send this message to us.</p>}
          </div>
        </form>
        <aside className="space-y-4" aria-label="Contact details">
          <h2 className="text-xl font-bold text-brand-900">Other ways to reach us</h2>
          <p className="flex items-start gap-3"><Mail className="mt-1 text-brand-700" size={18} aria-hidden /><span><span className="block text-sm text-stone-500">Support email</span>{supportEmail ? <a className="font-medium text-brand-800 underline" href={`mailto:${supportEmail}`}>{supportEmail}</a> : TBC}</span></p>
          <p className="flex items-start gap-3"><Phone className="mt-1 text-brand-700" size={18} aria-hidden /><span><span className="block text-sm text-stone-500">Phone</span>{phone ?? TBC}</span></p>
          <p className="flex items-start gap-3"><MapPin className="mt-1 text-brand-700" size={18} aria-hidden /><span><span className="block text-sm text-stone-500">Location</span>{location ?? TBC}</span></p>
        </aside>
      </div>
    </>
  );
}
