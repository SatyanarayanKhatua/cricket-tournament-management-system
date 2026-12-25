import { useIsFetching, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link, Navigate, useLocation, useParams } from 'react-router-dom'
import { api } from '../../api/client'
import type { Innings, Match, Player, PlayingXi } from '../../api/types'
import { useSession } from '../../auth/useAuth'
import { Alert, Button } from '../../components/ui'
import { didNotBat, dismissalText, extrasLine, extrasOf, runRateText } from './report'
import { overs, useInningsDetail, useMatch, useSides, type Side } from './useMatchData'

interface FallOfWicket { wicket: number; score: number; overs: string; batterName: string }

const th = 'border-b border-black px-1.5 py-1 text-xs font-bold uppercase'
const td = 'px-1.5 py-1'
const num = `${td} text-right tabular-nums`

function InningsReport({ innings, side }: { innings: Innings; side: Side | undefined }) {
  const { deliveries, batting, bowling } = useInningsDetail(innings.id)
  const fow = useQuery({
    queryKey: ['fow', innings.id],
    queryFn: () => api<FallOfWicket[]>(`/api/innings/${innings.id}/fall-of-wickets`),
  })
  const extras = extrasOf(deliveries.data ?? [])
  const dnb = side && batting.data ? didNotBat(side.players, batting.data) : []

  return (
    <section className="mt-6 break-inside-avoid-page">
      <div className="flex items-baseline justify-between border-b-2 border-black pb-1">
        <h2 className="text-lg font-bold">
          {innings.battingTeamName} <span className="text-sm font-normal">innings{innings.superOver ? ' (super over)' : ''}</span>
        </h2>
        <p className="text-lg font-bold">
          {innings.totalRuns}/{innings.wickets} <span className="text-sm font-normal">({innings.oversCompleted} ov)</span>
        </p>
      </div>

      <table className="mt-2 w-full text-left text-[13px]">
        <thead>
          <tr>
            <th className={th}>Batter</th><th className={th}>How out</th>
            {['R', 'B', '4s', '6s', 'SR'].map((h) => <th key={h} className={`${th} text-right`}>{h}</th>)}
          </tr>
        </thead>
        <tbody>
          {batting.data?.map((b) => (
            <tr key={b.batterId} className="break-inside-avoid border-b border-gray-300">
              <td className={`${td} font-semibold`}>{b.batterName}</td>
              <td className={`${td} text-gray-700`}>{dismissalText(b, deliveries.data ?? [])}</td>
              <td className={`${num} font-bold`}>{b.runs}</td>
              <td className={num}>{b.ballsFaced}</td>
              <td className={num}>{b.fours}</td>
              <td className={num}>{b.sixes}</td>
              <td className={num}>{b.strikeRate.toFixed(1)}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <p className="mt-1.5 text-[13px]"><b>Extras:</b> {extrasLine(extras)}</p>
      <p className="text-[13px]">
        <b>Total:</b> {innings.totalRuns} for {innings.wickets} wickets ({innings.oversCompleted} overs, run rate {runRateText(innings.totalRuns, innings.legalBalls)})
      </p>
      {dnb.length > 0 && <p className="text-[13px]"><b>Did not bat:</b> {dnb.join(', ')}</p>}
      {!!fow.data?.length && (
        <p className="mt-1 text-[13px]">
          <b>Fall of wickets:</b> {fow.data.map((w) => `${w.score}-${w.wicket} (${w.batterName}, ${w.overs} ov)`).join(', ')}
        </p>
      )}

      <table className="mt-3 w-full text-left text-[13px]">
        <thead>
          <tr>
            <th className={th}>Bowler</th>
            {['O', 'R', 'W', 'Econ'].map((h) => <th key={h} className={`${th} text-right`}>{h}</th>)}
          </tr>
        </thead>
        <tbody>
          {bowling.data?.map((b) => (
            <tr key={b.bowlerId} className="break-inside-avoid border-b border-gray-300">
              <td className={`${td} font-semibold`}>{b.bowlerName}</td>
              <td className={num}>{overs(b.legalBalls)}</td>
              <td className={num}>{b.runsConceded}</td>
              <td className={`${num} font-bold`}>{b.wickets}</td>
              <td className={num}>{b.economy.toFixed(2)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  )
}

function Report({ match, innings, sides }: { match: Match; innings: Innings[]; sides: readonly [Side, Side] }) {
  const loading = useIsFetching() > 0
  const [today] = useState(() => new Date().toLocaleDateString('en-GB', { dateStyle: 'long' }))
  const played = [...innings].filter((i) => i.status !== 'NOT_STARTED').sort((a, b) => a.inningsNumber - b.inningsNumber)
  const toss = sides.find((s) => s.id === match.tossWinnerTeamId)
  const everyone: Player[] = sides.flatMap((s) => s.squad)
  const star = everyone.find((p) => p.id === match.playerOfTheMatchId)
  const title = `${match.team1Name} vs ${match.team2Name} - Scorecard`

  // The browser names the saved PDF after the page title.
  useEffect(() => {
    const previous = document.title
    document.title = title
    return () => { document.title = previous }
  }, [title])

  return (
    <>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2 print:hidden">
        <Link to={`/score/${match.id}`} className="text-accent underline">← Back to the match</Link>
        <div className="flex items-center gap-3">
          <span className="text-xs text-muted">In the print window, choose "Save as PDF".</span>
          <Button disabled={loading} onClick={() => window.print()}>{loading ? 'Loading…' : 'Download PDF'}</Button>
        </div>
      </div>

      <article className="mx-auto max-w-[820px] bg-white p-6 text-black shadow-sm print:max-w-none print:p-0 print:shadow-none">
        <header className="border-b-2 border-black pb-2 text-center">
          <p className="text-xs font-bold uppercase tracking-widest">{match.tournamentName}</p>
          <h1 className="text-2xl font-black">{match.team1Name} vs {match.team2Name}</h1>
          <p className="text-[13px]">
            {match.matchName} · {match.venue} · {new Date(match.matchDateTime).toLocaleDateString('en-GB', { dateStyle: 'long' })} · {match.format}
            {match.scheduledOvers ? ` · ${match.scheduledOvers} overs` : ''}
          </p>
          {toss && <p className="text-[13px]">{toss.name} won the toss and chose to {match.tossDecision?.toLowerCase()}.</p>}
          {match.resultSummary && <p className="mt-1 text-base font-bold">{match.resultSummary}</p>}
          {star && <p className="text-[13px]">Player of the match: <b>{star.name}</b></p>}
        </header>

        {played.map((i) => (
          <InningsReport key={i.id} innings={i} side={sides.find((s) => s.id === i.battingTeamId)} />
        ))}

        <footer className="mt-8 border-t border-gray-400 pt-1 text-center text-[11px] text-gray-600">
          Scorecard generated by CricketHub on {today}
        </footer>
      </article>
    </>
  )
}

function Loaded({ match, innings, xi }: { match: Match; innings: Innings[]; xi: PlayingXi }) {
  const { sides, error } = useSides(match, xi)
  if (error) return <Alert>{error.message}</Alert>
  if (!sides) return <p className="text-muted">Loading…</p>
  return <Report match={match} innings={innings} sides={sides} />
}

/** A clean, printable scorecard of a finished match, for scorers and admins to save as a PDF. */
export default function ScoreReport() {
  const session = useSession()
  const location = useLocation()
  const id = Number(useParams().matchId)
  const { match, innings, xi } = useMatch(id)

  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  const error = match.error ?? innings.error ?? xi.error
  if (error) return <Alert>{error.message}</Alert>
  if (!match.data || !innings.data || !xi.data) return <p className="text-muted">Loading…</p>
  if (match.data.status !== 'COMPLETED') {
    return (
      <>
        <Alert>The scorecard can be downloaded once the match is completed.</Alert>
        <Link to={`/score/${id}`} className="text-accent underline">← Back to the match</Link>
      </>
    )
  }
  return <Loaded match={match.data} innings={innings.data} xi={xi.data} />
}
