import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { Menu, X, Mail, Phone, MapPin } from 'lucide-react';
import { about, config, location, phone, primaryNav, socials, supportEmail } from '../lib/content';
import { usePageMeta } from '../lib/seo';

const navCls = ({ isActive }: { isActive: boolean }) =>
  `rounded-lg px-3 py-2 text-sm font-medium transition-colors ${isActive ? 'bg-brand-50 text-brand-900' : 'text-stone-700 hover:bg-mist hover:text-brand-900'}`;

function Brand({ light = false }: { light?: boolean }) {
  return (
    <Link to="/" className="flex items-center gap-2" aria-label={`${config.brand} home`}>
      <img src="/logo-192.webp" width={40} height={40} alt="" className="h-10 w-10 rounded-lg" />
      <span className={`text-xl font-bold ${light ? 'text-white' : 'text-brand-900'}`}>{config.brand}</span>
    </Link>
  );
}

function Header() {
  const [open, setOpen] = useState(false);
  const { pathname } = useLocation();
  useEffect(() => { setOpen(false); }, [pathname]);
  useEffect(() => {
    if (!open) return;
    const esc = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false);
    window.addEventListener('keydown', esc);
    return () => window.removeEventListener('keydown', esc);
  }, [open]);
  return (
    <header className="sticky top-0 z-40 border-b border-stone-200 bg-white/95 backdrop-blur">
      <div className="container-x flex h-16 items-center justify-between">
        <Brand />
        <nav aria-label="Main" className="hidden items-center gap-1 lg:flex">
          {primaryNav.map((n) => <NavLink key={n.to} to={n.to} end={n.to === '/'} className={navCls}>{n.label}</NavLink>)}
        </nav>
        <div className="hidden items-center gap-2 lg:flex">
          <Link to="/login" className="btn btn-secondary !py-2">Sign In</Link>
          <Link to="/register" className="btn btn-primary !py-2">Get Started</Link>
        </div>
        <button type="button" className="rounded-lg p-2 text-brand-900 hover:bg-mist lg:hidden" aria-expanded={open} aria-controls="mobile-menu"
          aria-label={open ? 'Close menu' : 'Open menu'} onClick={() => setOpen((o) => !o)}>
          {open ? <X aria-hidden /> : <Menu aria-hidden />}
        </button>
      </div>
      {open && (
        <nav id="mobile-menu" aria-label="Mobile" className="border-t border-stone-200 bg-white lg:hidden">
          <div className="container-x flex flex-col gap-1 py-3">
            {primaryNav.map((n) => <NavLink key={n.to} to={n.to} end={n.to === '/'} className={navCls}>{n.label}</NavLink>)}
            <div className="mt-2 grid grid-cols-2 gap-2">
              <Link to="/login" className="btn btn-secondary">Sign In</Link>
              <Link to="/register" className="btn btn-primary">Get Started</Link>
            </div>
          </div>
        </nav>
      )}
    </header>
  );
}

const col = 'text-sm text-brand-100/90 hover:text-white hover:underline';

function Footer() {
  return (
    <footer className="bg-brand-900 text-brand-100">
      <div className="container-x grid gap-10 py-12 md:grid-cols-5">
        <div className="md:col-span-2">
          <Brand light />
          <p className="mt-3 max-w-sm text-sm text-brand-100/90">{config.tagline} {about.mission}</p>
          {socials.length > 0 && (
            <ul className="mt-4 flex flex-wrap gap-3" aria-label="Social media">
              {socials.map((s) => <li key={s.name}><a className={col} href={s.url} rel="noopener noreferrer" target="_blank">{s.name[0].toUpperCase() + s.name.slice(1)}</a></li>)}
            </ul>
          )}
        </div>
        <nav aria-label="Product"><h2 className="font-semibold text-white">Product</h2>
          <ul className="mt-3 space-y-2"><li><Link className={col} to="/features">Features</Link></li><li><Link className={col} to="/how-it-works">How It Works</Link></li><li><Link className={col} to="/register">Create Account</Link></li><li><Link className={col} to="/login">Sign In</Link></li></ul></nav>
        <nav aria-label="Company"><h2 className="font-semibold text-white">Company</h2>
          <ul className="mt-3 space-y-2"><li><Link className={col} to="/about">About Us</Link></li><li><Link className={col} to="/contact">Contact Us</Link></li></ul>
          <h2 className="mt-6 font-semibold text-white">Support</h2>
          <ul className="mt-3 space-y-2"><li><Link className={col} to="/help">Help Centre</Link></li><li><Link className={col} to="/forgot-password">Forgot password</Link></li></ul></nav>
        <div><nav aria-label="Legal"><h2 className="font-semibold text-white">Legal</h2>
          <ul className="mt-3 space-y-2"><li><Link className={col} to="/privacy">Privacy Policy</Link></li><li><Link className={col} to="/terms">Terms of Service</Link></li><li><Link className={col} to="/cookies">Cookie Policy</Link></li></ul></nav>
          {(supportEmail || phone || location) && (
            <address className="mt-6 space-y-2 text-sm not-italic text-brand-100/90">
              {supportEmail && <p className="flex items-center gap-2"><Mail size={14} aria-hidden /><a className={col} href={`mailto:${supportEmail}`}>{supportEmail}</a></p>}
              {phone && <p className="flex items-center gap-2"><Phone size={14} aria-hidden /><a className={col} href={`tel:${phone.replace(/\s+/g, '')}`}>{phone}</a></p>}
              {location && <p className="flex items-center gap-2"><MapPin size={14} aria-hidden />{location}</p>}
            </address>
          )}
        </div>
      </div>
      <div className="border-t border-white/10 py-4 text-center text-xs text-brand-100/80">
        © {new Date().getFullYear()} {config.operatorName || config.brand}. All rights reserved.
      </div>
    </footer>
  );
}

export default function Layout() {
  const { pathname } = useLocation();
  usePageMeta(pathname.length > 1 ? pathname.replace(/\/$/, '') : pathname);
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  return (
    <div className="flex min-h-screen flex-col">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-2 focus:top-2 focus:z-50 focus:rounded focus:bg-white focus:px-3 focus:py-2">Skip to content</a>
      <Header />
      <main id="main" className="flex-1"><Outlet /></main>
      <Footer />
    </div>
  );
}
