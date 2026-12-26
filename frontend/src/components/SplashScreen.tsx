import { useEffect, useState } from 'react'
import { API_URL } from '../api/client'
import { SPLASH_MIN_MS, markSplashSeen, splashFinished, splashProgress, splashSeen } from './splash'

const DESCRIPTION =
  'Run a whole cricket tournament in one place. Set up teams and matches, score every ball live, and let everyone follow the score, scorecard, commentary and points table from their phone.'

/** Letters that appear one after another. The full text stays readable to screen readers. */
function Letters({ text, start, step = 0.05 }: { text: string; start: number; step?: number }) {
  return (
    <span aria-label={text}>
      {[...text].map((ch, i) => (
        <span key={i} aria-hidden="true" className="sp-rise inline-block whitespace-pre" style={{ animationDelay: `${start + i * step}s` }}>{ch}</span>
      ))}
    </span>
  )
}

/** Words that appear one after another. */
function Words({ text, start, step = 0.06 }: { text: string; start: number; step?: number }) {
  return (
    <span aria-label={text}>
      {text.split(' ').map((w, i) => (
        <span key={i} aria-hidden="true" className="sp-rise inline-block" style={{ animationDelay: `${start + i * step}s` }}>{w}&nbsp;</span>
      ))}
    </span>
  )
}

/** A red leather cricket ball with its raised seam and stitching; it spins as it bounces. */
function CricketBall() {
  return (
    <svg viewBox="0 0 64 64" className="splash-spin size-16 drop-shadow-lg">
      <defs>
        <radialGradient id="ball-leather" cx="35%" cy="30%" r="75%">
          <stop offset="0" stopColor="#e5484d" />
          <stop offset="0.55" stopColor="#c1272d" />
          <stop offset="1" stopColor="#7d1519" />
        </radialGradient>
      </defs>
      <circle cx="32" cy="32" r="30" fill="url(#ball-leather)" />
      <g fill="none" stroke="#f6e7c8" strokeLinecap="round">
        <path d="M21 6.5C30 20 30 44 21 57.5" strokeWidth="1.4" />
        <path d="M43 6.5C34 20 34 44 43 57.5" strokeWidth="1.4" />
        <path d="M17.5 10.5C27 23 27 41 17.5 53.5" strokeWidth="1.6" strokeDasharray="1.6 3.2" />
        <path d="M46.5 10.5C37 23 37 41 46.5 53.5" strokeWidth="1.6" strokeDasharray="1.6 3.2" />
        <path d="M24.5 10C32 22 32 42 24.5 54" strokeWidth="1.6" strokeDasharray="1.6 3.2" />
        <path d="M39.5 10C32 22 32 42 39.5 54" strokeWidth="1.6" strokeDasharray="1.6 3.2" />
      </g>
      <ellipse cx="22" cy="18" rx="9" ry="5" fill="#fff" opacity="0.18" transform="rotate(-30 22 18)" />
    </svg>
  )
}

/** A small chip-and-spark logo for the "AI Engineer" tag. */
function AiLogo() {
  return (
    <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <rect x="6" y="6" width="12" height="12" rx="2.5" />
      <path d="M9 3v3M15 3v3M9 18v3M15 18v3M3 9h3M3 15h3M18 9h3M18 15h3" />
      <path d="M12 9.2l.9 1.9 1.9.9-1.9.9-.9 1.9-.9-1.9-1.9-.9 1.9-.9z" fill="currentColor" stroke="none" />
    </svg>
  )
}

/**
 * A welcome screen shown once per visit. Its text appears piece by piece while the free server wakes up;
 * it lasts 10 seconds and can always be skipped.
 */
export default function SplashScreen() {
  const [visible, setVisible] = useState(() => !splashSeen())
  const [elapsed, setElapsed] = useState(0)
  const [ready, setReady] = useState(false)
  const [skipped, setSkipped] = useState(false)
  const leaving = skipped || splashFinished(elapsed, ready)

  // Wake the backend while the screen is showing, so the first real page loads quickly.
  useEffect(() => {
    if (!visible) return
    const controller = new AbortController()
    fetch(`${API_URL}/api/health`, { signal: controller.signal })
      .then((r) => setReady(r.ok))
      .catch(() => {})
    return () => controller.abort()
  }, [visible])

  useEffect(() => {
    if (!visible || leaving) return
    const start = Date.now()
    const timer = setInterval(() => setElapsed(Date.now() - start), 100)
    return () => clearInterval(timer)
  }, [visible, leaving])

  // Fade out, then remove.
  useEffect(() => {
    if (!visible || !leaving) return
    markSplashSeen()
    const timer = setTimeout(() => setVisible(false), 500)
    return () => clearTimeout(timer)
  }, [visible, leaving])

  if (!visible) return null
  const waiting = elapsed >= SPLASH_MIN_MS / 2 && !ready

  return (
    <div role="dialog" aria-label="Welcome to CricketHub"
      className={`fixed inset-0 z-[100] flex flex-col items-center justify-center overflow-hidden bg-gradient-to-b from-[#0f3d22] via-[#14532d] to-[#2b8a3e] px-6 text-center text-white transition-opacity duration-500 ${leaving ? 'opacity-0' : 'opacity-100'}`}>
      <button type="button" onClick={() => setSkipped(true)}
        className="absolute right-4 top-4 cursor-pointer rounded-full border border-white/40 px-4 py-1.5 text-sm font-bold text-white/90 hover:bg-white/10">
        Skip
      </button>

      <div className="splash-ball mb-5" aria-hidden="true"><CricketBall /></div>
      <h1 className="text-4xl font-black tracking-tight sm:text-6xl"><Letters text="CricketHub" start={0.3} step={0.1} /></h1>
      <p className="sp-rise mt-2 text-lg font-semibold text-white/90 sm:text-xl" style={{ animationDelay: '2s' }}>
        Live cricket scores and tournament management
      </p>
      <p className="mt-4 max-w-xl leading-relaxed text-white/80">
        <Words text={DESCRIPTION} start={3.2} step={0.1} />
      </p>

      <div className="mt-8 h-2 w-64 max-w-full overflow-hidden rounded-full bg-white/25" aria-hidden="true">
        <div className="h-full rounded-full bg-white transition-[width] duration-150" style={{ width: `${splashProgress(elapsed) * 100}%` }} />
      </div>
      <p className="mt-3 h-5 text-sm text-white/70" aria-live="polite">
        {waiting ? 'Waking up the server, almost there…' : 'Getting things ready…'}
      </p>

      <div className="absolute bottom-7 flex flex-col items-center gap-2 px-4">
        <p className="sp-rise text-sm text-white/75" style={{ animationDelay: '7s' }}>Developed and maintained by</p>
        <p className="text-2xl font-black tracking-wide text-[#ffd43b] sm:text-3xl">
          <Letters text="Satyanarayan Khatua" start={7.4} step={0.08} />
        </p>
        <span className="sp-pop inline-flex items-center gap-2 rounded-full border border-white/40 bg-white/15 px-4 py-1.5 text-sm font-bold" style={{ animationDelay: '9s' }}>
          <AiLogo /> Associate AI Engineer
        </span>
      </div>
    </div>
  )
}
