import site from '../../content/site.json';
import routes from '../../content/routes.json';

export type Module = { key: string; icon: string; name: string; summary: string; capabilities: string[] };
export type LegalSection = { heading: string; paragraphs: string[]; bullets?: string[] };
export type LegalDoc = { title: string; summary: string; sections: LegalSection[] };
export type Faq = { group: string; q: string; a: string };

export const config = site.config;
export const hero = site.hero;
export const modules = site.modules as Module[];
export const steps = site.steps;
export const benefits = site.benefits;
export const about = site.about;
export const faqs = site.faqs as Faq[];
export const legal = site.legal as Record<'privacy' | 'terms' | 'cookies', LegalDoc>;
export const routeMeta = routes as { path: string; title: string; description: string }[];

/** A configured value, or null while it is still a placeholder. Nothing is invented. */
export const configured = (v: string | undefined | null) => (v && v.trim() ? v.trim() : null);

export const supportEmail = configured(config.supportEmail);
export const privacyEmail = configured(config.privacyEmail) ?? supportEmail;
export const phone = configured(config.phone);
export const location = configured(config.location);
export const androidLink = configured(config.appLinks.android);
export const socials = Object.entries(config.social)
  .map(([name, url]) => ({ name, url: configured(url) }))
  .filter((s): s is { name: string; url: string } => !!s.url);

export const primaryNav = [
  { to: '/', label: 'Home' },
  { to: '/about', label: 'About Us' },
  { to: '/features', label: 'Features' },
  { to: '/how-it-works', label: 'How It Works' },
  { to: '/contact', label: 'Contact Us' },
];
