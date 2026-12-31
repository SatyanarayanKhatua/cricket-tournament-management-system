import { useQuery } from '@tanstack/react-query'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { api } from '../api/client'
import type { Innings, Match } from '../api/types'
import { useLiveMatch } from '../api/useLiveMatch'
import { Alert, Card, smallButton } from '../components/ui'
import BallEffect from './live/BallEffect'
import { useBallEffect } from './live/effectLogic'
import { currentInnings } from './live/ballFeed'
import ChartsTab from './live/ChartsTab'
import CommentaryTab from './live/CommentaryTab'
import LiveTab from './live/LiveTab'
import { useInningsDetail } from './score/useMatchData'

interface FallOfWicket {
  wicket: number
  score: number
  overs: string
  batterName: string
  dismissalType: string | null
}

interface Partnership {
  wicket: number | null
  batter1Name: string
  batter1Runs: number
  batter2Name: string
  batter2Runs: number
  extras: number
  runs: number
  balls: number
  endedBy: string | null
}

const TABS = [
  { key: 'live', label: 'Live' },
  { key: 'scorecard', label: 'Scorecard' },
  { key: 'commentary', label: 'Commentary' },
  { key: 'charts', label: 'Charts' },
]

const th = 'p-2 text-xs uppercase text-muted'
const num = 'p-2 text-right tabular-nums'
const pretty = (s: string | null) => (s ? s.toLowerCase().replaceAll('_', ' ') : 'not out')

