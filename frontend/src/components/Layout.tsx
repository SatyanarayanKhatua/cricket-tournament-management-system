import { useState } from 'react'
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { logout, useSession } from '../auth/useAuth'

const nav = ({ isActive }: { isActive: boolean }) =>
  `rounded-lg px-3.5 py-1.5 font-bold transition ${isActive ? 'bg-accent text-white' : 'text-muted hover:bg-tint hover:text-deep'}`

export default function Layout() {
  const session = useSession()
  const navigate = useNavigate()
  // On a phone the account links live in a small menu instead of taking a whole row.
  const [menu, setMenu] = useState(false)
  const signOut = () => {
    setMenu(false)
    logout().then(() => navigate('/'))
  }

  return (
    <>
      {/* only pinned to the top on larger screens: on a phone it would eat too much of the page */}
      <header className="relative z-20 border-b-[3px] border-grass bg-white/90 text-ink backdrop-blur-md sm:sticky sm:top-0">
        <nav className="mx-auto flex max-w-[1440px] flex-wrap items-center gap-x-3 gap-y-1 px-4 py-2 sm:min-h-15 sm:px-10">
          <Link to="/" className="mr-1 flex items-center gap-2.5 text-xl font-black text-deep sm:mr-3">
            <span className="bat-logo" aria-hidden="true" />
            <span>CricketHub</span>
          </Link>

          {/* on a phone this drops to its own row under the logo; signed-out visitors do not need it */}
          <div className={`order-3 flex w-full gap-1.5 sm:order-none sm:w-auto ${session ? '' : 'hidden sm:flex'}`}>
            <NavLink to="/" end className={nav}>Home</NavLink>
            {session && <NavLink to="/score" className={nav}>Score</NavLink>}
            {session?.role === 'ADMIN' && <NavLink to="/manage" className={nav}>Manage</NavLink>}
          </div>

          <div className="ml-auto flex items-center gap-4">
            {session ? (
              <>
                {/* laptop and tablet: everything in the bar */}
                <span className="hidden text-muted sm:inline">{session.username} · {session.role === 'ADMIN' ? 'Admin' : 'Scorer'}</span>
                <Link to="/change-password" className="hidden text-muted hover:text-deep sm:inline">Change password</Link>
                <button className="hidden cursor-pointer text-muted hover:text-deep sm:inline" onClick={signOut}>Log out</button>

                {/* phone: one button that opens the same links */}
                <div className="relative sm:hidden">
                  <button
                    className="cursor-pointer rounded-lg border border-line-strong px-3 py-1.5 font-bold text-ink"
                    aria-expanded={menu}
                    aria-haspopup="menu"
                    onClick={() => setMenu((open) => !open)}
                  >
                    {session.username} ▾
                  </button>
                  {menu && (
                    <div role="menu" className="absolute right-0 z-30 mt-2 w-48 rounded-xl border border-line bg-white p-2 shadow-lg">
                      <p className="px-3 py-1 text-xs text-muted">{session.role === 'ADMIN' ? 'Admin' : 'Scorer'}</p>
                      <Link role="menuitem" to="/change-password" onClick={() => setMenu(false)} className="block rounded-lg px-3 py-2 font-semibold hover:bg-tint">
                        Change password
                      </Link>
                      <button role="menuitem" className="block w-full cursor-pointer rounded-lg px-3 py-2 text-left font-semibold hover:bg-tint" onClick={signOut}>
                        Log out
                      </button>
                    </div>
                  )}
                </div>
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
