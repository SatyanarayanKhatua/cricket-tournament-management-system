import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { api } from '../api/client'
import type { Innings, Match, Tournament } from '../api/types'
import { useSession } from '../auth/useAuth'
import { Alert, Card } from '../components/ui'
import MatchRow from './MatchRow'
import { recentResults } from './results'

const REFRESH_MS = 10_000

/** A ball is bowled, the batter swings, CRACK, and it all repeats. */
function PitchHero() {
  return (
    <section className="scene rise-in mb-6" aria-hidden="true">
      <div className="scene-cloud" style={{ left: '12%' }} />
      <div className="scene-cloud scene-cloud-b" />
      <h2 className="absolute top-3.5 left-6 z-10 text-lg leading-tight font-black text-deep sm:text-2xl">
        <span className="mb-1 block text-xs tracking-[3px] text-accent">LIVE CRICKET SCORES</span>
        Game on, on a perfect pitch.
      </h2>
      <div className="scene-pitch" />
      <div className="scene-stump scene-stump-l"><u /><u /><u /></div>
      <div className="scene-stump scene-stump-r"><u /><u /><u /></div>
      <div className="scene-shadow" />
      <div className="scene-ball" />
      <div className="scene-bat" />
      <div className="scene-crack">CRACK!</div>
    </section>
  )
}

function LiveCard({ match }: { match: Match }) {
  const session = useSession()
  const { data: innings = [] } = useQuery({
    queryKey: ['innings', match.id],
    queryFn: () => api<Innings[]>(`/api/matches/${match.id}/innings`),
    refetchInterval: REFRESH_MS,
  })
  const current = [...innings].sort((a, b) => b.inningsNumber - a.inningsNumber)[0]

  // A side can bat twice (Tests, super overs), so list each of its scores.
  const score = (teamId: number) => {
    const own = innings.filter((i) => i.battingTeamId === teamId)
    if (!own.length) return 'yet to bat'
    return own.map((i) => `${i.totalRuns}/${i.wickets}${i === current ? ` (${i.oversCompleted})` : ''}`).join(' & ')
  }

  return (
    <Card className="rise-in transition hover:-translate-y-1 hover:">
      <div className="flex items-center justify-between gap-2 text-muted">
        <span>{match.tournamentName} · {match.matchName}</span>
        <span className="inline-flex items-center gap-1.5 rounded-full bg-bad/15 px-2.5 py-0.5 text-xs font-extrabold tracking-widest text-bad">
          <i className="live-dot size-2 rounded-full bg-bad" />LIVE
        </span>
      </div>
      {[[match.team1Id, match.team1Name], [match.team2Id, match.team2Name]].map(([id, name]) => (
        <div key={id} className={`mt-2 flex items-baseline justify-between gap-3 text-xl font-bold ${current?.battingTeamId === id ? '' : 'text-muted'}`}>
          <span>{name}</span>
          <span className={`text-right tabular-nums ${current?.battingTeamId === id ? ' text-3xl font-black text-deep' : ''}`}>{score(id as number)}</span>
        </div>
      ))}
      {current?.runsLeft != null && current.ballsRemaining != null && (
        <p className="mt-2 font-semibold text-accent">
          Need {current.runsLeft} from {current.ballsRemaining} balls
        </p>
      )}
      <Link to={`/matches/${match.id}`} className="mt-2 mr-4 inline-block font-semibold text-accent underline">Full scorecard →</Link>
      {session && <Link to={`/score/${match.id}`} className="mt-2 inline-block font-semibold text-accent underline">Score this match →</Link>}
    </Card>
  )
}

const badge = {
  ONGOING: 'bg-bad/15 text-bad',
  UPCOMING: 'bg-tint-strong text-soft',
  COMPLETED: 'bg-accent/20 text-accent',
}

const date = (iso: string) =>
  new Date(`${iso}T00:00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })

export default function Home() {
  const live = useQuery({
    queryKey: ['matches', 'LIVE'],
    queryFn: () => api<Match[]>('/api/matches?status=LIVE'),
    refetchInterval: REFRESH_MS,
  })
  const finished = useQuery({
    queryKey: ['matches', 'COMPLETED'],
    queryFn: () => api<Match[]>('/api/matches?status=COMPLETED'),
    refetchInterval: 30_000,
  })
  const tournaments = useQuery({ queryKey: ['tournaments'], queryFn: () => api<Tournament[]>('/api/tournaments') })
  const results = recentResults(finished.data ?? [])

  return (
    <>
      <PitchHero />

      <h1 className="mb-4 text-2xl font-bold">Live now</h1>
      {live.error && <Alert>{live.error.message}</Alert>}
      {live.isPending && <p className="text-muted">Loading…</p>}
      {live.data?.length === 0 && <p className="text-muted">No matches are being played right now.</p>}
      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {live.data?.map((match) => <LiveCard key={match.id} match={match} />)}
      </div>

      <h2 className="mt-7 mb-4 text-xl font-bold">Recent results</h2>
      {finished.error && <Alert>{finished.error.message}</Alert>}
      {finished.isPending && <p className="text-muted">Loading…</p>}
      {finished.data && results.length === 0 && <p className="text-muted">No match has finished yet.</p>}
      <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
        {results.map((m) => <MatchRow key={m.id} match={m} showTournament />)}
      </div>

      <h2 className="mt-7 mb-4 text-xl font-bold">Tournaments</h2>
      {tournaments.error && <Alert>{tournaments.error.message}</Alert>}
      {tournaments.isPending && <p className="text-muted">Loading…</p>}
      {tournaments.data?.length === 0 && <p className="text-muted">No tournaments yet.</p>}
      {!!tournaments.data?.length && (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-160 text-left">
            <thead className="text-xs uppercase text-muted">
              <tr>{['Tournament', 'Location', 'Format', 'Dates', 'Status', ''].map((h, i) => <th key={i} className="p-2">{h}</th>)}</tr>
            </thead>
            <tbody>
              {tournaments.data.map((t) => (
                <tr key={t.id} className="border-t border-line">
                  <td className="p-2 font-bold">
                    <Link to={`/tournaments/${t.id}`} className="text-deep underline decoration-line-strong underline-offset-4 hover:text-accent">{t.name}</Link>
                  </td>
                  <td className="p-2">{t.location}</td>
                  <td className="p-2">{t.format}</td>
                  <td className="p-2">{date(t.startDate)} – {date(t.endDate)}</td>
                  <td className="p-2">
                    <span className={`rounded-full px-2 py-0.5 text-xs font-bold ${badge[t.status]}`}>{t.status}</span>
                  </td>
                  <td className="p-2 text-right">
                    <Link to={`/tournaments/${t.id}`} className="font-bold text-accent hover:underline">Matches & table →</Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </>
  )
}
