import { Link } from 'react-router-dom';
import { Check, ArrowRight } from 'lucide-react';
import { benefits, config, hero, modules, steps } from '../lib/content';
import { GetStartedLink, SignInLink } from '../components/AppLinks';
import { ModuleIcon } from '../components/icons';

export default function Home() {
  return (
    <>
      <section className="relative overflow-hidden bg-brand-900 text-white">
        <img src="/hero.webp" alt="" width={1600} height={900} fetchPriority="high" className="absolute inset-0 h-full w-full object-cover" />
        <div className="absolute inset-0 bg-gradient-to-r from-brand-900/95 via-brand-900/70 to-brand-900/10" aria-hidden />
        <div className="container-x relative py-20 sm:py-28 lg:py-36">
          <p className="mb-3 inline-block rounded-full bg-white/10 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-harvest-light">{config.brand}</p>
          <h1 className="max-w-3xl text-4xl font-extrabold leading-tight sm:text-5xl lg:text-6xl">{hero.title}</h1>
          <p className="mt-5 max-w-2xl text-lg text-brand-100">{hero.description}</p>
          <p className="mt-3 max-w-2xl text-base text-brand-100/80">{hero.value}</p>
          <div className="mt-8 flex flex-wrap gap-3">
            <GetStartedLink className="btn btn-gold" />
            <SignInLink className="btn bg-white text-brand-900 hover:bg-brand-50" />
          </div>
        </div>
      </section>

      <section className="section" aria-labelledby="features-h">
        <div className="container-x">
          <h2 id="features-h" className="h2">12 modules, one platform</h2>
          <p className="lead max-w-2xl">Everything a farm needs to keep records, handle money, organise people and plan ahead.</p>
          <ul className="mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {modules.map((m) => (
              <li key={m.key} className="rounded-2xl border border-stone-200 bg-white p-5 shadow-sm">
                <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-brand-50 text-brand-800"><ModuleIcon name={m.icon} /></span>
                <h3 className="mt-4 text-lg font-semibold text-brand-900">{m.name}</h3>
                <p className="mt-1 text-sm text-stone-600">{m.summary}</p>
              </li>
            ))}
          </ul>
          <p className="mt-8"><Link to="/features" className="inline-flex items-center gap-1 font-semibold text-brand-800 hover:underline">See every capability <ArrowRight size={16} aria-hidden /></Link></p>
        </div>
      </section>

      <section className="section bg-mist" aria-labelledby="how-h">
        <div className="container-x">
          <h2 id="how-h" className="h2">How it works</h2>
          <ol className="mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {steps.map((s, i) => (
              <li key={s.title} className="rounded-2xl bg-white p-5 shadow-sm">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-harvest font-bold text-white" aria-hidden>{i + 1}</span>
                <h3 className="mt-3 font-semibold text-brand-900">{s.title}</h3>
                <p className="mt-1 text-sm text-stone-600">{s.body}</p>
              </li>
            ))}
          </ol>
          <p className="mt-8"><Link to="/how-it-works" className="inline-flex items-center gap-1 font-semibold text-brand-800 hover:underline">The full journey <ArrowRight size={16} aria-hidden /></Link></p>
        </div>
      </section>

      <section className="section" aria-labelledby="benefits-h">
        <div className="container-x grid items-center gap-10 lg:grid-cols-2">
          <div>
            <h2 id="benefits-h" className="h2">Built to help farmers farm better</h2>
            <p className="lead">Clear records make better decisions possible. ShambaHub keeps them in one place.</p>
          </div>
          <ul className="grid gap-3 sm:grid-cols-2">
            {benefits.map((b) => (
              <li key={b} className="flex items-start gap-3 rounded-xl border border-stone-200 bg-white p-4">
                <Check className="mt-0.5 shrink-0 text-brand-600" size={20} aria-hidden /><span className="font-medium text-stone-800">{b}</span>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section className="bg-brand-800 py-16 text-center text-white" aria-labelledby="cta-h">
        <div className="container-x">
          <h2 id="cta-h" className="text-3xl font-bold sm:text-4xl">Start managing your farm with ShambaHub</h2>
          <p className="mx-auto mt-3 max-w-xl text-brand-100">Create an account, register your farm and record your first activity today.</p>
          <div className="mt-7 flex flex-wrap justify-center gap-3">
            <GetStartedLink className="btn btn-gold" label="Create Account" />
            <SignInLink className="btn bg-white text-brand-900 hover:bg-brand-50" />
          </div>
        </div>
      </section>
    </>
  );
}
