import { steps } from '../lib/content';
import { GetStartedLink } from '../components/AppLinks';
import { PageHeader } from './Page';

export default function HowItWorks() {
  return (
    <>
      <PageHeader title="How ShambaHub works" intro="From your first sign-in to everyday decisions: six steps." />
      <div className="container-x max-w-4xl pb-16">
        <ol className="relative space-y-8 border-l-4 border-brand-100 pl-8">
          {steps.map((s, i) => (
            <li key={s.title} className="relative">
              <span className="absolute -left-[3.25rem] flex h-11 w-11 items-center justify-center rounded-full bg-brand-800 text-lg font-bold text-white ring-4 ring-canvas" aria-hidden>{i + 1}</span>
              <h2 className="text-xl font-bold text-brand-900"><span className="sr-only">Step {i + 1}: </span>{s.title}</h2>
              <p className="mt-1 text-stone-700">{s.body}</p>
            </li>
          ))}
        </ol>
        <div className="mt-12"><GetStartedLink label="Start with step 1" /></div>
      </div>
    </>
  );
}
