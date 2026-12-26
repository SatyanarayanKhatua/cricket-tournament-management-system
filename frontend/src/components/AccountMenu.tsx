import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import type { Session } from '../api/types'

const roleLabel = (role: Session['role']) => (role === 'ADMIN' ? 'Admin' : 'Scorer')

function Avatar({ name, size }: { name: string; size: 'sm' | 'lg' }) {
  return (
    <span
      aria-hidden="true"
      className={`grid shrink-0 place-items-center rounded-full bg-gradient-to-br from-grass to-[#14532d] font-black text-white uppercase shadow-sm ${size === 'sm' ? 'size-8 text-sm' : 'size-11 text-lg'}`}
    >
      {name.trim().charAt(0) || '?'}
    </span>
  )
}

const KeyIcon = () => (
  <svg viewBox="0 0 24 24" className="size-5 shrink-0" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <circle cx="8" cy="15" r="4" /><path d="M10.8 12.2 20 3m-4 4 3 3m-5-1 2 2" />
  </svg>
)

const LogoutIcon = () => (
  <svg viewBox="0 0 24 24" className="size-5 shrink-0" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4m7 14 5-5-5-5m5 5H9" />
  </svg>
)

/**
 * The signed-in user's menu in the header: an avatar with the name and role, which opens a card with
 * Change password and Log out. Closes on a click outside, on Escape, and after choosing an item.
 */
export default function AccountMenu({ session, onLogout }: { session: Session; onLogout: () => void }) {
  const [open, setOpen] = useState(false)
  const root = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const outside = (e: MouseEvent) => {
      if (root.current && !root.current.contains(e.target as Node)) setOpen(false)
    }
    const escape = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', outside)
    document.addEventListener('keydown', escape)
    return () => {
      document.removeEventListener('mousedown', outside)
      document.removeEventListener('keydown', escape)
    }
  }, [open])

  const role = roleLabel(session.role)

  return (
    <div ref={root} className="relative">
      <button
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        className={`flex cursor-pointer items-center gap-2 rounded-full border py-1 pr-3 pl-1 transition hover:bg-tint ${open ? 'border-accent bg-tint' : 'border-line-strong bg-surface'}`}
      >
        <Avatar name={session.username} size="sm" />
        <span className="hidden text-left leading-tight sm:block">
          <b className="block max-w-32 truncate text-sm text-ink">{session.username}</b>
          <small className="block text-xs font-semibold text-accent">{role}</small>
        </span>
        <svg viewBox="0 0 20 20" className={`size-4 text-muted transition ${open ? 'rotate-180' : ''}`} fill="currentColor" aria-hidden="true">
          <path d="m5 7 5 6 5-6H5Z" />
        </svg>
      </button>

      {open && (
        <div role="menu" className="menu-pop absolute right-0 z-30 mt-2 w-64 overflow-hidden rounded-2xl border border-line bg-surface shadow-[0_16px_40px_rgb(20_83_45_/_0.18)]">
          <div className="flex items-center gap-3 bg-tint px-4 py-3">
            <Avatar name={session.username} size="lg" />
            <div className="min-w-0">
              <b className="block truncate text-ink">{session.username}</b>
              <span className="mt-0.5 inline-block rounded-full bg-accent px-2 py-0.5 text-[11px] font-extrabold tracking-wide text-white uppercase">{role}</span>
            </div>
          </div>
          <div className="p-2">
            <Link
              role="menuitem"
              to="/change-password"
              onClick={() => setOpen(false)}
              className="flex items-center gap-3 rounded-lg px-3 py-2.5 font-semibold text-ink transition hover:bg-tint"
            >
              <KeyIcon />
              Change password
            </Link>
            <button
              type="button"
              role="menuitem"
              onClick={() => {
                setOpen(false)
                onLogout()
              }}
              className="flex w-full cursor-pointer items-center gap-3 rounded-lg px-3 py-2.5 text-left font-semibold text-bad transition hover:bg-red-50"
            >
              <LogoutIcon />
              Log out
            </button>
          </div>
        </div>
      )}
    </div>
  )
}
