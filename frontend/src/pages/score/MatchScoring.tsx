import { Link, Navigate, useLocation, useParams } from 'react-router-dom'
import type { Innings, Match, PlayingXi } from '../../api/types'
import { useSession } from '../../auth/useAuth'
import { Alert } from '../../components/ui'
import Break from './Break'
import Console from './Console'
import Setup from './Setup'
import { useMatch, useSides } from './useMatchData'

function Stage({ match, innings, xi }: { match: Match; innings: Innings[]; xi: PlayingXi }) {
  const { sides, error } = useSides(match, xi)
  if (error) return <Alert>{error.message}</Alert>
  if (!sides) return <p className="text-slate-500">Loading…</p>

  const ordered = [...innings].sort((a, b) => a.inningsNumber - b.inningsNumber)
  const live = ordered.find((i) => i.status === 'IN_PROGRESS')
  // An older server omits the bowler state, which would leave every button disabled without explanation.
  if (live && live.bowlerSelectionRequired === undefined) {
    return <Alert>The backend is running an older version than this app, so scoring is unavailable. Restart the backend.</Alert>
  }
  if (live && match.status === 'LIVE') return <Console key={live.id} match={match} innings={live} sides={sides} xi={xi} />
  if (match.status === 'SCHEDULED' && !ordered.length) return <Setup match={match} sides={sides} xi={xi} />
  return <Break match={match} innings={ordered} sides={sides} xi={xi} />
}

export default function MatchScoring() {
  const session = useSession()
  const location = useLocation()
  const id = Number(useParams().matchId)
  const { match, innings, xi } = useMatch(id)

  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  const error = match.error ?? innings.error ?? xi.error

  return (
    <>
      <div className="mb-3">
        <Link to="/score" className="text-emerald-700 underline">← All matches</Link>
        {match.data && (
          <>
            <h1 className="text-xl font-bold lg:text-2xl">{match.data.team1Name} v {match.data.team2Name}</h1>
            <p className="text-slate-500">
              {match.data.matchName} · {match.data.format}
              {match.data.currentDay ? ` · Day ${match.data.currentDay}, session ${match.data.currentSession}` : ''}
            </p>
          </>
        )}
      </div>
      {error && <Alert>{error.message}</Alert>}
      {match.data && innings.data && xi.data
        ? <Stage key={id} match={match.data} innings={innings.data} xi={xi.data} />
        : !error && <p className="text-slate-500">Loading…</p>}
    </>
  )
}
