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
        {matches.data && !list.length && <p className="text-muted">{empty}</p>}
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
          {list.map((m) => (
            <Card key={m.id}>
              <p className="text-muted">{m.tournamentName} · {m.matchName}</p>
              <p className="my-1 text-lg font-bold">{m.team1Name} v {m.team2Name}</p>
              <p className="mb-3 text-muted">
                {new Date(m.matchDateTime).toLocaleString('en-GB', { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' })} · {m.venue}
              </p>
              <div className="flex flex-wrap gap-2">
                <Link to={`/score/${m.id}`} className="inline-block rounded-lg bg-accent px-4 py-2 font-bold text-white">
                  {action}
                </Link>
                {status === 'COMPLETED' && (
                  <Link to={`/score/${m.id}/report`} className="inline-block rounded-lg border-2 border-accent px-4 py-2 font-bold text-accent hover:bg-tint">
                    Download scorecard
                  </Link>
                )}
              </div>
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
      {matches.isPending && <p className="text-muted">Loading…</p>}
      {group('In progress', 'LIVE', 'Continue scoring', 'No match is in progress.')}
      {group('Scheduled', 'SCHEDULED', 'Set up match', 'No scheduled matches. An admin can add them under Manage.')}
      {group('Finished', 'COMPLETED', 'Open', 'No finished matches yet.')}
    </>
  )
}