function InningsCard({ innings }: { innings: Innings }) {
  const { batting, bowling } = useInningsDetail(innings.id)
  const fow = useQuery({
    queryKey: ['fow', innings.id],
    queryFn: () => api<FallOfWicket[]>(`/api/innings/${innings.id}/fall-of-wickets`),
  })
  const partnerships = useQuery({
    queryKey: ['partnerships', innings.id],
    queryFn: () => api<Partnership[]>(`/api/innings/${innings.id}/partnerships`),
  })

  const title = `${innings.battingTeamName} – innings ${innings.inningsNumber}${innings.superOver ? ' (super over)' : ''}`
  const error = batting.error ?? bowling.error ?? fow.error ?? partnerships.error

  return (
    <Card className="mb-4 overflow-x-auto">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h2 className="text-lg font-bold">{title}</h2>
        <span className="text-xl font-bold">
          {innings.totalRuns}/{innings.wickets} <span className="text-sm font-normal text-muted">({innings.oversCompleted} ov)</span>
        </span>
      </div>
      {error && <Alert>{error.message}</Alert>}

      <table className="mt-3 w-full min-w-120 text-left">
        <thead>
          <tr><th className={th}>Batter</th><th className={th} /><th className={`${th} text-right`}>R</th><th className={`${th} text-right`}>B</th><th className={`${th} text-right`}>4s</th><th className={`${th} text-right`}>6s</th><th className={`${th} text-right`}>SR</th></tr>
        </thead>
        <tbody>
          {batting.data?.map((b) => (
            <tr key={b.batterId} className="border-t border-line">
              <td className="p-2 font-semibold">{b.batterName}</td>
              <td className="p-2 text-muted">{b.out ? pretty(b.dismissalType) : 'not out'}</td>
              <td className={`${num} font-bold`}>{b.runs}</td>
              <td className={num}>{b.ballsFaced}</td>
              <td className={num}>{b.fours}</td>
              <td className={num}>{b.sixes}</td>
              <td className={num}>{b.strikeRate.toFixed(1)}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <table className="mt-4 w-full min-w-120 text-left">
        <thead>
          <tr><th className={th}>Bowler</th><th className={`${th} text-right`}>O</th><th className={`${th} text-right`}>R</th><th className={`${th} text-right`}>W</th><th className={`${th} text-right`}>Econ</th></tr>
        </thead>
        <tbody>
          {bowling.data?.map((b) => (
            <tr key={b.bowlerId} className="border-t border-line">
              <td className="p-2 font-semibold">{b.bowlerName}</td>
              <td className={num}>{Math.floor(b.legalBalls / 6)}.{b.legalBalls % 6}</td>
              <td className={num}>{b.runsConceded}</td>
              <td className={`${num} font-bold`}>{b.wickets}</td>
              <td className={num}>{b.economy.toFixed(2)}</td>
            </tr>
          ))}
        </tbody>
      </table>

      {!!fow.data?.length && (
        <p className="mt-4 text-sm text-soft">
          <span className="font-bold">Fall of wickets: </span>
          {fow.data.map((w) => `${w.score}-${w.wicket} (${w.batterName}, ${w.overs} ov)`).join(', ')}
        </p>
      )}

      {!!partnerships.data?.length && (
        <div className="mt-4 text-sm">
          <p className="font-bold">Partnerships</p>
          <ul className="mt-1 space-y-1 text-soft">
            {partnerships.data.map((p, i) => (
              <li key={i}>
                {p.wicket ? `Wicket ${p.wicket}` : 'Unbroken'}: {p.batter1Name} ({p.batter1Runs}) &amp; {p.batter2Name} ({p.batter2Runs}) –{' '}
                <span className="font-semibold">{p.runs}</span> runs from {p.balls} balls
              </li>
            ))}
          </ul>
        </div>
      )}
    </Card>
  )
}

/** Public match page: result, toss and a full scorecard for each innings. */
export default function MatchPage() {
  const matchId = Number(useParams().matchId)
  const match = useQuery({ queryKey: ['match', matchId], queryFn: () => api<Match>(`/api/matches/${matchId}`) })
  const innings = useQuery({
    queryKey: ['innings', matchId],
    queryFn: () => api<Innings[]>(`/api/matches/${matchId}/innings`),
  })

  // Only a live match streams; finished matches are loaded once.
  const connected = useLiveMatch(matchId, match.data?.status === 'LIVE')
  // FOUR / SIX / WICKET animation for each freshly bowled ball while the match is live
  const effect = useBallEffect(currentInnings(innings.data ?? [])?.id, match.data?.status === 'LIVE')

  // The tab lives in the URL so a link such as ?tab=commentary can be shared.
  const [params, setParams] = useSearchParams()
  const requested = params.get('tab')
  const tab = TABS.find((t) => t.key === requested)?.key ?? 'live'

  if (!Number.isFinite(matchId)) return <Alert>Invalid match.</Alert>
  if (match.error) return <Alert>{match.error.message}</Alert>
  if (!match.data) return <p className="text-muted">Loading…</p>

  const m = match.data
  const tossWinner = m.tossWinnerTeamId === m.team1Id ? m.team1Name : m.tossWinnerTeamId === m.team2Id ? m.team2Name : null

  return (
    <>
      {effect && <BallEffect key={effect.key} kind={effect.kind} />}
      <p className="text-muted">{m.tournamentName} · {m.stage.replace('_', ' ')}</p>
      <h1 className="text-3xl font-black text-deep">{m.team1Name} vs {m.team2Name}</h1>
      <p className="text-muted">
        {m.venue} · {new Date(m.matchDateTime).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })} · {m.format}
      </p>
      <p className="mt-2">
        <span className={`rounded-full px-2 py-0.5 text-xs font-bold ${m.status === 'LIVE' ? 'bg-bad/15 text-bad' : 'bg-tint-strong text-soft'}`}>
          {m.status === 'LIVE' ? '● LIVE' : m.status}
        </span>
        {m.status === 'LIVE' && !connected && <span className="ml-2 text-xs text-muted">reconnecting…</span>}
      </p>
      {m.resultSummary && <p className={`mt-2 text-lg font-semibold ${m.status === 'CANCELLED' ? 'text-bad' : 'text-accent'}`}>{m.resultSummary}</p>}
      {tossWinner && <p className="text-soft">{tossWinner} won the toss and chose to {m.tossDecision?.toLowerCase()}.</p>}

      <div className="mt-4 flex flex-wrap gap-1.5">
        {TABS.map((t) => (
          <button
            key={t.key}
            onClick={() => setParams(t.key === 'live' ? {} : { tab: t.key }, { replace: true })}
            className={`cursor-pointer rounded-full px-4 py-1.5 font-extrabold transition ${tab === t.key ? 'bg-accent text-white shadow-md' : 'bg-tint text-muted hover:bg-tint-strong'}`}
          >
            {t.label}
          </button>
        ))}
      </div>

      <div className="mt-4">
        {innings.error && <Alert>{innings.error.message}</Alert>}
        {innings.data && tab === 'live' && <LiveTab match={m} innings={innings.data} />}
        {innings.data && tab === 'commentary' && <CommentaryTab innings={innings.data} matchId={matchId} />}
        {innings.data && tab === 'charts' && <ChartsTab innings={innings.data} />}
        {innings.data && tab === 'scorecard' && (
          <>
            {innings.data.every((i) => i.status === 'NOT_STARTED') && <p className="text-muted">The match has not started yet.</p>}
            {innings.data.filter((i) => i.status !== 'NOT_STARTED').map((i) => <InningsCard key={i.id} innings={i} />)}
          </>
        )}
      </div>
      <Link to="/" className={smallButton}>← Back to home</Link>
    </>
  )
}
