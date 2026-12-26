import { Link } from 'react-router-dom'
import type { Match } from '../api/types'
import { matchDate, stageNote } from './results'

/** One match as a clickable card: the teams, when, and the result once it is over. */
export default function MatchRow({ match, showTournament = false }: { match: Match; showTournament?: boolean }) {
  const stage = stageNote(match)
  const details = [showTournament ? match.tournamentName : null, match.matchName, stage, matchDate(match.matchDateTime)]
    .filter(Boolean)
    .join(' · ')

  return (
    <Link
      to={`/matches/${match.id}`}
      className="block rounded-xl border border-line bg-surface p-3 transition hover:-translate-y-0.5 hover:border-accent hover:shadow-md"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-extrabold text-ink">
          {match.team1Name} <span className="font-normal text-muted">v</span> {match.team2Name}
        </p>
        {match.status === 'LIVE' && (
          <span className="inline-flex items-center gap-1.5 rounded-full bg-bad/15 px-2.5 py-0.5 text-xs font-extrabold tracking-widest text-bad">
            <i className="live-dot size-2 rounded-full bg-bad" />LIVE
          </span>
        )}
        {match.status === 'SCHEDULED' && <span className="rounded-full bg-tint-strong px-2.5 py-0.5 text-xs font-bold text-soft">Upcoming</span>}
        {match.status === 'CANCELLED' && <span className="rounded-full bg-tint-strong px-2.5 py-0.5 text-xs font-bold text-muted">Cancelled</span>}
      </div>
      <p className="mt-0.5 text-xs text-muted">{details}</p>
      {match.status === 'COMPLETED' && <p className="mt-1 font-bold text-deep">{match.resultSummary ?? 'Match completed'}</p>}
      {/* an abandoned match shows why, in the same place a finished match shows its result */}
      {match.status === 'CANCELLED' && match.cancelReason && (
        <p className="mt-1 text-sm font-semibold text-bad">Abandoned: {match.cancelReason}</p>
      )}
    </Link>
  )
}
