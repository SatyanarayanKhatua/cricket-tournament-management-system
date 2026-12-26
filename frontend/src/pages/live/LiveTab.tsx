import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/client'
import { useComments } from '../../api/useComments'
import type { Innings, Match } from '../../api/types'
import { Alert, Card } from '../../components/ui'
import { useInningsDetail } from '../score/useMatchData'
import { buildFeed, currentInnings, overSummaries, runRate, thisOver, type FeedBall } from './ballFeed'

interface Partnership {
  wicket: number | null
  batter1Name: string
  batter1Runs: number
  batter2Name: string
  batter2Runs: number
  runs: number
  balls: number
}

const chip: Record<FeedBall['tone'], string> = {
  dot: 'bg-tint-strong text-muted',
  run: 'bg-sky-100 text-sky-800',
  boundary: 'bg-grass text-white',
  six: 'bg-warn text-[#3a2300]',
  wicket: 'bg-bad text-white',
  extra: 'bg-amber-100 text-amber-800',
}

/** How far the chasing side is towards the target, as a ring that fills up. */
function TargetRing({ runs, target }: { runs: number; target: number }) {
  const pct = Math.min(100, Math.round((runs / target) * 100))
  return (
    <div className="relative size-24 shrink-0" role="img" aria-label={`${pct}% of the target`}>
      <svg viewBox="0 0 132 132" className="-rotate-90">
        <circle cx="66" cy="66" r="56" fill="none" strokeWidth="12" className="stroke-tint-strong" />
        <circle
          cx="66" cy="66" r="56" fill="none" strokeWidth="12" strokeLinecap="round" stroke="#2f9e44"
          strokeDasharray="352" strokeDashoffset={352 * (1 - pct / 100)}
          style={{ transition: 'stroke-dashoffset 1s cubic-bezier(0.2, 0.8, 0.2, 1)' }}
        />
      </svg>
      <div className="absolute inset-0 grid place-content-center text-center">
        <b className="text-xl tabular-nums">{pct}%</b>
        <small className="text-[9px] tracking-wider text-muted">OF TARGET</small>
      </div>
    </div>
  )
}

export function BallChip({ ball }: { ball: FeedBall }) {
  return (
    <span
      title={ball.text}
      className={`chip-pop inline-flex size-10 min-w-10 items-center justify-center rounded-full px-1 text-sm font-black ${chip[ball.tone]}`}
    >
      {ball.symbol}
    </span>
  )
}

/** Shown where score updates appear, once a match has been abandoned, with the reason the scorer gave. */
function AbandonedNotice({ match }: { match: Match }) {
  if (match.status !== 'CANCELLED') return null
  return (
    <p role="alert" className="mt-3 rounded-lg border border-bad/30 bg-red-50 px-3 py-2 text-sm text-bad">
      <span className="mr-2 font-extrabold uppercase">Match abandoned</span>
      {match.cancelReason ?? 'This match has been cancelled.'}
    </p>
  )
}

export default function LiveTab({ match, innings }: { match: Match; innings: Innings[] }) {
  const current = currentInnings(innings)
  if (!current) {
    return (
      <>
        <AbandonedNotice match={match} />
        <p className="mt-3 text-muted">{match.status === 'CANCELLED' ? 'No ball was bowled.' : 'The match has not started yet.'}</p>
      </>
    )
  }
  return <LiveBody key={current.id} match={match} innings={current} />
}

