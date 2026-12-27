import { Link } from 'react-router-dom';

export default function Footer() {
  return (
    <footer className="kb-footer py-4 mt-5">
      <div className="container d-flex flex-column flex-md-row justify-content-between align-items-center gap-2">
        <div>
          <span className="fw-semibold text-light">Krikbuzz Live</span>
          <span className="mx-2 opacity-50">·</span>
          <span>Real-time Cricket Match Centre with Spring Boot, MySQL &amp; Gemini AI</span>
        </div>
        <div className="d-flex gap-3">
          <Link to="/match/demo" className="text-decoration-none" style={{ color: 'var(--kb-text-muted)' }}>
            Live Match
          </Link>
          <Link to="/match/demo/predictions" className="text-decoration-none" style={{ color: 'var(--kb-text-muted)' }}>
            Predictions
          </Link>
          <Link to="/match/demo/leaderboard" className="text-decoration-none" style={{ color: 'var(--kb-text-muted)' }}>
            Leaderboard
          </Link>
          <Link to="/match/demo/ask" className="text-decoration-none" style={{ color: 'var(--kb-text-muted)' }}>
            Ask the Match
          </Link>
        </div>
      </div>
    </footer>
  );
}
