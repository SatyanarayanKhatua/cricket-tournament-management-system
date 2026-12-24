import type { Standing } from '../../api/types'

export interface Pair {
  team1Id: number
  team2Id: number
}

/** The system's recommendation, the same seeding the backend uses: 1st v 4th and 2nd v 3rd. */
export function suggestedPairs(table: Pick<Standing, 'position' | 'teamId'>[]): Pair[] {
  const pair = (a: number, b: number) => ({ team1Id: table[a].teamId, team2Id: table[b].teamId })
  if (table.length >= 4) return [pair(0, 3), pair(1, 2)]
  return table.length >= 2 ? [pair(0, 1)] : []
}

export const hasRepeatedTeam = (pairs: Pair[]) => {
  const ids = pairs.flatMap((p) => [p.team1Id, p.team2Id])
  return new Set(ids).size !== ids.length
}
