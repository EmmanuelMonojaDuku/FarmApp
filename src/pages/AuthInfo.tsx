import { Link } from 'react-router-dom';
import { OpenAppButton } from '../components/AppLinks';
import { PageHeader, Narrow } from './Page';

type Kind = 'login' | 'register' | 'forgot' | 'verify';

const copy: Record<Kind, { title: string; intro: string; steps: string[]; note?: string; open: string }> = {
  login: {
    title: 'Sign in', open: 'Open the app to sign in',
    intro: 'ShambaHub accounts and your farm dashboard live in the ShambaHub app. There is no separate website login.',
    steps: ['Open the ShambaHub app.', 'On the Sign In tab, enter your email and password, or choose Sign in with Google.', 'You go straight to your farm dashboard. Team members only see the modules their role allows.'],
    note: 'Already signed in on your phone? The app opens your dashboard directly.',
  },
  register: {
    title: 'Create your account', open: 'Get the app to create an account',
    intro: 'Create your account and register your farm in the ShambaHub app.',
    steps: ['Install and open the ShambaHub app.', 'Choose the Register Farm tab and enter your details, or sign in with Google.', 'Follow the farm setup: name, location and currency.', 'Add your first enterprise and start recording activity.'],
  },
  forgot: {
    title: 'Forgot your password?', open: 'Open the app to reset it',
    intro: 'Passwords are reset inside the app.',
    steps: ['On the Sign In tab choose Forgot Password.', 'Enter the email address you registered with.', 'The app shows a one-time code on that same device. Enter it and choose a new password (at least 6 characters).'],
    note: 'ShambaHub does not send password-reset emails. Accounts that use Google sign-in are managed through your Google account instead.',
  },
  verify: {
    title: 'Email verification', open: 'Open the app',
    intro: 'ShambaHub does not currently send verification emails.',
    steps: ['Accounts created with an email and password can be used straight away.', 'In the app, Settings shows whether your email is marked as verified. The “verify” button there marks it on your own say-so; it does not check your inbox.', 'Accounts that use Google sign-in are marked verified because Google has verified the address.'],
    note: 'If real email verification is added, this page and the Help Centre will be updated.',
  },
};

export default function AuthInfo({ kind }: { kind: Kind }) {
  const c = copy[kind];
  return (
    <>
      <PageHeader title={c.title} intro={c.intro} />
      <Narrow>
        <ol className="list-decimal space-y-3 pl-6 text-stone-700">{c.steps.map((s) => <li key={s}>{s}</li>)}</ol>
        {c.note && <p className="mt-6 rounded-xl bg-harvest-light p-4 text-sm text-stone-800">{c.note}</p>}
        <div className="mt-8 flex flex-wrap items-center gap-3">
          <OpenAppButton label={c.open} />
          {kind !== 'login' && <Link to="/login" className="btn btn-secondary">Sign In</Link>}
          {kind !== 'register' && <Link to="/register" className="btn btn-secondary">Create Account</Link>}
        </div>
        <p className="mt-8 text-sm text-stone-600">Need help? Visit the <Link to="/help" className="underline">Help Centre</Link> or <Link to="/contact" className="underline">contact us</Link>.</p>
      </Narrow>
    </>
  );
}
