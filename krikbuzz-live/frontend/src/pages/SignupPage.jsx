import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { UserPlus, AlertCircle } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { extractErrorMessage } from '../services/api';

export default function SignupPage() {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const { signup } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (name.trim().length < 2) {
      setError('Full name must be at least 2 characters.');
      return;
    }
    const trimmedEmail = email.trim();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      setError('Please enter a valid email address.');
      return;
    }
    if (password.length < 6) {
      setError('Password must be at least 6 characters long.');
      return;
    }
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setSubmitting(true);
    try {
      await signup(name.trim(), trimmedEmail, password);
      navigate('/match/demo');
    } catch (err) {
      setError(extractErrorMessage(err, 'Could not create account. Please try again.'));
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
              <h1 className="kb-score-font h2 fw-bold text-white mb-1">Create Fan Account</h1>
              <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
                Join live match predictions, leaderboards, and moderated fan chat. Default role: <strong>FAN</strong>.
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
                <label htmlFor="signup-name" className="form-label small fw-semibold text-light">
                  Full Name
                </label>
                <input
                  id="signup-name"
                  type="text"
                  className="form-control kb-input"
                  placeholder="Rahul Sharma"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  required
                />
              </div>

              <div className="mb-3">
                <label htmlFor="signup-email" className="form-label small fw-semibold text-light">
                  Email address
                </label>
                <input
                  id="signup-email"
                  type="email"
                  className="form-control kb-input"
                  placeholder="fan@example.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  autoComplete="email"
                  required
                />
              </div>

              <div className="mb-3">
                <label htmlFor="signup-password" className="form-label small fw-semibold text-light">
                  Password
                </label>
                <input
                  id="signup-password"
                  type="password"
                  className="form-control kb-input"
                  placeholder="Minimum 6 characters"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="new-password"
                  required
                />
              </div>

              <div className="mb-4">
                <label htmlFor="signup-confirm" className="form-label small fw-semibold text-light">
                  Confirm Password
                </label>
                <input
                  id="signup-confirm"
                  type="password"
                  className="form-control kb-input"
                  placeholder="Re-enter your password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  autoComplete="new-password"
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
                    Creating account...
                  </>
                ) : (
                  <>
                    <UserPlus size={16} />
                    Sign Up
                  </>
                )}
              </button>
            </form>

            <p className="text-center small mt-4 mb-0" style={{ color: 'var(--kb-text-muted)' }}>
              Already have an account?{' '}
              <Link to="/login" className="fw-semibold" style={{ color: 'var(--kb-emerald)' }}>
                Log in
              </Link>
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