function LiveBody({ match, innings }: { match: Match; innings: Innings }) {
  const { deliveries, batting, bowling } = useInningsDetail(innings.id)
  const partnerships = useQuery({
    queryKey: ['partnerships', innings.id],
    queryFn: () => api<Partnership[]>(`/api/innings/${innings.id}/partnerships`),
  })

  const comments = useComments(match.id)
  const feed = buildFeed(deliveries.data ?? [])
  // The newest scorer update, shown while no ball has been bowled since it was posted.
  const lastBall = feed.length ? feed[feed.length - 1].deliveryNumber : 0
  const update = [...(comments.data ?? [])].reverse().find((c) => c.inningsId === innings.id && c.afterDeliveryNumber >= lastBall)
  const over = thisOver(feed)
  const recent = overSummaries(feed).slice(-5)
  const inProgress = innings.status === 'IN_PROGRESS'

  const batters = [
    { id: innings.strikerId, name: innings.strikerName, strike: true },
    { id: innings.nonStrikerId, name: innings.nonStrikerName, strike: false },
  ].filter((b) => b.id != null)
  const figures = (id: number | null) => batting.data?.find((b) => b.batterId === id)
  const bowler = bowling.data?.find((b) => b.bowlerId === innings.currentBowlerId)
  const unbroken = partnerships.data?.find((p) => p.wicket == null)

  const crr = runRate(innings.totalRuns, innings.legalBalls)
  const rrr = innings.runsLeft != null && innings.ballsRemaining ? (innings.runsLeft * 6) / innings.ballsRemaining : null
  const error = deliveries.error ?? batting.error ?? bowling.error

  return (
    <Card>
      {error && <Alert>{error.message}</Alert>}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-4">
          {innings.target != null && <TargetRing runs={innings.totalRuns} target={innings.target} />}
          <div>
            <p className="text-muted">{innings.battingTeamName} · innings {innings.inningsNumber}{innings.superOver ? ' (super over)' : ''}</p>
            {/* keyed on the score so the number pulses every time it changes */}
            <p key={`${innings.totalRuns}-${innings.wickets}`} className="bump inline-block text-5xl font-black tabular-nums text-deep">
              {innings.totalRuns}/{innings.wickets}
              <span className="ml-2 text-lg font-semibold text-muted">
                ({innings.oversCompleted}{innings.oversLimit ? `/${innings.oversLimit}` : ''} ov)
              </span>
            </p>
          </div>
        </div>
        <div className="flex gap-2 text-sm">
          <span className="rounded-full bg-tint-strong px-3 py-1 text-muted">CRR <b className="text-ink">{crr.toFixed(2)}</b></span>
          {rrr != null && <span className="rounded-full bg-tint-strong px-3 py-1 text-muted">RRR <b className="text-ink">{rrr.toFixed(2)}</b></span>}
        </div>
      </div>

      {innings.oversLimit ? (
        <div className="relative mt-3 h-2.5 rounded-full bg-tint-strong" aria-hidden="true">
          <span
            className="relative block h-full rounded-full bg-gradient-to-r from-accent to-good transition-[width] duration-700"
            style={{ width: `${Math.min(100, (innings.legalBalls / (innings.oversLimit * 6)) * 100)}%` }}
          >
            <span className="mini-ball absolute -right-2 top-1/2 -mt-2 !size-4" />
          </span>
        </div>
      ) : null}

      <AbandonedNotice match={match} />
      {update && (
        <p className="mt-3 rounded-lg bg-warn/15 px-3 py-2 text-sm text-amber-700">
          <span className="mr-2 font-bold">Update</span>{update.text}
        </p>
      )}
      {match.status === 'COMPLETED' && match.resultSummary && (
        <p className="mt-2 font-semibold text-accent">{match.resultSummary}</p>
      )}
      {inProgress && innings.runsLeft != null && innings.ballsRemaining != null && (
        <p className="mt-2 font-semibold text-accent">
          {innings.battingTeamName} need {innings.runsLeft} run{innings.runsLeft === 1 ? '' : 's'} from {innings.ballsRemaining} ball{innings.ballsRemaining === 1 ? '' : 's'}
        </p>
      )}
      {inProgress && innings.freeHit && <p className="mt-2 font-bold text-amber-700">FREE HIT</p>}

      {inProgress && (
        <>
          <table className="mt-4 w-full text-left text-sm">
            <thead>
              <tr><th className="py-1 text-xs uppercase text-muted">Batter</th>{['R', 'B', '4s', '6s', 'SR'].map((h) => <th key={h} className="py-1 text-right text-xs uppercase text-muted">{h}</th>)}</tr>
            </thead>
            <tbody>
              {batters.map((b) => {
                const f = figures(b.id)
                return (
                  <tr key={b.id} className="border-t border-line">
                    <td className="py-1 font-semibold">{b.name}{b.strike ? ' *' : ''}</td>
                    <td className="py-1 text-right font-bold tabular-nums">{f?.runs ?? 0}</td>
                    <td className="py-1 text-right tabular-nums">{f?.ballsFaced ?? 0}</td>
                    <td className="py-1 text-right tabular-nums">{f?.fours ?? 0}</td>
                    <td className="py-1 text-right tabular-nums">{f?.sixes ?? 0}</td>
                    <td className="py-1 text-right tabular-nums">{(f?.strikeRate ?? 0).toFixed(1)}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
          {innings.batterSelectionRequired && (
            <p className="mt-2 text-sm font-semibold text-bad">Wicket! The next batter is coming in.</p>
          )}

          {unbroken && (
            <p className="mt-2 text-sm text-soft">
              Partnership: <span className="font-semibold">{unbroken.runs}</span> runs from {unbroken.balls} balls
            </p>
          )}

          {innings.currentBowlerName && (
            <p className="mt-2 text-sm">
              <span className="font-semibold">{innings.currentBowlerName}</span>
              {bowler && (
                <span className="text-soft">
                  {' '}{Math.floor(bowler.legalBalls / 6)}.{bowler.legalBalls % 6}-{bowler.runsConceded}-{bowler.wickets} (econ {bowler.economy.toFixed(2)})
                </span>
              )}
            </p>
          )}
        </>
      )}

      {!!over.length && (
        <div className="mt-4">
          <p className="mb-1 text-xs uppercase text-muted">This over</p>
          <div className="flex flex-wrap gap-2">
            {over.map((b) => <BallChip key={b.id} ball={b} />)}
            {Array.from({ length: Math.max(0, 6 - over.length) }, (_, i) => (
              <span key={`empty-${i}`} className="size-10 rounded-full border-2 border-dashed border-line-strong" />
            ))}
          </div>
        </div>
      )}

      {recent.length > 1 && (
        <div className="mt-4">
          <p className="mb-1 text-xs uppercase text-muted">Last overs</p>
          <div className="flex flex-wrap gap-2 text-sm">
            {recent.map((o) => (
              <span key={o.over} className="rounded-md bg-tint-strong px-2 py-1">
                Ov {o.over + 1}: <span className="font-bold">{o.runs}</span>{o.wickets > 0 && <span className="text-bad"> · {o.wickets}W</span>}
              </span>
            ))}
          </div>
        </div>
      )}

      {!!feed.length && (
        <div className="mt-4 border-t border-line pt-3 text-sm">
          <p className="mb-1 text-xs uppercase text-muted">Latest</p>
          <ul className="space-y-1">
            {[...feed].reverse().slice(0, 3).map((b) => (
              <li key={b.id}>
                {/* newest first: the over summary comes after the last ball, so it goes above it */}
                {b.overNote && <span className="mb-1 block rounded-md bg-tint-strong px-2 py-1 font-bold text-deep">{b.overNote}</span>}
                <span className="mr-2 font-mono text-muted">{b.label}</span>{b.text}
                {b.note && <span className="block font-semibold text-accent">{b.note}</span>}
              </li>
            ))}
          </ul>
        </div>
      )}
    </Card>
  )
}
