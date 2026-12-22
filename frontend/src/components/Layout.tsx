import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { logout, useSession } from '../auth/useAuth'

export default function Layout() {
  const session = useSession()
  const navigate = useNavigate()

  return (
    <>
      <header className="bg-emerald-900 text-white">
        <nav className="mx-auto flex min-h-15 max-w-[1440px] flex-wrap items-center gap-x-6 gap-y-2 px-4 py-2 sm:px-10">
          <Link to="/" className="text-lg font-bold">🏏 CricketHub</Link>
          <NavLink to="/" className={({ isActive }) => (isActive ? 'font-semibold' : 'text-emerald-200')}>
            Home
          </NavLink>
          {session && (
            <NavLink to="/score" className={({ isActive }) => (isActive ? 'font-semibold' : 'text-emerald-200')}>
              Score
            </NavLink>
          )}
          {session?.role === 'ADMIN' && (
            <NavLink to="/manage" className={({ isActive }) => (isActive ? 'font-semibold' : 'text-emerald-200')}>
              Manage
            </NavLink>
          )}
          <div className="ml-auto flex items-center gap-4">
            {session ? (
              <>
                <span>{session.username} · {session.role === 'ADMIN' ? 'Admin' : 'Scorer'}</span>
                <Link to="/change-password" className="text-emerald-200">Change password</Link>
                <button
                  className="cursor-pointer text-emerald-200"
                  onClick={() => logout().then(() => navigate('/'))}
                >
                  Log out
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="rounded-lg bg-white px-3 py-1 font-semibold text-slate-900">Log in</Link>
                <Link to="/register" className="rounded-lg bg-emerald-600 px-3 py-1 font-semibold">Register</Link>
              </>
            )}
          </div>
        </nav>
      </header>
      <main className="mx-auto max-w-[1440px] px-4 py-6 sm:px-10">
        <Outlet />
      </main>
    </>
  )
}
