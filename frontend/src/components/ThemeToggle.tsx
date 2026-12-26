import { useEffect, useState } from 'react'
import { resolveTheme, THEME_KEY, type Theme } from '../theme'

const device = () => window.matchMedia('(prefers-color-scheme: dark)')

// storage can be blocked by the browser; the switch still works, it is just not remembered
function savedTheme() {
  try { return localStorage.getItem(THEME_KEY) } catch { return null }
}

export default function ThemeToggle() {
  const [theme, setTheme] = useState<Theme>(() => resolveTheme(savedTheme(), device().matches))

  useEffect(() => {
    document.documentElement.dataset.theme = theme
  }, [theme])

  // until the user chooses, a change of the device setting is followed straight away
  useEffect(() => {
    const query = device()
    const follow = () => setTheme(resolveTheme(savedTheme(), query.matches))
    query.addEventListener('change', follow)
    return () => query.removeEventListener('change', follow)
  }, [])

  const next: Theme = theme === 'dark' ? 'light' : 'dark'
  const label = `Switch to ${next} mode`

  return (
    <button
      type="button"
      aria-label={label}
      title={label}
      onClick={() => {
        try { localStorage.setItem(THEME_KEY, next) } catch { /* not remembered */ }
        setTheme(next)
      }}
      className="grid size-9 shrink-0 cursor-pointer place-items-center rounded-full border border-line-strong text-ink transition hover:bg-tint"
    >
      <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        {theme === 'dark' ? (
          <>
            <circle cx="12" cy="12" r="4" />
            <path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
          </>
        ) : (
          <path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />
        )}
      </svg>
    </button>
  )
}
