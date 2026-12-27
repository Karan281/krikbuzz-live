import { useEffect, useState, useRef, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
  Cell,
} from 'recharts';
import { MapPin, RefreshCw, Sparkles, Radio } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { createMatchSocket } from '../services/socket';
import MatchSubNav from '../components/MatchSubNav';
import { StatusBadge, TeamCrest, BallChip, LoadingState, WsStatusPill } from '../components/MatchBadges';

export default function LiveMatchPage() {
  const { matchId = 'demo' } = useParams();
  const [detail, setDetail] = useState(null);
  const [balls, setBalls] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [wsStatus, setWsStatus] = useState('connecting');
  const [activeTab, setActiveTab] = useState('commentary');
  const socketRef = useRef(null);

  const loadDetail = useCallback(async () => {
    try {
      const res = await api.get(`/api/matches/${matchId}`);
      setDetail(res.data);
      setBalls(res.data.recentBalls || []);
      setError('');
      return res.data.match?.lastSeq || 0;
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load match details.'));
      return 0;
    } finally {
      setLoading(false);
    }
  }, [matchId]);

  useEffect(() => {
    let mounted = true;
    setLoading(true);
    loadDetail().then((initialSeq) => {
      if (!mounted) return;
      socketRef.current = createMatchSocket({
        matchId,
        initialSince: initialSeq,
        onStatusChange: (st) => {
          if (mounted) setWsStatus(st);
        },
        onEvent: (event) => {
          if (!mounted) return;
          if (event.type === 'ball') {
            setBalls((prev) => {
              if (prev.some((b) => b.seq === event.seq)) return prev;
              return [event, ...prev].slice(0, 60);
            });
            setDetail((prev) => {
              if (!prev) return prev;
              const updatedInnings = [...(prev.match.innings || [])];
              const idx = updatedInnings.findIndex((i) => i.inningsNumber === event.innings);
              if (idx >= 0) {
                updatedInnings[idx] = {
                  ...updatedInnings[idx],
                  runs: event.inningsScore,
                  wickets: event.inningsWickets,
                  legalBalls: event.inningsLegalBalls,
                  overs: event.inningsOvers,
                  runRate: event.runRate,
                };
              } else {
                loadDetail();
              }
              return {
                ...prev,
                match: { ...prev.match, lastSeq: event.seq, innings: updatedInnings },
              };
            });
            // Periodically refresh full scorecard & over summaries on legal over completion or wicket
            if (event.isWicket || (event.isLegal && event.inningsLegalBalls % 6 === 0)) {
              loadDetail();
            }
          } else if (event.type === 'commentary') {
            setBalls((prev) =>
              prev.map((b) => (b.seq === event.seq ? { ...b, commentary: event.commentary } : b))
            );
          } else if (event.type === 'match_status') {
            loadDetail();
          }
        },
      });
    });

    return () => {
      mounted = false;
      if (socketRef.current) socketRef.current.close();
    };
  }, [matchId, loadDetail]);

  if (loading) {
    return (
      <div className="container py-4">
        <LoadingState label="Connecting to live match feed..." />
      </div>
    );
  }

  if (error || !detail?.match) {
    return (
      <div className="container py-5">
        <div className="kb-card p-4 text-center">
          <p className="text-danger-emphasis mb-3">{error || 'Match not found.'}</p>
          <Link to="/" className="btn btn-kb-primary btn-sm">
            Back to Home
          </Link>
        </div>
      </div>
    );
  }

  const { match, battingCard = [], bowlingCard = [], overSummaries = [] } = detail;
  const currentInnings =
    match.innings?.find((i) => i.inningsNumber === match.currentInningsNum) || match.innings?.[0];
  const latestBall = balls[0];
  const recentSix = balls.slice(0, 10).reverse();

  const chartData = overSummaries
    .filter((o) => !currentInnings || o.innings === currentInnings.inningsNumber)
    .map((o) => ({
      name: `Ov ${o.overNumber + 1}`,
      runs: o.runs,
      wickets: o.wickets,
    }));

  const currentOverIndex = currentInnings ? Math.floor(currentInnings.legalBalls / 6) : 0;

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <div className="small mb-1" style={{ color: 'var(--kb-text-muted)' }}>
            {match.seriesName} · {match.format}
          </div>
          <h1 className="kb-score-font h2 fw-bold text-white mb-0">{match.title}</h1>
        </div>
        <div className="d-flex align-items-center gap-2">
          <StatusBadge status={match.status} />
          <WsStatusPill status={wsStatus} />
          <button
            type="button"
            className="btn btn-kb-outline btn-sm d-inline-flex align-items-center gap-1"
            onClick={loadDetail}
            title="Refresh scorecard"
          >
            <RefreshCw size={14} />
            Sync
          </button>
        </div>
      </div>

      <MatchSubNav matchId={matchId} />

      {/* Scoreboard Header Card */}
      <div className="kb-card p-3 p-md-4 mb-4">
        <div className="row align-items-center g-3">
          <div className="col-lg-7">
            <div className="d-flex align-items-center gap-3">
              <TeamCrest
                code={currentInnings?.battingTeamCode || match.teamACode}
                color={
                  currentInnings?.battingTeamCode === match.teamBCode ? match.teamBColor : match.teamAColor
                }
              />
              <div>
                <div className="small fw-semibold text-uppercase" style={{ color: 'var(--kb-text-muted)', letterSpacing: '0.06em' }}>
                  Innings {currentInnings?.inningsNumber || 1} · {currentInnings?.battingTeam || match.teamAName} Batting
                </div>
                <div className="d-flex align-items-baseline gap-3 flex-wrap">
                  <span className="kb-score-font display-4 fw-bold text-white" style={{ lineHeight: 1 }}>
                    {currentInnings ? `${currentInnings.runs}/${currentInnings.wickets}` : '0/0'}
                  </span>
                  <span className="kb-score-font fs-3" style={{ color: 'var(--kb-text-muted)' }}>
                    ({currentInnings?.overs || '0.0'} ov)
                  </span>
                  <span className="small fw-semibold" style={{ color: 'var(--kb-emerald)' }}>
                    CRR {currentInnings ? currentInnings.runRate.toFixed(2) : '0.00'}
                  </span>
                </div>
              </div>
            </div>

            <div className="small mt-2" style={{ color: match.winnerSummary ? 'var(--kb-amber)' : '#cbd5e1' }}>
              {match.winnerSummary ||
                (match.targetScore
                  ? `Target ${match.targetScore} · Need ${match.requiredRuns} runs in ${match.ballsRemaining} balls (RRR ${match.requiredRunRate?.toFixed(2)})`
                  : match.tossSummary)}
            </div>
          </div>

          <div className="col-lg-5">
            <div className="kb-subtle-panel p-3">
              <div className="d-flex justify-content-between align-items-center mb-2">
                <span className="small fw-semibold" style={{ color: 'var(--kb-text-muted)' }}>
                  Recent Deliveries
                </span>
                <span className="small tabular-nums" style={{ color: 'var(--kb-text-dim)' }}>
                  Over {currentOverIndex + 1} · Seq #{match.lastSeq}
                </span>
              </div>
              {recentSix.length > 0 ? (
                <div className="d-flex flex-wrap gap-2">
                  {recentSix.map((b) => (
                    <BallChip key={b.seq} outcome={b.outcome} size="sm" />
                  ))}
                </div>
              ) : (
                <span className="small" style={{ color: 'var(--kb-text-dim)' }}>
                  Waiting for next delivery...
                </span>
              )}
              {latestBall && (
                <div className="small mt-2 pt-2 border-top border-secondary border-opacity-25 d-flex justify-content-between flex-wrap gap-2" style={{ color: '#cbd5e1' }}>
                  <span>
                    <strong className="text-white">{latestBall.striker}*</strong> / {latestBall.nonStriker}
                  </span>
                  <span>
                    Bowler: <strong className="text-white">{latestBall.bowler}</strong>
                  </span>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Main Content Grid */}
      <div className="row g-4">
        <div className="col-lg-8">
          <div className="kb-card overflow-hidden">
            <div className="kb-tabs px-3 pt-1">
              <button
                type="button"
                className={`kb-tab-btn ${activeTab === 'commentary' ? 'active' : ''}`}
                onClick={() => setActiveTab('commentary')}
              >
                Ball-by-Ball Commentary
              </button>
              <button
                type="button"
                className={`kb-tab-btn ${activeTab === 'scorecard' ? 'active' : ''}`}
                onClick={() => {
                  setActiveTab('scorecard');
                  loadDetail();
                }}
              >
                Scorecard
              </button>
              <button
                type="button"
                className={`kb-tab-btn ${activeTab === 'info' ? 'active' : ''}`}
                onClick={() => setActiveTab('info')}
              >
                Match Info
              </button>
            </div>

            {activeTab === 'commentary' && (
              <div className="p-3 p-md-4">
                {balls.length === 0 ? (
                  <div className="text-center py-5" style={{ color: 'var(--kb-text-muted)' }}>
                    <Radio size={28} className="mb-2 opacity-50" />
                    <p className="mb-0">No deliveries yet. Waiting for the simulator to bowl.</p>
                  </div>
                ) : (
                  <div className="d-flex flex-column gap-2">
                    {balls.map((b) => (
                      <div
                        key={b.seq}
                        className="kb-subtle-panel p-3 d-flex align-items-start gap-3 kb-ball-enter"
                      >
                        <div className="text-center" style={{ minWidth: 44 }}>
                          <div className="kb-score-font fw-bold text-white" style={{ fontSize: '1.05rem' }}>
                            {b.overDisplay}
                          </div>
                          <div style={{ fontSize: '0.68rem', color: 'var(--kb-text-dim)' }}>#{b.seq}</div>
                        </div>
                        <BallChip outcome={b.outcome} />
                        <div className="flex-grow-1">
                          <div className="d-flex flex-wrap align-items-center justify-content-between gap-1 mb-1">
                            <span className="small fw-semibold text-white">
                              {b.bowler} to {b.striker}
                              {b.isWicket && (
                                <span className="ms-2 badge bg-danger bg-opacity-25 text-danger-emphasis">
                                  WICKET
                                </span>
                              )}
                              {b.outcome === '4' && (
                                <span className="ms-2 badge bg-info bg-opacity-25 text-info-emphasis">FOUR</span>
                              )}
                              {b.outcome === '6' && (
                                <span className="ms-2 badge bg-warning bg-opacity-25 text-warning-emphasis">SIX</span>
                              )}
                            </span>
                            <span className="small tabular-nums" style={{ color: 'var(--kb-text-muted)' }}>
                              {b.inningsScore}/{b.inningsWickets}
                            </span>
                          </div>
                          <p className="small mb-0" style={{ color: '#cbd5e1', lineHeight: 1.45 }}>
                            {b.commentary || `${b.totalRuns} run(s) recorded.`}
                          </p>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            {activeTab === 'scorecard' && (
              <div className="p-3 p-md-4">
                <h3 className="h6 fw-bold text-white mb-2">Batting — {currentInnings?.battingTeam}</h3>
                {battingCard.length === 0 ? (
                  <p className="small" style={{ color: 'var(--kb-text-muted)' }}>
                    Batting stats will appear once deliveries are recorded.
                  </p>
                ) : (
                  <div className="table-responsive mb-4">
                    <table className="table kb-table align-middle small">
                      <thead>
                        <tr>
                          <th>Batter</th>
                          <th>Dismissal</th>
                          <th className="text-end">R</th>
                          <th className="text-end">B</th>
                          <th className="text-end">4s</th>
                          <th className="text-end">6s</th>
                          <th className="text-end">SR</th>
                        </tr>
                      </thead>
                      <tbody className="tabular-nums">
                        {battingCard.map((p) => (
                          <tr key={p.name}>
                            <td className="fw-semibold text-white">{p.name}{!p.out ? '*' : ''}</td>
                            <td style={{ color: 'var(--kb-text-muted)' }}>{p.dismissal}</td>
                            <td className="text-end fw-bold text-white">{p.runs}</td>
                            <td className="text-end">{p.balls}</td>
                            <td className="text-end">{p.fours}</td>
                            <td className="text-end">{p.sixes}</td>
                            <td className="text-end">{p.strikeRate.toFixed(1)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                <h3 className="h6 fw-bold text-white mb-2">Bowling — {currentInnings?.bowlingTeam}</h3>
                {bowlingCard.length === 0 ? (
                  <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
                    Bowling figures will appear once deliveries are recorded.
                  </p>
                ) : (
                  <div className="table-responsive">
                    <table className="table kb-table align-middle small">
                      <thead>
                        <tr>
                          <th>Bowler</th>
                          <th className="text-end">O</th>
                          <th className="text-end">R</th>
                          <th className="text-end">W</th>
                          <th className="text-end">Econ</th>
                        </tr>
                      </thead>
                      <tbody className="tabular-nums">
                        {bowlingCard.map((bw) => (
                          <tr key={bw.name}>
                            <td className="fw-semibold text-white">{bw.name}</td>
                            <td className="text-end">{bw.overs}</td>
                            <td className="text-end">{bw.runsConceded}</td>
                            <td className="text-end fw-bold" style={{ color: bw.wickets > 0 ? 'var(--kb-emerald)' : undefined }}>
                              {bw.wickets}
                            </td>
                            <td className="text-end">{bw.economy.toFixed(2)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            )}

            {activeTab === 'info' && (
              <div className="p-3 p-md-4 small">
                <dl className="row mb-0 gy-3">
                  <dt className="col-sm-4" style={{ color: 'var(--kb-text-muted)' }}>Match</dt>
                  <dd className="col-sm-8 text-white mb-0">{match.title}</dd>

                  <dt className="col-sm-4" style={{ color: 'var(--kb-text-muted)' }}>Series</dt>
                  <dd className="col-sm-8 text-white mb-0">{match.seriesName}</dd>

                  <dt className="col-sm-4" style={{ color: 'var(--kb-text-muted)' }}>Venue</dt>
                  <dd className="col-sm-8 text-white mb-0 d-inline-flex align-items-center gap-1">
                    <MapPin size={14} style={{ color: 'var(--kb-emerald)' }} />
                    {match.venue}
                  </dd>

                  <dt className="col-sm-4" style={{ color: 'var(--kb-text-muted)' }}>Format</dt>
                  <dd className="col-sm-8 text-white mb-0">{match.format} ({match.totalOvers} overs per side)</dd>

                  <dt className="col-sm-4" style={{ color: 'var(--kb-text-muted)' }}>Toss</dt>
                  <dd className="col-sm-8 text-white mb-0">{match.tossSummary || '—'}</dd>

                  <dt className="col-sm-4" style={{ color: 'var(--kb-text-muted)' }}>Extras (Current Innings)</dt>
                  <dd className="col-sm-8 text-white mb-0">
                    Wides: {currentInnings?.extrasWide || 0} · No-balls: {currentInnings?.extrasNoBall || 0}
                  </dd>

                  <dt className="col-sm-4" style={{ color: 'var(--kb-text-muted)' }}>Simulation Mode</dt>
                  <dd className="col-sm-8 text-white mb-0">
                    {match.simulationEnabled ? 'Auto-simulating 1 ball every 3 seconds' : 'Paused / Manual'}
                  </dd>
                </dl>
              </div>
            )}
          </div>
        </div>

        {/* Right Analytics Rail */}
        <div className="col-lg-4 d-flex flex-column gap-4">
          {/* Runs per Over Chart (Recharts) */}
          <div className="kb-card p-3 p-md-4">
            <h2 className="h6 fw-bold text-white mb-1">Runs per Over</h2>
            <p className="small mb-3" style={{ color: 'var(--kb-text-muted)' }}>
              Manhattan momentum chart for innings {currentInnings?.inningsNumber || 1}
            </p>
            {chartData.length === 0 ? (
              <div className="small py-4 text-center" style={{ color: 'var(--kb-text-dim)' }}>
                Chart populates as overs progress.
              </div>
            ) : (
              <div style={{ width: '100%', height: 220 }}>
                <ResponsiveContainer>
                  <BarChart data={chartData} margin={{ top: 6, right: 8, left: -24, bottom: 0 }}>
                    <CartesianGrid stroke="rgba(255,255,255,0.06)" vertical={false} />
                    <XAxis dataKey="name" tick={{ fill: '#8ea0b5', fontSize: 11 }} axisLine={false} tickLine={false} />
                    <YAxis tick={{ fill: '#8ea0b5', fontSize: 11 }} axisLine={false} tickLine={false} allowDecimals={false} />
                    <Tooltip
                      contentStyle={{
                        backgroundColor: '#0f161f',
                        border: '1px solid rgba(255,255,255,0.12)',
                        borderRadius: 8,
                        color: '#eef2f6',
                        fontSize: 12,
                      }}
                    />
                    <Bar dataKey="runs" radius={[4, 4, 0, 0]}>
                      {chartData.map((entry, idx) => (
                        <Cell
                          key={`cell-${idx}`}
                          fill={entry.wickets > 0 ? '#ef4444' : entry.runs >= 11 ? '#f59e0b' : '#10b981'}
                        />
                      ))}
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>
              </div>
            )}
            <div className="d-flex gap-3 mt-2 small" style={{ color: 'var(--kb-text-muted)', fontSize: '0.73rem' }}>
              <span><strong style={{ color: '#10b981' }}>■</strong> Normal</span>
              <span><strong style={{ color: '#f59e0b' }}>■</strong> 11+ runs</span>
              <span><strong style={{ color: '#ef4444' }}>■</strong> Wicket over</span>
            </div>
          </div>

          {/* Quick Actions */}
          <div className="kb-card p-3 p-md-4">
            <h2 className="h6 fw-bold text-white mb-2">Interactive Fan Zone</h2>
            <p className="small mb-3" style={{ color: 'var(--kb-text-muted)' }}>
              Make your call for over {currentOverIndex + 2} before the bowler starts!
            </p>
            <div className="d-grid gap-2">
              <Link to={`/match/${matchId}/predictions`} className="btn btn-kb-primary btn-sm">
                Predict Over {currentOverIndex + 2}
              </Link>
              <Link to={`/match/${matchId}/ask`} className="btn btn-kb-outline btn-sm d-inline-flex align-items-center justify-content-center gap-2">
                <Sparkles size={14} style={{ color: 'var(--kb-amber)' }} />
                Ask the Match AI
              </Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
