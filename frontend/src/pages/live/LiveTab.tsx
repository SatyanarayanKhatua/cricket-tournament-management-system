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
  dot: 'bg-slate-200 text-slate-600',
  run: 'bg-sky-100 text-sky-800',
  boundary: 'bg-emerald-600 text-white',
  wicket: 'bg-red-600 text-white',
  extra: 'bg-amber-100 text-amber-800',
}

export function BallChip({ ball }: { ball: FeedBall }) {
  return (
    <span
      title={ball.text}
      className={`inline-flex h-8 min-w-8 items-center justify-center rounded-full px-2 text-sm font-bold ${chip[ball.tone]}`}
    >
      {ball.symbol}
    </span>
  )
}

export default function LiveTab({ match, innings }: { match: Match; innings: Innings[] }) {
  const current = currentInnings(innings)
  if (!current) return <p className="text-slate-500">The match has not started yet.</p>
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

      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <div>
          <p className="text-slate-500">{innings.battingTeamName} · innings {innings.inningsNumber}{innings.superOver ? ' (super over)' : ''}</p>
          <p className="text-4xl font-extrabold tabular-nums">
            {innings.totalRuns}/{innings.wickets}
            <span className="ml-2 text-lg font-semibold text-slate-500">
              ({innings.oversCompleted}{innings.oversLimit ? `/${innings.oversLimit}` : ''} ov)
            </span>
          </p>
        </div>
        <div className="text-right text-sm">
          <p>CRR <span className="font-bold">{crr.toFixed(2)}</span></p>
          {rrr != null && <p>RRR <span className="font-bold">{rrr.toFixed(2)}</span></p>}
        </div>
      </div>

      {update && (
        <p className="mt-3 rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-900">
          <span className="mr-2 font-bold">Update</span>{update.text}
        </p>
      )}
      {match.status === 'COMPLETED' && match.resultSummary && (
        <p className="mt-2 font-semibold text-emerald-700">{match.resultSummary}</p>
      )}
      {inProgress && innings.runsLeft != null && innings.ballsRemaining != null && (
        <p className="mt-2 font-semibold text-emerald-700">
          {innings.battingTeamName} need {innings.runsLeft} run{innings.runsLeft === 1 ? '' : 's'} from {innings.ballsRemaining} ball{innings.ballsRemaining === 1 ? '' : 's'}
        </p>
      )}
      {inProgress && innings.freeHit && <p className="mt-2 font-bold text-amber-700">FREE HIT</p>}

      {inProgress && (
        <>
          <table className="mt-4 w-full text-left text-sm">
            <thead>
              <tr><th className="py-1 text-xs uppercase text-slate-500">Batter</th>{['R', 'B', '4s', '6s', 'SR'].map((h) => <th key={h} className="py-1 text-right text-xs uppercase text-slate-500">{h}</th>)}</tr>
            </thead>
            <tbody>
              {batters.map((b) => {
                const f = figures(b.id)
                return (
                  <tr key={b.id} className="border-t border-slate-100">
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

          {unbroken && (
            <p className="mt-2 text-sm text-slate-600">
              Partnership: <span className="font-semibold">{unbroken.runs}</span> runs from {unbroken.balls} balls
            </p>
          )}

          {innings.currentBowlerName && (
            <p className="mt-2 text-sm">
              <span className="font-semibold">{innings.currentBowlerName}</span>
              {bowler && (
                <span className="text-slate-600">
                  {' '}{Math.floor(bowler.legalBalls / 6)}.{bowler.legalBalls % 6}-{bowler.runsConceded}-{bowler.wickets} (econ {bowler.economy.toFixed(2)})
                </span>
              )}
            </p>
          )}
        </>
      )}

      {!!over.length && (
        <div className="mt-4">
          <p className="mb-1 text-xs uppercase text-slate-500">This over</p>
          <div className="flex flex-wrap gap-1.5">{over.map((b) => <BallChip key={b.id} ball={b} />)}</div>
        </div>
      )}

      {recent.length > 1 && (
        <div className="mt-4">
          <p className="mb-1 text-xs uppercase text-slate-500">Last overs</p>
          <div className="flex flex-wrap gap-2 text-sm">
            {recent.map((o) => (
              <span key={o.over} className="rounded-md bg-slate-100 px-2 py-1">
                Ov {o.over + 1}: <span className="font-bold">{o.runs}</span>{o.wickets > 0 && <span className="text-red-600"> · {o.wickets}W</span>}
              </span>
            ))}
          </div>
        </div>
      )}

      {!!feed.length && (
        <div className="mt-4 border-t border-slate-100 pt-3 text-sm">
          <p className="mb-1 text-xs uppercase text-slate-500">Latest</p>
          <ul className="space-y-1">
            {[...feed].reverse().slice(0, 3).map((b) => (
              <li key={b.id}>
                <span className="mr-2 font-mono text-slate-500">{b.label}</span>{b.text}
                {b.note && <span className="block font-semibold text-emerald-700">{b.note}</span>}
              </li>
            ))}
          </ul>
        </div>
      )}
    </Card>
  )
}
