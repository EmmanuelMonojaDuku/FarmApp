import { about, config } from '../lib/content';
import { GetStartedLink } from '../components/AppLinks';
import { PageHeader } from './Page';

export default function About() {
  return (
    <>
      <PageHeader title={`About ${config.brand}`} intro={about.intro} />
      <div className="container-x grid gap-12 pb-16">
        <section aria-labelledby="bg"><h2 id="bg" className="h2">Background</h2><p className="mt-3 max-w-3xl text-stone-700">{about.background}</p></section>
        <section className="grid gap-6 md:grid-cols-2">
          <div className="rounded-2xl bg-brand-900 p-6 text-white"><h2 className="text-2xl font-bold">Our mission</h2><p className="mt-2 text-brand-100">{about.mission}</p></div>
          <div className="rounded-2xl bg-harvest-light p-6"><h2 className="text-2xl font-bold text-brand-900">Our vision</h2><p className="mt-2 text-stone-800">{about.vision}</p></div>
        </section>
        <section aria-labelledby="vals"><h2 id="vals" className="h2">Core values</h2>
          <ul className="mt-6 grid gap-5 sm:grid-cols-2">{about.values.map((v) => <li key={v.title} className="rounded-2xl border border-stone-200 bg-white p-5"><h3 className="font-semibold text-brand-900">{v.title}</h3><p className="mt-1 text-sm text-stone-600">{v.body}</p></li>)}</ul></section>
        <section aria-labelledby="prob"><h2 id="prob" className="h2">The problem we address</h2><p className="mt-3 max-w-3xl text-stone-700">{about.problem}</p></section>
        <section aria-labelledby="ops"><h2 id="ops" className="h2">Supporting different farming operations</h2>
          <ul className="mt-6 grid gap-5 sm:grid-cols-2">{about.operations.map((v) => <li key={v.title} className="rounded-2xl bg-mist p-5"><h3 className="font-semibold text-brand-900">{v.title}</h3><p className="mt-1 text-sm text-stone-700">{v.body}</p></li>)}</ul></section>
        <section aria-labelledby="aud"><h2 id="aud" className="h2">Who it is for</h2>
          <ul className="mt-4 list-disc space-y-1 pl-6 text-stone-700">{about.audience.map((a) => <li key={a}>{a}</li>)}</ul></section>
        <p><GetStartedLink label="Create your account" /></p>
      </div>
    </>
  );
}
