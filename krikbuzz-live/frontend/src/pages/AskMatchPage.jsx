import { useState, useRef, useEffect } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Sparkles, Send, Database, AlertCircle } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { useAuth } from '../context/AuthContext';
import MatchSubNav from '../components/MatchSubNav';

const SAMPLE_QUESTIONS = [
  'Who is the top scorer?',
  'How many wickets have fallen?',
  'What is the current run rate?',
  'How many runs are required?',
  'Who has taken the most wickets?',
  'How many boundaries have been hit?',
];

export default function AskMatchPage() {
  const { matchId = 'demo' } = useParams();
  const { isAuthenticated } = useAuth();
  const [question, setQuestion] = useState('');
  const [asking, setAsking] = useState(false);
  const [error, setError] = useState('');
  const [thread, setThread] = useState([
    {
      role: 'assistant',
      text: 'Ask me anything about this ongoing match — top scorer, wickets fallen, current run rate, required runs, or recent balls. I answer strictly using verified data stored in MySQL.',
      source: 'DATABASE',
    },
  ]);
  const endRef = useRef(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [thread.length, asking]);

  const submitQuestion = async (qText) => {
    setError('');
    const trimmed = qText.trim();
    if (!trimmed) return;
    if (!isAuthenticated) {
      setError('Please log in to ask the Match AI.');
      return;
    }

    setThread((prev) => [...prev, { role: 'user', text: trimmed }]);
    setQuestion('');
    setAsking(true);

    try {
      const res = await api.post(`/api/matches/${matchId}/ask`, { question: trimmed });
      setThread((prev) => [
        ...prev,
        {
          role: 'assistant',
          text: res.data.answer,
          source: res.data.source || 'DATABASE',
        },
      ]);
    } catch (err) {
      setError(extractErrorMessage(err, 'Could not fetch answer.'));
    } finally {
      setAsking(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h1 className="kb-score-font h2 fw-bold text-white mb-0">Ask the Match</h1>
          <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
            Grounded AI answers built strictly from stored match statistics — never fabricated.
          </p>
        </div>
        <span className="d-inline-flex align-items-center gap-1 small px-2 py-1 rounded-2" style={{ background: 'var(--kb-amber-soft)', color: '#fcd34d' }}>
          <Database size={13} />
          Verified MySQL Stats
        </span>
      </div>

      <MatchSubNav matchId={matchId} />

      <div className="row g-4">
        <div className="col-lg-8">
          <div className="kb-card overflow-hidden">
            <div className="kb-chat-scroll" style={{ height: 420 }}>
              {thread.map((item, idx) => (
                <div
                  key={idx}
                  className={`kb-chat-bubble ${item.role === 'user' ? 'self align-self-end' : ''}`}
                  style={{ maxWidth: '88%' }}
                >
                  <div className="d-flex align-items-center gap-2 mb-1">
                    {item.role === 'assistant' ? (
                      <>
                        <Sparkles size={13} style={{ color: 'var(--kb-amber)' }} />
                        <span className="small fw-semibold text-white">Krikbuzz AI</span>
                        <span style={{ fontSize: '0.68rem', color: 'var(--kb-text-dim)' }}>
                          {item.source === 'GEMINI_GROUNDED' ? 'Gemini · Grounded' : 'Verified DB'}
                        </span>
                      </>
                    ) : (
                      <span className="small fw-semibold text-white">You</span>
                    )}
                  </div>
                  <p className="small mb-0 text-light" style={{ lineHeight: 1.5 }}>
                    {item.text}
                  </p>
                </div>
              ))}
              {asking && (
                <div className="kb-chat-bubble d-inline-flex align-items-center gap-2" style={{ width: 'fit-content' }}>
                  <span className="spinner-border spinner-border-sm text-warning" role="status" aria-hidden="true" />
                  <span className="small" style={{ color: 'var(--kb-text-muted)' }}>
                    Checking stored match statistics...
                  </span>
                </div>
              )}
              <div ref={endRef} />
            </div>

            <div className="p-3 border-top border-secondary border-opacity-25" style={{ background: 'rgba(10,14,19,0.75)' }}>
              {error && (
                <div className="alert alert-danger border-0 bg-danger bg-opacity-10 text-danger-emphasis py-2 px-3 small d-flex align-items-center gap-2 mb-2">
                  <AlertCircle size={15} />
                  <span>{error}</span>
                </div>
              )}

              {!isAuthenticated ? (
                <div className="d-flex justify-content-between align-items-center flex-wrap gap-2">
                  <span className="small" style={{ color: 'var(--kb-text-muted)' }}>
                    Log in to ask live questions about this match.
                  </span>
                  <Link to="/login" state={{ from: `/match/${matchId}/ask` }} className="btn btn-kb-primary btn-sm">
                    Login to Ask AI
                  </Link>
                </div>
              ) : (
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    submitQuestion(question);
                  }}
                  className="d-flex gap-2"
                >
                  <input
                    id="ask-input"
                    type="text"
                    className="form-control kb-input"
                    placeholder="Ask e.g. Who is the top scorer?"
                    maxLength={300}
                    value={question}
                    onChange={(e) => setQuestion(e.target.value)}
                    disabled={asking}
                  />
                  <button type="submit" className="btn btn-kb-primary px-3 d-inline-flex align-items-center gap-1" disabled={asking}>
                    <Send size={15} />
                    <span className="d-none d-sm-inline">Ask</span>
                  </button>
                </form>
              )}
            </div>
          </div>
        </div>

        <div className="col-lg-4">
          <div className="kb-card p-4">
            <h2 className="h6 fw-bold text-white mb-2">Quick Questions</h2>
            <p className="small mb-3" style={{ color: 'var(--kb-text-muted)' }}>
              Click any prompt to query live MySQL statistics:
            </p>
            <div className="d-grid gap-2">
              {SAMPLE_QUESTIONS.map((q) => (
                <button
                  key={q}
                  type="button"
                  className="btn btn-kb-outline btn-sm text-start"
                  disabled={asking || !isAuthenticated}
                  onClick={() => submitQuestion(q)}
                >
                  {q}
                </button>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
