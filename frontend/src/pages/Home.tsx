import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { api } from '../api/client'
import type { Innings, Match, Tournament } from '../api/types'
import { useSession } from '../auth/useAuth'
import { Alert, Card } from '../components/ui'

const REFRESH_MS = 10_000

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
    <Card>
      <div className="flex justify-between gap-2 text-slate-500">
        <span>{match.tournamentName} · {match.matchName}</span>
        <span className="rounded-full bg-red-100 px-2 text-xs font-bold leading-5 text-red-700">● LIVE</span>
      </div>
      {[[match.team1Id, match.team1Name], [match.team2Id, match.team2Name]].map(([id, name]) => (
        <div key={id} className={`mt-2 flex justify-between gap-3 text-xl font-bold ${current?.battingTeamId === id ? '' : 'text-slate-500'}`}>
          <span>{name}</span>
          <span className="text-right">{score(id as number)}</span>
        </div>
      ))}
      {current?.runsLeft != null && current.ballsRemaining != null && (
        <p className="mt-2 font-semibold text-emerald-700">
          Need {current.runsLeft} from {current.ballsRemaining} balls
        </p>
      )}
      <Link to={`/matches/${match.id}`} className="mt-2 mr-4 inline-block font-semibold text-emerald-700 underline">Full scorecard →</Link>
      {session && <Link to={`/score/${match.id}`} className="mt-2 inline-block font-semibold text-emerald-700 underline">Score this match →</Link>}
    </Card>
  )
}

const badge = {
  ONGOING: 'bg-red-100 text-red-700',
  UPCOMING: 'bg-slate-200 text-slate-700',
  COMPLETED: 'bg-emerald-100 text-emerald-800',
}

const date = (iso: string) =>
  new Date(`${iso}T00:00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })

export default function Home() {
  const live = useQuery({
    queryKey: ['matches', 'LIVE'],
    queryFn: () => api<Match[]>('/api/matches?status=LIVE'),
    refetchInterval: REFRESH_MS,
  })
  const tournaments = useQuery({ queryKey: ['tournaments'], queryFn: () => api<Tournament[]>('/api/tournaments') })

  return (
    <>
      <h1 className="mb-4 text-2xl font-bold">Live now</h1>
      {live.error && <Alert>{live.error.message}</Alert>}
      {live.isPending && <p className="text-slate-500">Loading…</p>}
      {live.data?.length === 0 && <p className="text-slate-500">No matches are being played right now.</p>}
      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {live.data?.map((match) => <LiveCard key={match.id} match={match} />)}
      </div>

      <h2 className="mt-7 mb-4 text-xl font-bold">Tournaments</h2>
      {tournaments.error && <Alert>{tournaments.error.message}</Alert>}
      {tournaments.isPending && <p className="text-slate-500">Loading…</p>}
      {tournaments.data?.length === 0 && <p className="text-slate-500">No tournaments yet.</p>}
      {!!tournaments.data?.length && (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-160 text-left">
            <thead className="text-xs uppercase text-slate-500">
              <tr>{['Tournament', 'Location', 'Format', 'Dates', 'Status'].map((h) => <th key={h} className="p-2">{h}</th>)}</tr>
            </thead>
            <tbody>
              {tournaments.data.map((t) => (
                <tr key={t.id} className="border-t border-slate-100">
                  <td className="p-2 font-bold">{t.name}</td>
                  <td className="p-2">{t.location}</td>
                  <td className="p-2">{t.format}</td>
                  <td className="p-2">{date(t.startDate)} – {date(t.endDate)}</td>
                  <td className="p-2">
                    <span className={`rounded-full px-2 py-0.5 text-xs font-bold ${badge[t.status]}`}>{t.status}</span>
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
