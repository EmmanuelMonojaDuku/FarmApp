import { Link } from 'react-router-dom';
import { Smartphone } from 'lucide-react';
import { androidLink } from '../lib/content';

/** The farm-management dashboard lives in the ShambaHub app, so web sign-in/registration point there. */
export function OpenAppButton({ label = 'Get the app', className = 'btn btn-primary' }: { label?: string; className?: string }) {
  if (androidLink) return <a className={className} href={androidLink} rel="noopener">{<Smartphone size={18} aria-hidden />}{label}</a>;
  return <span className={`${className} cursor-not-allowed opacity-60`} role="note" aria-disabled="true"><Smartphone size={18} aria-hidden />App link coming soon</span>;
}

export const SignInLink = ({ className = 'btn btn-secondary' }: { className?: string }) => <Link to="/login" className={className}>Sign In</Link>;
export const GetStartedLink = ({ className = 'btn btn-primary', label = 'Get Started' }: { className?: string; label?: string }) =>
  <Link to="/register" className={className}>{label}</Link>;
