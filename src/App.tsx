import { lazy, Suspense } from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout';
import Home from './pages/Home';
import NotFound from './pages/NotFound';

const About = lazy(() => import('./pages/About'));
const Features = lazy(() => import('./pages/Features'));
const HowItWorks = lazy(() => import('./pages/HowItWorks'));
const Contact = lazy(() => import('./pages/Contact'));
const Legal = lazy(() => import('./pages/Legal'));
const Help = lazy(() => import('./pages/Help'));
const AuthInfo = lazy(() => import('./pages/AuthInfo'));

/**
 * The website is fully public. The farm dashboard is not part of it: it lives in the ShambaHub app behind its own
 * sign-in, so no authenticated route exists here to protect and /login, /register etc. hand visitors to the app.
 */
export default function App() {
  return (
    <BrowserRouter>
      <Suspense fallback={<p className="p-10 text-center text-stone-500" role="status">Loading…</p>}>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Home />} />
            <Route path="about" element={<About />} />
            <Route path="features" element={<Features />} />
            <Route path="how-it-works" element={<HowItWorks />} />
            <Route path="contact" element={<Contact />} />
            <Route path="privacy" element={<Legal doc="privacy" />} />
            <Route path="terms" element={<Legal doc="terms" />} />
            <Route path="cookies" element={<Legal doc="cookies" />} />
            <Route path="help" element={<Help />} />
            <Route path="login" element={<AuthInfo kind="login" />} />
            <Route path="register" element={<AuthInfo kind="register" />} />
            <Route path="forgot-password" element={<AuthInfo kind="forgot" />} />
            <Route path="verify-email" element={<AuthInfo kind="verify" />} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Routes>
      </Suspense>
    </BrowserRouter>
  );
}
