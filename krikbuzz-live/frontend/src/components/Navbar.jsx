import { Link, NavLink, useNavigate } from 'react-router-dom';
import { LogOut, Shield, Menu, X } from 'lucide-react';
import { useState } from 'react';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);

  const handleLogout = () => {
    logout();
    setOpen(false);
    navigate('/');
  };

  return (
    <nav className="navbar navbar-expand-lg kb-navbar py-2">
      <div className="container">
        <Link to="/" className="kb-brand" onClick={() => setOpen(false)}>
          <span className="kb-brand-mark" aria-hidden="true">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
              <circle cx="12" cy="12" r="9" />
              <path d="M7.5 4.8c2.2 3.1 2.2 11.3 0 14.4" />
              <path d="M16.5 4.8c-2.2 3.1-2.2 11.3 0 14.4" />
            </svg>
          </span>
          <span>
            KRIKBUZZ <span style={{ color: 'var(--kb-emerald)' }}>LIVE</span>
          </span>
        </Link>

        <button
          className="navbar-toggler border-0 text-light"
          type="button"
          aria-label="Toggle navigation"
          onClick={() => setOpen((prev) => !prev)}
        >
          {open ? <X size={22} /> : <Menu size={22} />}
        </button>

        <div className={`collapse navbar-collapse ${open ? 'show' : ''}`}>
          <ul className="navbar-nav me-auto ms-lg-4 gap-lg-1 mt-3 mt-lg-0">
            <li className="nav-item">
              <NavLink to="/" end className="nav-link kb-nav-link" onClick={() => setOpen(false)}>
                Home
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/match/demo" className="nav-link kb-nav-link" onClick={() => setOpen(false)}>
                Live Match
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/match/demo/predictions" className="nav-link kb-nav-link" onClick={() => setOpen(false)}>
                Predictions
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/match/demo/leaderboard" className="nav-link kb-nav-link" onClick={() => setOpen(false)}>
                Leaderboard
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/match/demo/chat" className="nav-link kb-nav-link" onClick={() => setOpen(false)}>
                Fan Chat
              </NavLink>
            </li>
            <li className="nav-item">
              <NavLink to="/match/demo/ask" className="nav-link kb-nav-link" onClick={() => setOpen(false)}>
                Ask AI
              </NavLink>
            </li>
            {isAdmin && (
              <li className="nav-item">
                <NavLink to="/admin" className="nav-link kb-nav-link" onClick={() => setOpen(false)}>
                  <Shield size={14} className="me-1 mb-1" />
                  Admin
                </NavLink>
              </li>
            )}
          </ul>

          <div className="d-flex align-items-center gap-2 mt-3 mt-lg-0 pb-2 pb-lg-0">
            {isAuthenticated ? (
              <>
                <div className="d-flex flex-column align-items-lg-end me-2">
                  <span className="fw-semibold small text-light">{user.name}</span>
                  <span className="text-uppercase" style={{ fontSize: '0.68rem', color: isAdmin ? 'var(--kb-amber)' : 'var(--kb-emerald)' }}>
                    {user.role}
                  </span>
                </div>
                <button type="button" className="btn btn-kb-outline btn-sm d-inline-flex align-items-center gap-1" onClick={handleLogout}>
                  <LogOut size={14} />
                  Logout
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="btn btn-kb-outline btn-sm" onClick={() => setOpen(false)}>
                  Login
                </Link>
                <Link to="/signup" className="btn btn-kb-primary btn-sm" onClick={() => setOpen(false)}>
                  Sign Up
                </Link>
              </>
            )}
          </div>
        </div>
      </div>
    </nav>
  );
}
