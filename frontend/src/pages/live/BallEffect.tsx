import { useMemo } from 'react'
import type { EffectKind } from './effectLogic'

const CROWD = ['#f59f00', '#2f9e44', '#b91c1c', '#1c7ed6', '#7048e8']

/** Ground-level FOUR / SIX / WICKET animation for people watching a live match. It ignores clicks. */
export default function BallEffect({ kind }: { kind: EffectKind }) {
  // a fixed row of spectators (not random), so nothing jumps when the page re-renders
  const crowd = useMemo(() => Array.from({ length: 22 }, (_, i) => ({ left: i * 4.6, delay: i * 55, color: CROWD[i % CROWD.length] })), [])
  const word = kind === 'FOUR' ? 'Four!' : kind === 'SIX' ? 'Six!' : 'Wicket!'

  return (
    <div className="pointer-events-none fixed inset-0 z-50 overflow-hidden" role="status" aria-live="polite">
      <span className="sr-only">{word}</span>
      {kind === 'FOUR' && (
        <>
          <div className="fx-rope" />
          <div className="fx-trail" />
          <div className="fx-roll" />
          <div className="fx-flag" aria-hidden="true">4</div>
        </>
      )}
      {kind === 'SIX' && (
        <>
          <div className="fx-arc" />
          <div className="fx-board" aria-hidden="true">SIX</div>
          {crowd.map((c, i) => (
            <i key={i} className="fx-head" style={{ left: `${c.left}vw`, animationDelay: `${c.delay}ms`, background: c.color }} />
          ))}
        </>
      )}
      {kind === 'WICKET' && (
        <>
          <div className="fx-stumps" aria-hidden="true"><u /><u /><u /></div>
          <div className="fx-bail" />
          <div className="fx-bail fx-bail-b" />
          <div className="fx-bubble" aria-hidden="true">HOWZAT!</div>
        </>
      )}
    </div>
  )
}
