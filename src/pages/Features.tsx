import { Check } from 'lucide-react';
import { modules } from '../lib/content';
import { GetStartedLink } from '../components/AppLinks';
import { ModuleIcon } from '../components/icons';
import { PageHeader } from './Page';

export default function Features() {
  return (
    <>
      <PageHeader title="Features" intro="Twelve modules that work together, so a record entered once shows up wherever it is needed: in Finance, in Reports and in your alerts." />
      <div className="container-x grid gap-6 pb-16 md:grid-cols-2">
        {modules.map((m, i) => (
          <article key={m.key} id={m.key} className="scroll-mt-24 rounded-2xl border border-stone-200 bg-white p-6 shadow-sm">
            <div className="flex items-center gap-3">
              <span className="flex h-12 w-12 items-center justify-center rounded-xl bg-brand-50 text-brand-800"><ModuleIcon name={m.icon} size={26} /></span>
              <div><p className="text-xs font-semibold uppercase tracking-wide text-harvest">Module {i + 1}</p><h2 className="text-xl font-bold text-brand-900">{m.name}</h2></div>
            </div>
            <p className="mt-3 text-stone-700">{m.summary}</p>
            <ul className="mt-4 space-y-2">{m.capabilities.map((c) => <li key={c} className="flex items-start gap-2 text-sm text-stone-700"><Check size={16} className="mt-0.5 shrink-0 text-brand-600" aria-hidden />{c}</li>)}</ul>
          </article>
        ))}
        <div className="md:col-span-2 mt-4 rounded-2xl bg-brand-900 p-8 text-center text-white">
          <h2 className="text-2xl font-bold">Ready to try it on your farm?</h2>
          <p className="mt-2 text-brand-100">Create an account and register your farm in a few minutes.</p>
          <div className="mt-5"><GetStartedLink className="btn btn-gold" /></div>
        </div>
      </div>
    </>
  );
}
