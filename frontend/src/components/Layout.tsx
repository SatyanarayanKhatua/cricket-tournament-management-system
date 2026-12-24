import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { logout, useSession } from '../auth/useAuth'

const nav = ({ isActive }: { isActive: boolean }) =>
  `rounded-lg px-3.5 py-1.5 font-bold transition ${isActive ? 'bg-accent text-white' : 'text-muted hover:bg-tint hover:text-deep'}`

export default function Layout() {
  const session = useSession()
  const navigate = useNavigate()

  return (
    <>
      <header className="sticky top-0 z-20 border-b-[3px] border-grass bg-white/90 text-ink backdrop-blur-md">
        <nav className="mx-auto flex min-h-15 max-w-[1440px] flex-wrap items-center gap-x-3 gap-y-2 px-4 py-2 sm:px-10">
          <Link to="/" className="mr-3 flex items-center gap-2.5 text-xl font-black text-deep">
            <span className="bat-logo" aria-hidden="true" />
            <span>CricketHub</span>
          </Link>
          <NavLink to="/" end className={nav}>Home</NavLink>
          {session && <NavLink to="/score" className={nav}>Score</NavLink>}
          {session?.role === 'ADMIN' && <NavLink to="/manage" className={nav}>Manage</NavLink>}
          <div className="ml-auto flex items-center gap-4">
            {session ? (
              <>
                <span className="text-muted">{session.username} · {session.role === 'ADMIN' ? 'Admin' : 'Scorer'}</span>
                <Link to="/change-password" className="text-muted hover:text-deep">Change password</Link>
                <button
                  className="cursor-pointer text-muted hover:text-deep"
                  onClick={() => logout().then(() => navigate('/'))}
                >
                  Log out
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="rounded-lg border border-line-strong px-3 py-1 font-bold text-ink hover:bg-tint">Log in</Link>
                <Link to="/register" className="rounded-lg bg-accent px-3 py-1 font-bold text-white shadow-sm">Register</Link>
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
