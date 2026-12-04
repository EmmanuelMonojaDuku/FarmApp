import { Link } from 'react-router-dom';
export default function NotFound() {
  return (
    <div className="container-x py-24 text-center">
      <p className="text-sm font-semibold uppercase tracking-wider text-harvest">404</p>
      <h1 className="mt-2 text-4xl font-extrabold text-brand-900">Page not found</h1>
      <p className="mt-3 text-stone-600">The page you are looking for does not exist or has moved.</p>
      <Link to="/" className="btn btn-primary mt-6">Back to home</Link>
    </div>
  );
}
