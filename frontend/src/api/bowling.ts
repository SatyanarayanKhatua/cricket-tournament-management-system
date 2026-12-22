import type { Player } from './types'

/** The server marks who bowls; the role check covers one that predates that field. */
export const canBowl = (p: Player) => p.canBowl ?? (p.role === 'BOWLER' || p.role === 'ALL_ROUNDER')

/** Fewest bowlers that can get through the innings under the match rules. */
export function bowlersNeeded(overs: number | null, maxPerBowler: number | null, noConsecutive: boolean) {
  const byLimit = overs && maxPerBowler ? Math.ceil(overs / maxPerBowler) : 1
  // With no consecutive overs, one bowler alone cannot bowl a second over.
  return Math.max(byLimit, noConsecutive && overs !== 1 ? 2 : 1)
}
