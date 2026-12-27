import { useEffect, useState, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Trophy, Award } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { createMatchSocket } from '../services/socket';
import { useAuth } from '../context/AuthContext';
import MatchSubNav from '../components/MatchSubNav';
import { LoadingState, WsStatusPill } from '../components/MatchBadges';

export default function LeaderboardPage() {
  const { matchId = 'demo' } = useParams();
  const { user } = useAuth();
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [wsStatus, setWsStatus] = useState('connecting');

  const fetchBoard = useCallback(async () => {
    try {
      const res = await api.get(`/api/matches/${matchId}/leaderboard`);
      setRows(res.data || []);
      setError('');
    } catch (err) {
      setError(extractErrorMessage(err, 'Could not load leaderboard.'));
    } finally {
      setLoading(false);
    }
  }, [matchId]);

  useEffect(() => {
    fetchBoard();
    const socket = createMatchSocket({
      matchId,
      initialSince: 999999,
      onStatusChange: setWsStatus,
      onEvent: (event) => {
        if (event.type === 'leaderboard' && Array.isArray(event.leaderboard)) {
          setRows(event.leaderboard);
        }
      },
    });
    return () => socket.close();
  }, [matchId, fetchBoard]);

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h1 className="kb-score-font h2 fw-bold text-white mb-0">Fan Leaderboard</h1>
          <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
            Live rankings updated automatically after each over is scored.
          </p>
        </div>
        <div className="d-flex align-items-center gap-2">
          <WsStatusPill status={wsStatus} />
          <Link to={`/match/${matchId}/predictions`} className="btn btn-kb-primary btn-sm">
            Make a Prediction
          </Link>
        </div>
      </div>

      <MatchSubNav matchId={matchId} />

      <div className="kb-card p-3 p-md-4">
        {loading && <LoadingState label="Loading rankings..." />}
        {!loading && error && (
          <div className="alert alert-danger border-0 bg-danger bg-opacity-10 text-danger-emphasis small">
            {error}
          </div>
        )}
        {!loading && !error && rows.length === 0 && (
          <div className="text-center py-5" style={{ color: 'var(--kb-text-muted)' }}>
            <Trophy size={32} className="mb-2 opacity-50" />
            <p className="mb-0">No leaderboard points yet. Predict an upcoming over to take the #1 spot!</p>
          </div>
        )}

        {!loading && !error && rows.length > 0 && (
          <div className="table-responsive">
            <table className="table kb-table align-middle">
              <thead>
                <tr>
                  <th style={{ width: 80 }}>Rank</th>
                  <th>Fan</th>
                  <th className="text-end">Exact Picks</th>
                  <th className="text-end">Adjacent</th>
                  <th className="text-end">Total Picks</th>
                  <th className="text-end">Points</th>
                </tr>
              </thead>
              <tbody className="tabular-nums">
                {rows.map((r) => {
                  const isMe = user?.id === r.userId;
                  const medalColor = r.rank === 1 ? '#f59e0b' : r.rank === 2 ? '#cbd5e1' : r.rank === 3 ? '#d97706' : undefined;
                  return (
                    <tr key={r.userId} style={isMe ? { background: 'rgba(16,185,129,0.08)' } : undefined}>
                      <td className="fw-bold">
                        {medalColor ? (
                          <span className="d-inline-flex align-items-center gap-1" style={{ color: medalColor }}>
                            <Award size={16} /> #{r.rank}
                          </span>
                        ) : (
                          <span style={{ color: 'var(--kb-text-muted)' }}>#{r.rank}</span>
                        )}
                      </td>
                      <td className="fw-semibold text-white">
                        {r.userName}
                        {isMe && <span className="ms-2 badge bg-success bg-opacity-25 text-success-emphasis">You</span>}
                      </td>
                      <td className="text-end" style={{ color: 'var(--kb-emerald)' }}>
                        {r.correctPredictions}
                      </td>
                      <td className="text-end" style={{ color: 'var(--kb-amber)' }}>
                        {r.adjacentPredictions}
                      </td>
                      <td className="text-end" style={{ color: 'var(--kb-text-muted)' }}>
                        {r.totalPredictions}
                      </td>
                      <td className="text-end kb-score-font fs-4 fw-bold text-white">{r.totalPoints}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
