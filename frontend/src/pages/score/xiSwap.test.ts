import { describe, expect, it } from 'vitest'
import type { Delivery, Innings, Match, Player, PlayingXi } from '../../api/types'
import { additionalCandidates, playedIds, swapInXi } from './xiSwap'

const player = (id: number, role: Player['role'] = 'BATTER', bowls = false): Player =>
  ({ id, name: `P${id}`, role, battingStyle: 'RIGHT_HAND', bowlingStyle: null, canBowl: bowls })
const entry = (playerId: number, playing = true) => ({ playerId, name: `P${playerId}`, role: 'BATTER', playing })

const match = { team1Id: 1, team2Id: 2 } as Match
const xi: PlayingXi = {
  defined: true,
  team1: [entry(1), entry(2), entry(3, false)],   // 3 was replaced earlier
  team2: [entry(11), entry(12)],
}

describe('additionalCandidates', () => {
  const squad = [player(1), player(2), player(3), player(4), player(5, 'BOWLER', true)]

  it('before the match offers everyone who is not in the XI', () => {
    expect(additionalCandidates(squad, xi.team1, false, false).map((p) => p.id)).toEqual([3, 4, 5])
  })

  it('once live also excludes someone who was already replaced', () => {
    expect(additionalCandidates(squad, xi.team1, true, false).map((p) => p.id)).toEqual([4, 5])
  })

  it('can be limited to players who can bowl', () => {
    expect(additionalCandidates(squad, xi.team1, true, true).map((p) => p.id)).toEqual([5])
  })
})

describe('swapInXi', () => {
  it('replaces one player in the chosen team only', () => {
    expect(swapInXi(xi, match, 1, 2, 4)).toEqual({ team1PlayerIds: [1, 4], team2PlayerIds: [11, 12] })
    expect(swapInXi(xi, match, 2, 12, 20)).toEqual({ team1PlayerIds: [1, 2], team2PlayerIds: [11, 20] })
  })

  it('keeps the XI size and leaves non-playing rows out', () => {
    expect(swapInXi(xi, match, 1, 1, 9).team1PlayerIds).toHaveLength(2)
  })
})

describe('playedIds', () => {
  const inn = (o: object) => ({ strikerId: null, nonStrikerId: null, currentBowlerId: null, ...o }) as Innings
  const del = (o: object) => ({ strikerId: null, nonStrikerId: null, bowlerId: null, ...o }) as Delivery

  it('collects batters at both ends and bowlers from every innings', () => {
    const ids = playedIds([inn({})], [[del({ strikerId: 1, nonStrikerId: 2, bowlerId: 11 })], [del({ strikerId: 3, bowlerId: 12 })]])
    expect([...ids].sort((a, b) => a - b)).toEqual([1, 2, 3, 11, 12])
  })

  it('includes openers and the bowler of an innings that has no balls yet', () => {
    const ids = playedIds([inn({ strikerId: 5, nonStrikerId: 6, currentBowlerId: 20 })], [[]])
    expect([...ids].sort((a, b) => a - b)).toEqual([5, 6, 20])
  })

  it('does not count fielders or players who have not played', () => {
    expect(playedIds([], [[del({ strikerId: 1, bowlerId: 11, fielderId: 9 })]]).has(9)).toBe(false)
  })
})
