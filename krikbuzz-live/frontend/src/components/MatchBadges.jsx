export function StatusBadge({ status }) {
  const s = (status || '').toUpperCase();
  if (s === 'LIVE') {
    return (
      <span className="kb-live-tag">
        <span className="kb-live-dot" aria-hidden="true" />
        Live
      </span>
    );
  }
  if (s === 'PAUSED') {
    return <span className="kb-status-paused">Paused</span>;
  }
  if (s === 'COMPLETED') {
    return <span className="kb-status-completed">Completed</span>;
  }
  return <span className="kb-status-upcoming">Upcoming</span>;
}

export function BallChip({ outcome, size = 'md' }) {
  const normalized = outcome === 'WD' || outcome === 'NB' ? outcome : outcome;
  const cls =
    normalized === '4'
      ? 'kb-ball-4'
      : normalized === '6'
      ? 'kb-ball-6'
      : normalized === 'W'
      ? 'kb-ball-W'
      : normalized === '0'
      ? 'kb-ball-0'
      : normalized === 'WD' || normalized === 'NB'
      ? 'kb-ball-WD'
      : '';
  const style = size === 'sm' ? { width: 28, height: 28, fontSize: '0.78rem' } : undefined;
  return (
    <span className={`kb-ball ${cls}`} style={style} title={`Outcome: ${outcome}`}>
      {outcome === '0' ? '•' : outcome}
    </span>
  );
}

export function TeamCrest({ code, color = '#10b981', small = false }) {
  return (
    <span
      className={`kb-crest ${small ? 'kb-crest-sm' : ''}`}
      style={{ background: `linear-gradient(145deg, ${color} 0%, ${color}bb 100%)` }}
      aria-hidden="true"
    >
      {code}
    </span>
  );
}

export function LoadingState({ label = 'Loading match data...' }) {
  return (
    <div className="d-flex flex-column align-items-center justify-content-center py-5 text-center">
      <div className="spinner-border text-success mb-3" role="status" aria-hidden="true" />
      <p className="mb-0" style={{ color: 'var(--kb-text-muted)' }}>
        {label}
      </p>
    </div>
  );
}

export function WsStatusPill({ status }) {
  const map = {
    live: { color: '#10b981', bg: 'rgba(16,185,129,0.14)', text: 'WS Live' },
    connecting: { color: '#f59e0b', bg: 'rgba(245,158,11,0.15)', text: 'Connecting' },
    reconnecting: { color: '#f59e0b', bg: 'rgba(245,158,11,0.15)', text: 'Reconnecting' },
    offline: { color: '#94a3b8', bg: 'rgba(148,163,184,0.15)', text: 'Offline' },
  };
  const cfg = map[status] || map.connecting;
  return (
    <span
      className="d-inline-flex align-items-center gap-2 px-2 py-1 rounded-2 fw-semibold"
      style={{ background: cfg.bg, color: cfg.color, fontSize: '0.73rem', letterSpacing: '0.04em' }}
    >
      <span
        style={{
          width: 7,
          height: 7,
          borderRadius: '50%',
          background: cfg.color,
        }}
      />
      {cfg.text}
    </span>
  );
}
