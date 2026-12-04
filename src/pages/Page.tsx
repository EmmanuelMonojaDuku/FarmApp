import type { ReactNode } from 'react';

export function PageHeader({ title, intro }: { title: string; intro?: string }) {
  return (
    <div className="bg-gradient-to-b from-brand-50 to-canvas">
      <div className="container-x py-12 sm:py-16">
        <h1 className="text-4xl font-extrabold tracking-tight text-brand-900 sm:text-5xl">{title}</h1>
        {intro && <p className="mt-4 max-w-3xl text-lg text-stone-600">{intro}</p>}
      </div>
    </div>
  );
}
export const Narrow = ({ children }: { children: ReactNode }) => <div className="container-x max-w-4xl py-10">{children}</div>;
