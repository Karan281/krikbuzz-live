import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Radio, ArrowRight, Target, Sparkles, MessageSquare, MapPin } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { createMatchSocket } from '../services/socket';
import stadiumHero from '../assets/stadium-hero.jpg';
import { StatusBadge, TeamCrest, LoadingState } from '../components/MatchBadges';
import { useAuth } from '../context/AuthContext';

export default function HomePage() {
  const [matches, setMatches] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();

  const fetchMatches = async () => {
    try {
      const res = await api.get('/api/matches');
      setMatches(res.data || []);
      setError('');
    } catch (err) {
      setError(extractErrorMessage(err, 'Unable to load matches right now.'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchMatches();
    const socket = createMatchSocket({
      matchId: 'demo',
      initialSince: 999999,
      onEvent: (event) => {
        if (event.type === 'ball') {
          setMatches((prev) =>
            prev.map((m) => {
              if (m.id !== event.matchId) return m;
              const updatedInnings = [...(m.innings || [])];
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
                fetchMatches();
              }
              return { ...m, lastSeq: event.seq, innings: updatedInnings };
            })
          );
        } else if (event.type === 'match_status') {
          fetchMatches();
        }
      },
    });
    return () => socket.close();
  }, []);

  const demoMatch = matches.find((m) => m.id === 'demo') || matches[0];
  const demoInnings = demoMatch?.innings?.find((i) => i.inningsNumber === demoMatch.currentInningsNum) || demoMatch?.innings?.[0];

  return (
    <div className="container py-4">
      {/* Stadium Broadcast Hero */}
      <section className="kb-hero mb-4">
        <img src={stadiumHero} alt="Cricket stadium at night under floodlights" className="kb-hero-bg" />
        <div className="kb-hero-overlay" />
        <div className="kb-hero-content p-4 p-md-5">
          <div className="row align-items-end g-4">
            <div className="col-lg-7">
              <div className="mb-3 d-flex align-items-center gap-2">
                <StatusBadge status={demoMatch?.status || 'LIVE'} />
                <span className="small" style={{ color: '#cbd5e1' }}>
                  Real-time ball simulator · 1 delivery every 3s
                </span>
              </div>
              <h1 className="kb-score-font fw-bold display-4 text-white mb-2" style={{ lineHeight: 1.02 }}>
                Every Ball. Live Score. Zero Delay.
              </h1>
              <p className="mb-4" style={{ color: '#cbd5e1', maxWidth: '520px', fontSize: '0.98rem' }}>
                Follow ball-by-ball updates over WebSocket, predict upcoming overs to climb the leaderboard, chat with
                fans, and ask AI grounded solely in real match data.
              </p>
              <div className="d-flex flex-wrap gap-2">
                <Link to="/match/demo" className="btn btn-kb-primary d-inline-flex align-items-center gap-2 px-4 py-2">
                  <Radio size={17} />
                  Watch Live Match Centre
                </Link>
                {!isAuthenticated ? (
                  <Link to="/signup" className="btn btn-kb-outline px-4 py-2">
                    Join as Fan
                  </Link>
                ) : (
                  <Link to="/match/demo/predictions" className="btn btn-kb-outline px-4 py-2">
                    Predict Next Over
                  </Link>
                )}
              </div>
            </div>

            {demoMatch && (
              <div className="col-lg-5">
                <div
                  className="p-3 p-md-4 rounded-3"
                  style={{
                    background: 'rgba(13, 19, 26, 0.86)',
                    border: '1px solid rgba(255,255,255,0.12)',
                    backdropFilter: 'blur(8px)',
                  }}
                >
                  <div className="d-flex justify-content-between align-items-center mb-2">
                    <span className="small fw-semibold" style={{ color: 'var(--kb-text-muted)' }}>
                      {demoMatch.seriesName}
                    </span>
                    <span className="small fw-semibold" style={{ color: 'var(--kb-emerald)' }}>
                      {demoMatch.format}
                    </span>
                  </div>
                  <div className="d-flex align-items-center justify-content-between gap-2 my-3">
                    <div className="d-flex align-items-center gap-2">
                      <TeamCrest code={demoMatch.teamACode} color={demoMatch.teamAColor} />
                      <div>
                        <div className="fw-semibold text-white">{demoMatch.teamAName}</div>
                        <div className="small" style={{ color: 'var(--kb-text-muted)' }}>
                          {demoMatch.innings?.[0]?.battingTeamCode === demoMatch.teamACode
                            ? `${demoMatch.innings[0].runs}/${demoMatch.innings[0].wickets} (${demoMatch.innings[0].overs})`
                            : 'Yet to bat'}
                        </div>
                      </div>
                    </div>
                    <span className="small fw-bold" style={{ color: 'var(--kb-text-dim)' }}>
                      VS
                    </span>
                    <div className="d-flex align-items-center gap-2 text-end">
                      <div>
                        <div className="fw-semibold text-white">{demoMatch.teamBName}</div>
                        <div className="small" style={{ color: 'var(--kb-text-muted)' }}>
                          {demoMatch.innings?.[1]
                            ? `${demoMatch.innings[1].runs}/${demoMatch.innings[1].wickets} (${demoMatch.innings[1].overs})`
                            : 'Bowling'}
                        </div>
                      </div>
                      <TeamCrest code={demoMatch.teamBCode} color={demoMatch.teamBColor} />
                    </div>
                  </div>
                  {demoInnings && (
                    <div className="d-flex justify-content-between align-items-center pt-2 border-top border-secondary border-opacity-25">
                      <span className="small" style={{ color: '#cbd5e1' }}>
                        CRR <strong className="text-white tabular-nums">{demoInnings.runRate.toFixed(2)}</strong>
                      </span>
                      <span className="small" style={{ color: '#94a3b8' }}>
                        Seq #{demoMatch.lastSeq}
                      </span>
                    </div>
                  )}
                </div>
              </div>
            )}
          </div>
        </div>
      </section>

      {/* Matches Grid */}
      <section className="mb-5">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h2 className="kb-score-font h3 fw-bold text-white mb-0">Live &amp; Featured Matches</h2>
            <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
              Click any match card to open the full match centre and scorecard.
            </p>
          </div>
          <Link to="/match/demo" className="small fw-semibold d-inline-flex align-items-center gap-1" style={{ color: 'var(--kb-emerald)' }}>
            Open Demo Match <ArrowRight size={14} />
          </Link>
        </div>

        {loading && <LoadingState label="Fetching live match scores..." />}
        {!loading && error && (
          <div className="alert alert-danger border-0 bg-danger bg-opacity-10 text-danger-emphasis" role="alert">
            {error}
          </div>
        )}
        {!loading && !error && matches.length === 0 && (
          <div className="kb-card p-4 text-center" style={{ color: 'var(--kb-text-muted)' }}>
            No matches are currently available.
          </div>
        )}

        {!loading && !error && matches.length > 0 && (
          <div className="row g-3">
            {matches.map((m) => {
              const i1 = m.innings?.find((i) => i.inningsNumber === 1);
              const i2 = m.innings?.find((i) => i.inningsNumber === 2);
              return (
                <div className="col-md-6 col-lg-4" key={m.id}>
                  <div
                    className="kb-card kb-match-card h-100 p-3 d-flex flex-column"
                    role="button"
                    tabIndex={0}
                    onClick={() => navigate(`/match/${m.id}`)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') navigate(`/match/${m.id}`);
                    }}
                  >
                    <div className="d-flex justify-content-between align-items-center mb-2">
                      <span className="small text-truncate pe-2" style={{ color: 'var(--kb-text-muted)' }}>
                        {m.seriesName}
                      </span>
                      <StatusBadge status={m.status} />
                    </div>

                    <div className="my-2 d-flex flex-column gap-2">
                      <div className="d-flex justify-content-between align-items-center">
                        <div className="d-flex align-items-center gap-2">
                          <TeamCrest code={m.teamACode} color={m.teamAColor} small />
                          <span className="fw-semibold text-white">{m.teamAName}</span>
                        </div>
                        <span className="kb-score-font fs-5 fw-bold text-white">
                          {i1 ? (
                            <>
                              {i1.runs}/{i1.wickets}{' '}
                              <span className="small fw-normal" style={{ color: 'var(--kb-text-muted)' }}>
                                ({i1.overs})
                              </span>
                            </>
                          ) : (
                            <span className="small fw-normal" style={{ color: 'var(--kb-text-dim)' }}>
                              —
                            </span>
                          )}
                        </span>
                      </div>
                      <div className="d-flex justify-content-between align-items-center">
                        <div className="d-flex align-items-center gap-2">
                          <TeamCrest code={m.teamBCode} color={m.teamBColor} small />
                          <span className="fw-semibold text-white">{m.teamBName}</span>
                        </div>
                        <span className="kb-score-font fs-5 fw-bold text-white">
                          {i2 ? (
                            <>
                              {i2.runs}/{i2.wickets}{' '}
                              <span className="small fw-normal" style={{ color: 'var(--kb-text-muted)' }}>
                                ({i2.overs})
                              </span>
                            </>
                          ) : (
                            <span className="small fw-normal" style={{ color: 'var(--kb-text-dim)' }}>
                              —
                            </span>
                          )}
                        </span>
                      </div>
                    </div>

                    <div className="small mt-2 mb-3 text-truncate" style={{ color: m.winnerSummary ? 'var(--kb-amber)' : 'var(--kb-text-muted)' }}>
                      {m.winnerSummary || m.tossSummary || m.venue}
                    </div>

                    <div className="mt-auto pt-2 border-top border-secondary border-opacity-25 d-flex justify-content-between align-items-center">
                      <span className="small d-inline-flex align-items-center gap-1 text-truncate" style={{ color: 'var(--kb-text-dim)' }}>
                        <MapPin size={13} />
                        {m.venue}
                      </span>
                      <Link
                        to={`/match/${m.id}`}
                        className="btn btn-kb-primary btn-sm flex-shrink-0 ms-2"
                        onClick={(e) => e.stopPropagation()}
                      >
                        View Match
                      </Link>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Feature Strip */}
      <section className="row g-3">
        <div className="col-md-4">
          <Link to="/match/demo/predictions" className="kb-card p-3 p-md-4 h-100 d-block kb-match-card">
            <Target size={22} className="mb-2" style={{ color: 'var(--kb-emerald)' }} />
            <h3 className="h6 fw-bold text-white mb-1">Over Predictions</h3>
            <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
              Pick 0–5, 6–10, or 11+ runs before each over begins. Score 10 pts exact or 3 pts adjacent on the live leaderboard.
            </p>
          </Link>
        </div>
        <div className="col-md-4">
          <Link to="/match/demo/chat" className="kb-card p-3 p-md-4 h-100 d-block kb-match-card">
            <MessageSquare size={22} className="mb-2" style={{ color: 'var(--kb-sky)' }} />
            <h3 className="h6 fw-bold text-white mb-1">Moderated Fan Chat</h3>
            <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
              Real-time banter protected by AI moderation and sliding-window rate limiting (5 messages per 10 seconds).
            </p>
          </Link>
        </div>
        <div className="col-md-4">
          <Link to="/match/demo/ask" className="kb-card p-3 p-md-4 h-100 d-block kb-match-card">
            <Sparkles size={22} className="mb-2" style={{ color: 'var(--kb-amber)' }} />
            <h3 className="h6 fw-bold text-white mb-1">Ask the Match AI</h3>
            <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
              Ask about top scorers, run rate, wickets, or required runs. Answers use strictly verified MySQL match stats.
            </p>
          </Link>
        </div>
      </section>
    </div>
  );
}
