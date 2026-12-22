import { useQuery } from '@tanstack/react-query'
import { Link, Navigate } from 'react-router-dom'
import { api } from '../../api/client'
import type { Match } from '../../api/types'
import { useSession } from '../../auth/useAuth'
import { Alert, Card } from '../../components/ui'

export default function ScoreList() {
  const session = useSession()
  const matches = useQuery({ queryKey: ['matches', 'all'], queryFn: () => api<Match[]>('/api/matches') })
  if (!session) return <Navigate to="/login" replace state={{ from: '/score' }} />

  const group = (title: string, status: Match['status'], action: string, empty: string) => {
    const list = matches.data?.filter((m) => m.status === status) ?? []
    return (
      <section className="mb-6">
        <h2 className="mb-2 text-base font-bold">{title}</h2>
        {matches.data && !list.length && <p className="text-slate-500">{empty}</p>}
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
          {list.map((m) => (
            <Card key={m.id}>
              <p className="text-slate-500">{m.tournamentName} · {m.matchName}</p>
              <p className="my-1 text-lg font-bold">{m.team1Name} v {m.team2Name}</p>
              <p className="mb-3 text-slate-500">
                {new Date(m.matchDateTime).toLocaleString('en-GB', { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' })} · {m.venue}
              </p>
              <Link to={`/score/${m.id}`} className="inline-block rounded-lg bg-emerald-700 px-4 py-2 font-semibold text-white">
                {action}
              </Link>
            </Card>
          ))}
        </div>
      </section>
    )
  }

  return (
    <>
      <h1 className="mb-4 text-2xl font-bold">Score a match</h1>
      {matches.error && <Alert>{matches.error.message}</Alert>}
      {matches.isPending && <p className="text-slate-500">Loading…</p>}
      {group('In progress', 'LIVE', 'Continue scoring', 'No match is in progress.')}
      {group('Scheduled', 'SCHEDULED', 'Set up match', 'No scheduled matches. An admin can add them under Manage.')}
      {group('Finished', 'COMPLETED', 'Open', 'No finished matches yet.')}
    </>
  )
}
