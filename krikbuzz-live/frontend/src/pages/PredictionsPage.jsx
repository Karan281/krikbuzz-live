import { useEffect, useState, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Target, Lock, CheckCircle2, AlertCircle } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { createMatchSocket } from '../services/socket';
import { useAuth } from '../context/AuthContext';
import MatchSubNav from '../components/MatchSubNav';
import { LoadingState, WsStatusPill } from '../components/MatchBadges';

const BUCKETS = [
  { id: '0-5', label: '0–5 Runs', desc: 'Tight over or wicket squeeze' },
  { id: '6-10', label: '6–10 Runs', desc: 'Steady singles & a boundary' },
  { id: '11+', label: '11+ Runs', desc: 'Big hitting & momentum swing' },
];

export default function PredictionsPage() {
  const { matchId = 'demo' } = useParams();
  const { isAuthenticated } = useAuth();
  const [match, setMatch] = useState(null);
  const [myPredictions, setMyPredictions] = useState([]);
  const [selectedBucket, setSelectedBucket] = useState('6-10');
  const [selectedOver, setSelectedOver] = useState(null);
  const [wsStatus, setWsStatus] = useState('connecting');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState({ type: '', text: '' });

  const loadData = useCallback(async () => {
    try {
      const mRes = await api.get(`/api/matches/${matchId}`);
      const m = mRes.data.match;
      setMatch(m);
      const currInn = m.innings?.find((i) => i.inningsNumber === m.currentInningsNum);
      const currOverIdx = currInn ? Math.floor(currInn.legalBalls / 6) : 0;
      const legalInOver = currInn ? currInn.legalBalls % 6 : 0;
      const nextOpen = legalInOver === 0 && currOverIdx === 0 && m.lastSeq === 0 ? 0 : currOverIdx + 1;
      setSelectedOver((prev) => (prev === null || prev < nextOpen ? Math.min(nextOpen, m.totalOvers - 1) : prev));

      if (isAuthenticated) {
        const pRes = await api.get(`/api/matches/${matchId}/predictions/me`);
        setMyPredictions(pRes.data || []);
      }
    } catch (err) {
      setFeedback({ type: 'error', text: extractErrorMessage(err, 'Failed to load predictions.') });
    } finally {
      setLoading(false);
    }
  }, [matchId, isAuthenticated]);

  useEffect(() => {
    loadData();
    const socket = createMatchSocket({
      matchId,
      initialSince: 999999,
      onStatusChange: setWsStatus,
      onEvent: (event) => {
        if (event.type === 'ball' || event.type === 'leaderboard' || event.type === 'match_status') {
          loadData();
        }
      },
    });
    return () => socket.close();
  }, [matchId, loadData]);

  const currentInnings =
    match?.innings?.find((i) => i.inningsNumber === match.currentInningsNum) || match?.innings?.[0];
  const currentOverIdx = currentInnings ? Math.floor(currentInnings.legalBalls / 6) : 0;
  const currentInningsNum = match?.currentInningsNum || 1;
  const nextOpenOver = Math.min(currentOverIdx + 1, (match?.totalOvers || 20) - 1);

  const alreadyPredictedForSelected = myPredictions.some(
    (p) => p.innings === currentInningsNum && p.over === selectedOver
  );
  const isSelectedLocked = selectedOver !== null && selectedOver <= currentOverIdx && (currentInnings?.legalBalls || 0) > 0;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFeedback({ type: '', text: '' });
    if (!isAuthenticated) {
      setFeedback({ type: 'error', text: 'Please log in to submit a prediction.' });
      return;
    }
    if (selectedOver === null) return;

    setSubmitting(true);
    try {
      await api.post(`/api/matches/${matchId}/predictions`, {
        innings: currentInningsNum,
        over: selectedOver,
        bucket: selectedBucket,
      });
      setFeedback({
        type: 'success',
        text: `Prediction locked in: ${selectedBucket} runs for Over ${selectedOver + 1} (Innings ${currentInningsNum}).`,
      });
      await loadData();
    } catch (err) {
      setFeedback({ type: 'error', text: extractErrorMessage(err, 'Could not submit prediction.') });
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="container py-4">
        <LoadingState label="Loading over predictions..." />
      </div>
    );
  }

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h1 className="kb-score-font h2 fw-bold text-white mb-0">Over Predictions</h1>
          <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
            {match?.title} · Innings {currentInningsNum} ({currentInnings?.runs || 0}/{currentInnings?.wickets || 0} in{' '}
            {currentInnings?.overs || '0.0'} ov)
          </p>
        </div>
        <WsStatusPill status={wsStatus} />
      </div>

      <MatchSubNav matchId={matchId} />

      <div className="row g-4">
        <div className="col-lg-7">
          <div className="kb-card p-4">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <div className="d-flex align-items-center gap-2">
                <Target size={19} style={{ color: 'var(--kb-emerald)' }} />
                <h2 className="h5 fw-bold text-white mb-0">Predict Next Over Runs</h2>
              </div>
              <span className="small" style={{ color: 'var(--kb-amber)' }}>
                10 pts exact · 3 pts adjacent
              </span>
            </div>

            {!isAuthenticated && (
              <div className="kb-subtle-panel p-3 mb-3 d-flex justify-content-between align-items-center flex-wrap gap-2">
                <span className="small" style={{ color: '#cbd5e1' }}>
                  Log in as a fan to submit predictions and earn leaderboard points.
                </span>
                <Link to="/login" state={{ from: `/match/${matchId}/predictions` }} className="btn btn-kb-primary btn-sm">
                  Login to Predict
                </Link>
              </div>
            )}

            {feedback.text && (
              <div
                className={`alert border-0 small d-flex align-items-center gap-2 py-2 ${
                  feedback.type === 'success'
                    ? 'bg-success bg-opacity-10 text-success-emphasis'
                    : 'bg-danger bg-opacity-10 text-danger-emphasis'
                }`}
                role="alert"
              >
                {feedback.type === 'success' ? <CheckCircle2 size={16} /> : <AlertCircle size={16} />}
                <span>{feedback.text}</span>
              </div>
            )}

            <form onSubmit={handleSubmit}>
              <div className="mb-3">
                <label htmlFor="target-over-select" className="form-label small fw-semibold text-light">
                  Choose Upcoming Over (Locks as soon as the over starts)
                </label>
                <select
                  id="target-over-select"
                  className="form-select kb-input"
                  value={selectedOver ?? nextOpenOver}
                  onChange={(e) => setSelectedOver(Number(e.target.value))}
                >
                  {[0, 1, 2, 3].map((offset) => {
                    const ov = nextOpenOver + offset;
                    if (ov >= (match?.totalOvers || 20)) return null;
                    return (
                      <option key={ov} value={ov}>
                        Innings {currentInningsNum} · Over {ov + 1} {offset === 0 ? '(Next Available)' : ''}
                      </option>
                    );
                  })}
                </select>
              </div>

              <div className="row g-2 mb-4">
                {BUCKETS.map((b) => (
                  <div className="col-sm-4" key={b.id}>
                    <button
                      type="button"
                      className={`kb-bucket-btn w-100 h-100 ${selectedBucket === b.id ? 'selected' : ''}`}
                      onClick={() => setSelectedBucket(b.id)}
                      disabled={isSelectedLocked || alreadyPredictedForSelected}
                    >
                      <div className="kb-score-font fs-4 fw-bold text-white">{b.label}</div>
                      <div className="small mt-1" style={{ color: 'var(--kb-text-muted)', fontSize: '0.78rem' }}>
                        {b.desc}
                      </div>
                    </button>
                  </div>
                ))}
              </div>

              <button
                type="submit"
                className="btn btn-kb-primary w-100 py-2 d-inline-flex align-items-center justify-content-center gap-2"
                disabled={submitting || !isAuthenticated || isSelectedLocked || alreadyPredictedForSelected || match?.status === 'COMPLETED'}
              >
                {isSelectedLocked ? (
                  <>
                    <Lock size={15} />
                    Over Locked
                  </>
                ) : alreadyPredictedForSelected ? (
                  <>
                    <CheckCircle2 size={15} />
                    Already Predicted Over {(selectedOver ?? 0) + 1}
                  </>
                ) : submitting ? (
                  <>
                    <span className="spinner-border spinner-border-sm" role="status" aria-hidden="true" />
                    Submitting...
                  </>
                ) : (
                  <>
                    Submit Prediction ({selectedBucket} runs)
                  </>
                )}
              </button>
            </form>
          </div>
        </div>

        <div className="col-lg-5">
          <div className="kb-card p-4 h-100">
            <h2 className="h6 fw-bold text-white mb-3">Your Prediction History</h2>
            {!isAuthenticated ? (
              <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
                Sign in to track your pending and scored predictions.
              </p>
            ) : myPredictions.length === 0 ? (
              <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
                You haven&apos;t made a prediction yet. Pick a bucket for Over {nextOpenOver + 1}!
              </p>
            ) : (
              <div className="table-responsive">
                <table className="table kb-table small align-middle">
                  <thead>
                    <tr>
                      <th>Over</th>
                      <th>Pick</th>
                      <th>Actual</th>
                      <th className="text-end">Pts</th>
                    </tr>
                  </thead>
                  <tbody className="tabular-nums">
                    {myPredictions.map((p) => (
                      <tr key={p.id}>
                        <td className="text-white">
                          I{p.innings} · Ov {p.over + 1}
                        </td>
                        <td>
                          <span className="badge bg-secondary bg-opacity-25 text-light">{p.bucket}</span>
                        </td>
                        <td style={{ color: 'var(--kb-text-muted)' }}>
                          {p.status === 'SCORED' ? `${p.actualRuns} (${p.actualBucket})` : 'Pending'}
                        </td>
                        <td className="text-end fw-bold" style={{ color: p.pointsAwarded === 10 ? 'var(--kb-emerald)' : p.pointsAwarded === 3 ? 'var(--kb-amber)' : 'var(--kb-text-muted)' }}>
                          {p.status === 'SCORED' ? `+${p.pointsAwarded}` : '—'}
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
