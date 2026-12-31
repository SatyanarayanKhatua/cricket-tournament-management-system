import { Navigate, NavLink, Outlet, useLocation, useSearchParams } from 'react-router-dom'
import { useSession } from '../../auth/useAuth'
import Hint from '../../components/Hint'
import { Alert } from '../../components/ui'
import type { TextKey } from '../../i18n/text'

const tabs = [
  ['tournaments', 'Tournaments'],
  ['teams', 'Teams and players'],
  ['matches', 'Matches'],
  ['fixtures', 'Fixtures and playoffs'],
]

const HINTS: Record<string, TextKey> = {
  tournaments: 'hint.tournaments', teams: 'hint.teams', matches: 'hint.matches', fixtures: 'hint.fixtures',
}

export default function ManageLayout() {
  const session = useSession()
  const location = useLocation()
  const [params] = useSearchParams()

  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  // Hiding the screens is a convenience; the server enforces the role.
  if (session.role !== 'ADMIN') return <Alert>Only an admin can use this page.</Alert>

  return (
    <>
      <h1 className="mb-3 text-2xl font-bold">Manage</h1>
      <nav className="mb-4 flex gap-6 overflow-x-auto whitespace-nowrap border-b border-line">
        {tabs.map(([path, label]) => (
          <NavLink key={path} to={{ pathname: path, search: params.toString() }}
            className={({ isActive }) => `py-2 ${isActive ? 'border-b-3 border-accent font-bold text-accent' : 'text-muted'}`}>
            {label}
          </NavLink>
        ))}
      </nav>
      {HINTS[location.pathname.split('/').pop() ?? ''] && <Hint textKey={HINTS[location.pathname.split('/').pop() ?? '']} />}
      <Outlet />
    </>
  )
}
