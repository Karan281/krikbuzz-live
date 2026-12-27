import { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { LogIn, AlertCircle } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { extractErrorMessage } from '../services/api';

export default function LoginPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from || '/match/demo';

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    const trimmedEmail = email.trim();
    if (!trimmedEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      setError('Please enter a valid email address.');
      return;
    }
    if (!password || password.length < 6) {
      setError('Password must be at least 6 characters.');
      return;
    }

    setSubmitting(true);
    try {
      const loggedUser = await login(trimmedEmail, password);
      if (loggedUser?.role === 'ADMIN' && !location.state?.from) {
        navigate('/admin');
      } else {
        navigate(redirectTo);
      }
    } catch (err) {
      setError(extractErrorMessage(err, 'Invalid email or password.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="row justify-content-center">
        <div className="col-md-6 col-lg-5">
          <div className="kb-card p-4 p-md-5">
            <div className="mb-4">
              <h1 className="kb-score-font h2 fw-bold text-white mb-1">Welcome back</h1>
              <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
                Log in to predict overs, join fan chat, and ask match questions.
              </p>
            </div>

            {error && (
              <div className="alert alert-danger d-flex align-items-center gap-2 py-2 small border-0 bg-danger bg-opacity-10 text-danger-emphasis" role="alert">
                <AlertCircle size={16} className="flex-shrink-0" />
                <span>{error}</span>
              </div>
            )}

            <form onSubmit={handleSubmit} noValidate>
              <div className="mb-3">
                <label htmlFor="login-email" className="form-label small fw-semibold text-light">
                  Email address
                </label>
                <input
                  id="login-email"
                  type="email"
                  className="form-control kb-input"
                  placeholder="fan@example.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  autoComplete="email"
                  required
                />
              </div>

              <div className="mb-4">
                <label htmlFor="login-password" className="form-label small fw-semibold text-light">
                  Password
                </label>
                <input
                  id="login-password"
                  type="password"
                  className="form-control kb-input"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="current-password"
                  required
                />
              </div>

              <button
                type="submit"
                className="btn btn-kb-primary w-100 py-2 d-inline-flex align-items-center justify-content-center gap-2"
                disabled={submitting}
              >
                {submitting ? (
                  <>
                    <span className="spinner-border spinner-border-sm" role="status" aria-hidden="true" />
                    Signing in...
                  </>
                ) : (
                  <>
                    <LogIn size={16} />
                    Login
                  </>
                )}
              </button>
            </form>

            <div className="kb-subtle-panel p-3 mt-4 small" style={{ color: 'var(--kb-text-muted)' }}>
              <div className="fw-semibold text-light mb-1">Demo Accounts</div>
              <div>Fan: <code>rahul@krikbuzz.live</code> / <code>password123</code></div>
              <div>Admin: <code>admin@krikbuzz.live</code> / <code>admin123</code></div>
            </div>

            <p className="text-center small mt-4 mb-0" style={{ color: 'var(--kb-text-muted)' }}>
              New to Krikbuzz Live?{' '}
              <Link to="/signup" className="fw-semibold" style={{ color: 'var(--kb-emerald)' }}>
                Create a fan account
              </Link>
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
