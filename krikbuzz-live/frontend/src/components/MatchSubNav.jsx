import { NavLink } from 'react-router-dom';
import { Radio, Target, Trophy, MessageSquare, Sparkles } from 'lucide-react';

export default function MatchSubNav({ matchId = 'demo' }) {
  const links = [
    { to: `/match/${matchId}`, label: 'Live Centre', icon: Radio, end: true },
    { to: `/match/${matchId}/predictions`, label: 'Predictions', icon: Target },
    { to: `/match/${matchId}/leaderboard`, label: 'Leaderboard', icon: Trophy },
    { to: `/match/${matchId}/chat`, label: 'Fan Chat', icon: MessageSquare },
    { to: `/match/${matchId}/ask`, label: 'Ask AI', icon: Sparkles },
  ];

  return (
    <div className="kb-tabs mb-4">
      {links.map(({ to, label, icon: Icon, end }) => (
        <NavLink
          key={to}
          to={to}
          end={end}
          className={({ isActive }) => `kb-tab-btn d-inline-flex align-items-center gap-2 ${isActive ? 'active' : ''}`}
        >
          <Icon size={15} />
          <span>{label}</span>
        </NavLink>
      ))}
    </div>
  );
}
