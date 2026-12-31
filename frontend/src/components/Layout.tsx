import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { logout, useSession } from '../auth/useAuth'
import AccountMenu from './AccountMenu'
import LanguageSwitch from './LanguageSwitch'
import ThemeToggle from './ThemeToggle'
import WicketLogo from './WicketLogo'

const nav = ({ isActive }: { isActive: boolean }) =>
  `rounded-lg px-3.5 py-1.5 font-bold transition ${isActive ? 'bg-accent text-white' : 'text-muted hover:bg-tint hover:text-deep'}`

export default function Layout() {
  const session = useSession()
  const navigate = useNavigate()

  return (
    <>
      {/* only pinned to the top on larger screens: on a phone it would eat too much of the page */}
      <header className="relative z-20 border-b-[3px] border-grass bg-surface/90 text-ink backdrop-blur-md sm:sticky sm:top-0 print:hidden">
        <nav className="mx-auto flex max-w-[1440px] flex-wrap items-center gap-x-3 gap-y-1 px-4 py-2 sm:min-h-15 sm:px-10">
          <Link to="/" className="mr-1 flex items-center gap-2.5 text-xl font-black text-deep sm:mr-3">
            <WicketLogo />
            <span>CricketHub</span>
          </Link>

          {/* on a phone this drops to its own row under the logo; signed-out visitors do not need it */}
          <div className={`order-3 flex w-full gap-1.5 sm:order-none sm:w-auto ${session ? '' : 'hidden sm:flex'}`}>
            <NavLink to="/" end className={nav}>Home</NavLink>
            {session && <NavLink to="/score" className={nav}>Score</NavLink>}
            {session?.role === 'ADMIN' && <NavLink to="/manage" className={nav}>Manage</NavLink>}
          </div>

          <div className="ml-auto flex items-center gap-3">
            <LanguageSwitch />
            <ThemeToggle />
            {session ? (
              <AccountMenu session={session} onLogout={() => logout().then(() => navigate('/'))} />
            ) : (
              <>
                <Link to="/login" className="rounded-lg border border-line-strong px-3 py-1 font-bold text-ink hover:bg-tint">Log in</Link>
                <Link to="/register" className="rounded-lg bg-accent px-3 py-1 font-bold text-white shadow-sm">Register</Link>
              </>
            )}
          </div>
        </nav>
      </header>
      <main className="mx-auto max-w-[1440px] px-4 py-6 sm:px-10 print:max-w-none print:p-0">
        <Outlet />
      </main>
      <footer className="px-4 pb-6 text-center text-xs text-muted print:hidden">
        © 2026 Satyanarayan Khatua. All rights reserved.
      </footer>
    </>
  )
}
