import { Link } from 'react-router-dom';
import { faqs } from '../lib/content';
import { PageHeader } from './Page';

export default function Help() {
  const groups = [...new Set(faqs.map((f) => f.group))];
  return (
    <>
      <PageHeader title="Help Centre" intro="Answers about the features ShambaHub offers today." />
      <div className="container-x max-w-4xl pb-16">
        <nav aria-label="Topics" className="mb-8 flex flex-wrap gap-2">
          {groups.map((g) => <a key={g} href={`#${g.replace(/\W+/g, '-').toLowerCase()}`} className="rounded-full bg-mist px-4 py-1.5 text-sm font-medium text-brand-900 hover:bg-brand-100">{g}</a>)}
        </nav>
        {groups.map((g) => (
          <section key={g} id={g.replace(/\W+/g, '-').toLowerCase()} className="mb-10 scroll-mt-24">
            <h2 className="text-2xl font-bold text-brand-900">{g}</h2>
            <div className="mt-4 space-y-3">
              {faqs.filter((f) => f.group === g).map((f) => (
                <details key={f.q} className="group rounded-xl border border-stone-200 bg-white p-4">
                  <summary className="cursor-pointer font-semibold text-brand-900">{f.q}</summary>
                  <p className="mt-2 text-stone-700">{f.a}</p>
                </details>
              ))}
            </div>
          </section>
        ))}
        <div className="rounded-2xl bg-brand-50 p-6"><h2 className="text-xl font-bold text-brand-900">Still need help?</h2>
          <p className="mt-1 text-stone-700">Send us a message and we will get back to you.</p>
          <Link to="/contact" className="btn btn-primary mt-4">Contact support</Link></div>
      </div>
    </>
  );
}
