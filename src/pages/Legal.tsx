import { Link } from 'react-router-dom';
import { config, legal, privacyEmail, supportEmail, phone, location } from '../lib/content';
import { PageHeader, Narrow } from './Page';

export default function Legal({ doc }: { doc: 'privacy' | 'terms' | 'cookies' }) {
  const d = legal[doc];
  return (
    <>
      <PageHeader title={d.title} intro={d.summary} />
      <Narrow>
        <p className="mb-8 text-sm text-stone-500">Last updated: {config.legalUpdated}{config.operatorName ? ` · ${config.operatorName}` : ''}</p>
        <nav aria-label="On this page" className="mb-10 rounded-xl bg-mist p-4"><ol className="grid gap-1 text-sm sm:grid-cols-2">
          {d.sections.map((s, i) => <li key={s.heading}><a className="text-brand-800 hover:underline" href={`#s${i}`}>{i + 1}. {s.heading}</a></li>)}
        </ol></nav>
        {d.sections.map((s, i) => (
          <section key={s.heading} id={`s${i}`} className="mb-8 scroll-mt-24">
            <h2 className="text-2xl font-bold text-brand-900">{i + 1}. {s.heading}</h2>
            {s.paragraphs.map((p) => <p key={p} className="mt-3 text-stone-700">{p}</p>)}
            {s.bullets && <ul className="mt-3 list-disc space-y-2 pl-6 text-stone-700">{s.bullets.map((b) => <li key={b}>{b}</li>)}</ul>}
            {s.heading === 'Contact' && (
              <p className="mt-3 text-stone-700">
                {(doc === 'privacy' ? privacyEmail : supportEmail) ? <>Email: <a className="font-medium text-brand-800 underline" href={`mailto:${doc === 'privacy' ? privacyEmail : supportEmail}`}>{doc === 'privacy' ? privacyEmail : supportEmail}</a>. </> : null}
                {phone && <>Phone: {phone}. </>}{location && <>Location: {location}. </>}
                You can also use the <Link className="font-medium text-brand-800 underline" to="/contact">Contact page</Link>.
              </p>
            )}
          </section>
        ))}
        <p className="mt-10 text-sm text-stone-500">See also: <Link className="underline" to="/privacy">Privacy Policy</Link> · <Link className="underline" to="/terms">Terms of Service</Link> · <Link className="underline" to="/cookies">Cookie Policy</Link></p>
      </Narrow>
    </>
  );
}
