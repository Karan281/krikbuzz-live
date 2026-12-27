import { useEffect, useState, useRef } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Send, ShieldAlert, MessageSquare } from 'lucide-react';
import api, { extractErrorMessage } from '../services/api';
import { createMatchSocket } from '../services/socket';
import { useAuth } from '../context/AuthContext';
import MatchSubNav from '../components/MatchSubNav';
import { LoadingState, WsStatusPill } from '../components/MatchBadges';

function formatTime(iso) {
  if (!iso) return '';
  try {
    return new Date(iso).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  } catch {
    return '';
  }
}

export default function FanChatPage() {
  const { matchId = 'demo' } = useParams();
  const { user, isAuthenticated } = useAuth();
  const [messages, setMessages] = useState([]);
  const [text, setText] = useState('');
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const [wsStatus, setWsStatus] = useState('connecting');
  const bottomRef = useRef(null);

  useEffect(() => {
    let mounted = true;
    api
      .get(`/api/matches/${matchId}/chat`)
      .then((res) => {
        if (mounted) setMessages(res.data || []);
      })
      .catch((err) => {
        if (mounted) setError(extractErrorMessage(err, 'Unable to load chat messages.'));
      })
      .finally(() => {
        if (mounted) setLoading(false);
      });

    const socket = createMatchSocket({
      matchId,
      initialSince: 999999,
      onStatusChange: (st) => {
        if (mounted) setWsStatus(st);
      },
      onEvent: (event) => {
        if (!mounted) return;
        if (event.type === 'chat' && event.message) {
          setMessages((prev) => {
            if (prev.some((m) => m.id === event.message.id)) return prev;
            return [...prev, event.message];
          });
        }
      },
    });

    return () => {
      mounted = false;
      socket.close();
    };
  }, [matchId]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length]);

  const handleSend = async (e) => {
    e.preventDefault();
    setError('');
    const trimmed = text.trim();
    if (!trimmed) {
      setError('Type a message before sending.');
      return;
    }
    if (!isAuthenticated) {
      setError('Please log in to post in fan chat.');
      return;
    }

    setSending(true);
    try {
      const res = await api.post(`/api/matches/${matchId}/chat`, { text: trimmed });
      setMessages((prev) => (prev.some((m) => m.id === res.data.id) ? prev : [...prev, res.data]));
      setText('');
    } catch (err) {
      const status = err.response?.status;
      if (status === 422) {
        setError(extractErrorMessage(err, 'Message blocked by moderation policy.'));
      } else if (status === 429) {
        setError(extractErrorMessage(err, 'Too fast! Max 5 messages per 10 seconds.'));
      } else {
        setError(extractErrorMessage(err, 'Could not send message.'));
      }
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h1 className="kb-score-font h2 fw-bold text-white mb-0">Live Fan Chat</h1>
          <p className="small mb-0" style={{ color: 'var(--kb-text-muted)' }}>
            Moderated by Gemini AI &amp; safety filters · Limit: 5 messages per 10 seconds
          </p>
        </div>
        <WsStatusPill status={wsStatus} />
      </div>

      <MatchSubNav matchId={matchId} />

      <div className="row justify-content-center">
        <div className="col-lg-9">
          <div className="kb-card overflow-hidden">
            <div className="kb-chat-scroll">
              {loading && <LoadingState label="Loading fan chat..." />}
              {!loading && messages.length === 0 && (
                <div className="text-center my-auto py-5" style={{ color: 'var(--kb-text-muted)' }}>
                  <MessageSquare size={30} className="mb-2 opacity-50" />
                  <p className="mb-0">No messages yet. Start the match conversation!</p>
                </div>
              )}
              {!loading &&
                messages.map((m) => {
                  const isSelf = user?.id === m.userId;
                  return (
                    <div key={m.id} className={`kb-chat-bubble ${isSelf ? 'self align-self-end' : ''}`} style={{ maxWidth: '88%' }}>
                      <div className="d-flex align-items-center justify-content-between gap-3 mb-1">
                        <div className="d-flex align-items-center gap-2">
                          <span className="small fw-semibold text-white">{m.userName}</span>
                          {m.userRole === 'ADMIN' && (
                            <span className="badge bg-warning bg-opacity-25 text-warning-emphasis" style={{ fontSize: '0.62rem' }}>
                              ADMIN
                            </span>
                          )}
                        </div>
                        <span style={{ fontSize: '0.7rem', color: 'var(--kb-text-dim)' }}>
                          {formatTime(m.createdAt)}
                        </span>
                      </div>
                      <p className="small mb-0 text-light" style={{ wordBreak: 'break-word' }}>
                        {m.text}
                      </p>
                    </div>
                  );
                })}
              <div ref={bottomRef} />
            </div>

            <div className="p-3 border-top border-secondary border-opacity-25" style={{ background: 'rgba(10,14,19,0.75)' }}>
              {error && (
                <div className="alert alert-warning border-0 bg-danger bg-opacity-10 text-danger-emphasis py-2 px-3 small d-flex align-items-center gap-2 mb-2" role="alert">
                  <ShieldAlert size={16} className="flex-shrink-0" />
                  <span>{error}</span>
                </div>
              )}

              {!isAuthenticated ? (
                <div className="d-flex justify-content-between align-items-center flex-wrap gap-2">
                  <span className="small" style={{ color: 'var(--kb-text-muted)' }}>
                    Log in to send messages in the live fan chat.
                  </span>
                  <Link to="/login" state={{ from: `/match/${matchId}/chat` }} className="btn btn-kb-primary btn-sm">
                    Login to Chat
                  </Link>
                </div>
              ) : (
                <form onSubmit={handleSend} className="d-flex gap-2">
                  <input
                    id="chat-input"
                    type="text"
                    className="form-control kb-input"
                    placeholder="Share your reaction to the match..."
                    maxLength={500}
                    value={text}
                    onChange={(e) => setText(e.target.value)}
                    disabled={sending}
                  />
                  <button type="submit" className="btn btn-kb-primary px-3 d-inline-flex align-items-center gap-1" disabled={sending}>
                    {sending ? (
                      <span className="spinner-border spinner-border-sm" role="status" aria-hidden="true" />
                    ) : (
                      <Send size={15} />
                    )}
                    <span className="d-none d-sm-inline">Send</span>
                  </button>
                </form>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
