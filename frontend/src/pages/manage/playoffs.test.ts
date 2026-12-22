import { describe, expect, it } from 'vitest'
import { hasRepeatedTeam, suggestedPairs } from './playoffs'

const table = (n: number) => Array.from({ length: n }, (_, i) => ({ position: i + 1, teamId: 10 + i, teamName: `T${i}`, points: 0 }))

describe('playoff pairs', () => {
  it('recommends 1st v 4th and 2nd v 3rd', () => {
    expect(suggestedPairs(table(5))).toEqual([{ team1Id: 10, team2Id: 13 }, { team1Id: 11, team2Id: 12 }])
  })
  it('goes straight to a final with fewer than four teams', () => {
    expect(suggestedPairs(table(3))).toEqual([{ team1Id: 10, team2Id: 11 }])
    expect(suggestedPairs(table(1))).toEqual([])
  })
  it('spots a team chosen twice', () => {
    expect(hasRepeatedTeam([{ team1Id: 1, team2Id: 2 }, { team1Id: 2, team2Id: 3 }])).toBe(true)
    expect(hasRepeatedTeam(suggestedPairs(table(4)))).toBe(false)
  })
})
