import { BrowserRouter, Link, Navigate, Route, Routes } from 'react-router-dom'
import Layout from './components/Layout'
import { smallButton } from './components/ui'
import SplashScreen from './components/SplashScreen'
import ChangePassword from './pages/ChangePassword'
import Home from './pages/Home'
import Login from './pages/Login'
import Fixtures from './pages/manage/Fixtures'
import ManageLayout from './pages/manage/ManageLayout'
import Matches from './pages/manage/Matches'
import Teams from './pages/manage/Teams'
import Tournaments from './pages/manage/Tournaments'
import MatchPage from './pages/MatchPage'
import TournamentPage from './pages/TournamentPage'
import Register from './pages/Register'
import MatchScoring from './pages/score/MatchScoring'
import ScoreList from './pages/score/ScoreList'
import ScoreReport from './pages/score/ScoreReport'

export default function App() {
  return (
    <BrowserRouter>
      <SplashScreen />
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<Home />} />
          <Route path="matches/:matchId" element={<MatchPage />} />
          <Route path="tournaments/:tournamentId" element={<TournamentPage />} />
          <Route path="login" element={<Login />} />
          <Route path="register" element={<Register />} />
          <Route path="change-password" element={<ChangePassword />} />
          <Route path="manage" element={<ManageLayout />}>
            <Route index element={<Navigate to="tournaments" replace />} />
            <Route path="tournaments" element={<Tournaments />} />
            <Route path="teams" element={<Teams />} />
            <Route path="matches" element={<Matches />} />
            <Route path="fixtures" element={<Fixtures />} />
          </Route>
          <Route path="score" element={<ScoreList />} />
          <Route path="score/:matchId" element={<MatchScoring />} />
          <Route path="score/:matchId/report" element={<ScoreReport />} />
          <Route path="*" element={<p className="flex items-center gap-2">Page not found. <Link to="/" className={smallButton}>Go home</Link></p>} />
        </Route>
      </Routes>
    </BrowserRouter>
  )
}
