import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { Play, Pause, RotateCcw, Zap, Trash2, Users, Activity, Shield } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { useAuth } from '../context/AuthContext';
import { StatusBadge, LoadingState } from '../components/MatchBadges';

export default function AdminDashboardPage() {
  const { isAuthenticated, isAdmin } = useAuth();
  const [overview, setOverview] = useState(null);
  const [loading, setLoading] = useState(true);
  const [actionBusy, setActionBusy] = useState(false);
  const [message, setMessage] = useState({ type: '', text: '' });

  const loadOverview = useCallback(async () => {
    try {
      const res = await api.get('/api/admin/overview');
      setOverview(res.data);
    } catch (err) {
      setMessage({ type: 'error', text: extractErrorMessage(err, 'Failed to load admin overview.') });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!isAuthenticated || !isAdmin) {
      setLoading(false);
      return;
    }
    loadOverview();
    const interval = window.setInterval(loadOverview, 5000);
    return () => window.clearInterval(interval);
  }, [isAuthenticated, isAdmin, loadOverview]);

  const handleSimulateAction = async (payload, successText) => {
    setActionBusy(true);
    setMessage({ type: '', text: '' });
    try {
      await api.post('/api/matches/demo/simulate', payload);
      setMessage({ type: 'success', text: successText });
      await loadOverview();
    } catch (err) {
      setMessage({ type: 'error', text: extractErrorMessage(err, 'Simulation action failed.') });
    } finally {
      setActionBusy(false);
    }
  };

  const handleStatusChange = async (matchId, status) => {
    setActionBusy(true);
    setMessage({ type: '', text: '' });
    try {
      await api.patch(`/api/admin/matches/${matchId}/status`, { status });
      setMessage({ type: 'success', text: `Match "${matchId}" status updated to ${status}.` });
      await loadOverview();
    } catch (err) {
      setMessage({ type: 'error', text: extractErrorMessage(err, 'Status update failed.') });
    } finally {
      setActionBusy(false);
    }
  };

  const handleDeleteChat = async (id) => {
    try {
      await api.delete(`/api/admin/chat/${id}`);
      await loadOverview();
    } catch (err) {
      setMessage({ type: 'error', text: extractErrorMessage(err, 'Could not delete chat message.') });
    }
  };

  if (!isAuthenticated || !isAdmin) {
    return (
      <div className="container py-5">
        <div className="kb-card p-5 text-center mx-auto" style={{ maxWidth: 520 }}>
          <Shield size={36} className="mb-3" style={{ color: 'var(--kb-amber)' }} />
          <h1 className="kb-score-font h3 fw-bold text-white mb-2">Admin Access Required</h1>
          <p className="small mb-4" style={{ color: 'var(--kb-text-muted)' }}>
            This dashboard is restricted to accounts with the <strong>ADMIN</strong> role. Log in with your admin
            account to control the simulator, match status, users, and chat moderation.
          </p>
          <Link to="/login" state={{ from: '/admin' }} className="btn btn-kb-primary px-4">
            Go to Login
          </Link>
        </div>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="container py-4">
        <LoadingState label="Loading admin console..." />
      </div>
    );
  }

  const demo = overview?.matches?.find((m) => m.id === 'demo');
  const demoInnings = demo?.innings?.find((i) => i.inningsNumber === demo.currentInningsNum) || demo?.innings?.[0];

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4">
        <div>
          <h1 className="kb-score-font h2 fw-bold text-white mb-0">Admin Control Centre</h1>
          <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
            Manage the always-live demo match simulator, match lifecycle, users, and chat moderation.
          </p>
        </div>
        <div className="d-flex align-items-center gap-2">
          <span className="kb-subtle-panel px-3 py-1 small text-light d-inline-flex align-items-center gap-2">
            <Activity size={14} style={{ color: 'var(--kb-emerald)' }} />
            WebSockets: <strong className="tabular-nums">{overview?.connectedWebSockets ?? 0}</strong>
          </span>
          <span className="kb-subtle-panel px-3 py-1 small text-light">
            Gemini AI:{' '}
            <strong style={{ color: overview?.geminiConfigured ? 'var(--kb-emerald)' : 'var(--kb-amber)' }}>
              {overview?.geminiConfigured ? 'Connected' : 'Verified DB Mode'}
            </strong>
          </span>
        </div>
      </div>

      {message.text && (
        <div
          className={`alert border-0 small py-2 mb-3 ${
            message.type === 'success'
              ? 'bg-success bg-opacity-10 text-success-emphasis'
              : 'bg-danger bg-opacity-10 text-danger-emphasis'
          }`}
          role="alert"
        >
          {message.text}
        </div>
      )}

      {/* Demo Match Control Card */}
      {demo && (
        <div className="kb-card p-4 mb-4">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
            <div>
              <div className="d-flex align-items-center gap-2 mb-1">
                <h2 className="h5 fw-bold text-white mb-0">{demo.title} (ID: demo)</h2>
                <StatusBadge status={demo.status} />
              </div>
              <p className="small mb-0 tabular-nums" style={{ color: 'var(--kb-text-muted)' }}>
                Score: <strong className="text-white">{demoInnings?.runs || 0}/{demoInnings?.wickets || 0}</strong> in{' '}
                {demoInnings?.overs || '0.0'} ov · Seq #{demo.lastSeq} · Auto-simulator:{' '}
                <strong style={{ color: demo.simulationEnabled ? 'var(--kb-emerald)' : 'var(--kb-amber)' }}>
                  {demo.simulationEnabled ? 'RUNNING (every 3s)' : 'PAUSED'}
                </strong>
              </p>
            </div>
            <Link to="/match/demo" className="btn btn-kb-outline btn-sm">
              Open Match View
            </Link>
          </div>

          <div className="d-flex flex-wrap gap-2">
            <button
              type="button"
              className="btn btn-kb-primary btn-sm d-inline-flex align-items-center gap-1"
              disabled={actionBusy}
              onClick={() => handleSimulateAction({}, 'Bowled 1 delivery immediately.')}
            >
              <Zap size={14} />
              Bowl Next Ball Now
            </button>
            {demo.simulationEnabled ? (
              <button
                type="button"
                className="btn btn-kb-outline btn-sm d-inline-flex align-items-center gap-1"
                disabled={actionBusy}
                onClick={() => handleSimulateAction({ enabled: false, status: 'PAUSED' }, 'Auto-simulation paused.')}
              >
                <Pause size={14} />
                Pause Simulator
              </button>
            ) : (
              <button
                type="button"
                className="btn btn-kb-primary btn-sm d-inline-flex align-items-center gap-1"
                disabled={actionBusy}
                onClick={() => handleSimulateAction({ enabled: true, status: 'LIVE' }, 'Auto-simulation resumed.')}
              >
                <Play size={14} />
                Resume Simulator
              </button>
            )}
            <button
              type="button"
              className="btn btn-outline-danger btn-sm d-inline-flex align-items-center gap-1"
              disabled={actionBusy}
              onClick={() => handleSimulateAction({ resetMatch: true }, 'Demo match reset to Innings 1, 0/0.')}
            >
              <RotateCcw size={14} />
              Reset Match
            </button>
          </div>
        </div>
      )}

      <div className="row g-4">
        {/* All Matches Status Management */}
        <div className="col-lg-6">
          <div className="kb-card p-3 p-md-4 h-100">
            <h2 className="h6 fw-bold text-white mb-3">Match Status Manager</h2>
            <div className="table-responsive">
              <table className="table kb-table small align-middle">
                <thead>
                  <tr>
                    <th>Match</th>
                    <th>Current</th>
                    <th>Set Status</th>
                  </tr>
                </thead>
                <tbody>
                  {(overview?.matches || []).map((m) => (
                    <tr key={m.id}>
                      <td>
                        <div className="fw-semibold text-white">{m.title}</div>
                        <div style={{ fontSize: '0.7rem', color: 'var(--kb-text-dim)' }}>{m.id}</div>
                      </td>
                      <td>
                        <StatusBadge status={m.status} />
                      </td>
                      <td>
                        <select
                          className="form-select form-select-sm kb-input py-1"
                          value={m.status}
                          disabled={actionBusy}
                          onChange={(e) => handleStatusChange(m.id, e.target.value)}
                          aria-label={`Change status for ${m.title}`}
                        >
                          <option value="UPCOMING">UPCOMING</option>
                          <option value="LIVE">LIVE</option>
                          <option value="PAUSED">PAUSED</option>
                          <option value="COMPLETED">COMPLETED</option>
                        </select>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Users Directory */}
        <div className="col-lg-6">
          <div className="kb-card p-3 p-md-4 h-100">
            <h2 className="h6 fw-bold text-white mb-3 d-inline-flex align-items-center gap-2">
              <Users size={16} style={{ color: 'var(--kb-sky)' }} />
              Registered Users ({overview?.users?.length || 0})
            </h2>
            <div className="table-responsive" style={{ maxHeight: 280 }}>
              <table className="table kb-table small align-middle">
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Email</th>
                    <th>Role</th>
                  </tr>
                </thead>
                <tbody>
                  {(overview?.users || []).map((u) => (
                    <tr key={u.id}>
                      <td className="fw-semibold text-white">{u.name}</td>
                      <td style={{ color: 'var(--kb-text-muted)' }}>{u.email}</td>
                      <td>
                        <span className={`badge ${u.role === 'ADMIN' ? 'bg-warning bg-opacity-25 text-warning-emphasis' : 'bg-success bg-opacity-25 text-success-emphasis'}`}>
                          {u.role}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Recent Chat Moderation Monitor */}
        <div className="col-12">
          <div className="kb-card p-3 p-md-4">
            <h2 className="h6 fw-bold text-white mb-3">Chat Moderation Monitor</h2>
            {(overview?.recentChats || []).length === 0 ? (
              <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
                No fan chat messages stored.
              </p>
            ) : (
              <div className="table-responsive">
                <table className="table kb-table small align-middle">
                  <thead>
                    <tr>
                      <th>User</th>
                      <th>Match</th>
                      <th>Message</th>
                      <th className="text-end">Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {overview.recentChats.slice(0, 20).map((c) => (
                      <tr key={c.id}>
                        <td className="fw-semibold text-white">{c.userName}</td>
                        <td style={{ color: 'var(--kb-text-muted)' }}>{c.matchId}</td>
                        <td>{c.text}</td>
                        <td className="text-end">
                          <button
                            type="button"
                            className="btn btn-outline-danger btn-sm py-0 px-2"
                            onClick={() => handleDeleteChat(c.id)}
                            title="Delete message"
                          >
                            <Trash2 size={13} />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
