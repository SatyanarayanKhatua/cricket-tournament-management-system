import { Navigate, NavLink, Outlet, useLocation, useSearchParams } from 'react-router-dom'
import { useSession } from '../../auth/useAuth'
import { Alert } from '../../components/ui'

const tabs = [
  ['tournaments', 'Tournaments'],
  ['teams', 'Teams and players'],
  ['matches', 'Matches'],
  ['fixtures', 'Fixtures and playoffs'],
]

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
      <nav className="mb-4 flex gap-6 overflow-x-auto whitespace-nowrap border-b border-slate-200">
        {tabs.map(([path, label]) => (
          <NavLink key={path} to={{ pathname: path, search: params.toString() }}
            className={({ isActive }) => `py-2 ${isActive ? 'border-b-3 border-emerald-700 font-bold text-emerald-700' : 'text-slate-500'}`}>
            {label}
          </NavLink>
        ))}
      </nav>
      <Outlet />
    </>
  )
}
