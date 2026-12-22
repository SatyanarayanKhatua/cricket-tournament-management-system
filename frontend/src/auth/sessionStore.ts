import type { Session } from '../api/types'

// Kept in localStorage so a scorer stays signed in across reloads and tabs.
const KEY = 'crickethub.session'
const listeners = new Set<() => void>()
let cachedRaw: string | null = null
let cached: Session | null = null

export function getSession(): Session | null {
  const raw = localStorage.getItem(KEY)
  if (raw !== cachedRaw) {
    cachedRaw = raw
    try {
      cached = raw ? (JSON.parse(raw) as Session) : null
    } catch {
      cached = null
    }
  }
  return cached
}

export function setSession(session: Session | null) {
  if (session) localStorage.setItem(KEY, JSON.stringify(session))
  else localStorage.removeItem(KEY)
  listeners.forEach((listener) => listener())
}

export function subscribe(listener: () => void) {
  listeners.add(listener)
  window.addEventListener('storage', listener)
  return () => {
    listeners.delete(listener)
    window.removeEventListener('storage', listener)
  }
}
