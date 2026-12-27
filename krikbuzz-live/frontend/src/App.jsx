import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import Navbar from './components/Navbar';
import Footer from './components/Footer';
import HomePage from './pages/HomePage';
import LoginPage from './pages/LoginPage';
import SignupPage from './pages/SignupPage';
import LiveMatchPage from './pages/LiveMatchPage';
import PredictionsPage from './pages/PredictionsPage';
import LeaderboardPage from './pages/LeaderboardPage';
import FanChatPage from './pages/FanChatPage';
import AskMatchPage from './pages/AskMatchPage';
import AdminDashboardPage from './pages/AdminDashboardPage';

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Navbar />
        <main className="kb-main">
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/signup" element={<SignupPage />} />
            <Route path="/match/:matchId" element={<LiveMatchPage />} />
            <Route path="/match/:matchId/predictions" element={<PredictionsPage />} />
            <Route path="/match/:matchId/leaderboard" element={<LeaderboardPage />} />
            <Route path="/match/:matchId/chat" element={<FanChatPage />} />
            <Route path="/match/:matchId/ask" element={<AskMatchPage />} />
            <Route path="/admin" element={<AdminDashboardPage />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </main>
        <Footer />
      </BrowserRouter>
    </AuthProvider>
  );
}
