import type { Match } from '../api/types'

const time = (m: Match) => new Date(m.matchDateTime).getTime()

/** Newest first; the id breaks ties so two matches at the same time keep a stable order. */
export const newestFirst = (a: Match, b: Match) => time(b) - time(a) || b.id - a.id
export const soonestFirst = (a: Match, b: Match) => time(a) - time(b) || a.id - b.id

/** The latest finished matches, newest first. */
export function recentResults(matches: Match[], limit = 6): Match[] {
  return matches.filter((m) => m.status === 'COMPLETED').sort(newestFirst).slice(0, limit)
}

export interface MatchGroups {
  live: Match[]
  upcoming: Match[]
  completed: Match[]
  cancelled: Match[]
}

/** Sorts a tournament's matches into the sections shown on its page. */
export function groupMatches(matches: Match[]): MatchGroups {
  const of = (status: Match['status']) => matches.filter((m) => m.status === status)
  return {
    live: of('LIVE').sort(newestFirst),
    upcoming: of('SCHEDULED').sort(soonestFirst),
    completed: of('COMPLETED').sort(newestFirst),
    cancelled: of('CANCELLED').sort(newestFirst),
  }
}

export const stageLabel = (stage: Match['stage']) =>
  stage === 'SEMI_FINAL' ? 'Semi-final' : stage === 'FINAL' ? 'Final' : null

/** The stage label, left out when the match name already says it ("Semi-final 1"). */
export function stageNote(match: Pick<Match, 'stage' | 'matchName'>): string | null {
  const label = stageLabel(match.stage)
  if (!label) return null
  const plain = (s: string) => s.toLowerCase().replace(/[\s-]/g, '')
  return plain(match.matchName).includes(plain(label)) ? null : label
}

/** Net run rate with an explicit sign, as in points tables: +0.532, -1.204. */
export const formatNrr = (nrr: number) => `${nrr > 0 ? '+' : ''}${nrr.toFixed(3)}`

export const matchDate = (iso: string) =>
  new Date(iso).toLocaleString('en-GB', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })
