import { describe, expect, it } from 'vitest'
import type { Match } from '../api/types'
import { formatNrr, groupMatches, recentResults, stageLabel, stageNote } from './results'

let n = 0
const match = (o: Partial<Match> = {}): Match => ({ id: ++n, status: 'COMPLETED', matchDateTime: '2026-12-24T10:00:00', stage: 'LEAGUE', ...o } as Match)

describe('recentResults', () => {
  it('returns only finished matches, newest first', () => {
    const a = match({ matchDateTime: '2026-12-22T10:00:00' })
    const b = match({ matchDateTime: '2026-12-24T10:00:00' })
    const live = match({ status: 'LIVE', matchDateTime: '2026-12-25T10:00:00' })
    const upcoming = match({ status: 'SCHEDULED', matchDateTime: '2026-12-26T10:00:00' })
    expect(recentResults([a, live, b, upcoming]).map((m) => m.id)).toEqual([b.id, a.id])
  })

  it('keeps only the latest few', () => {
    const many = Array.from({ length: 10 }, (_, i) => match({ matchDateTime: `2026-12-${10 + i}T10:00:00` }))
    const top = recentResults(many, 3)
    expect(top).toHaveLength(3)
    expect(top[0].id).toBe(many[9].id)
  })

  it('orders two matches at the same time by id, newest id first', () => {
    const a = match()
    const b = match()
    expect(recentResults([a, b]).map((m) => m.id)).toEqual([b.id, a.id])
  })

  it('copes with no matches', () => {
    expect(recentResults([])).toEqual([])
  })
})

describe('groupMatches', () => {
  it('sorts matches into sections: upcoming soonest first, completed newest first', () => {
    const late = match({ status: 'SCHEDULED', matchDateTime: '2026-12-30T10:00:00' })
    const soon = match({ status: 'SCHEDULED', matchDateTime: '2026-12-27T10:00:00' })
    const old = match({ matchDateTime: '2026-12-20T10:00:00' })
    const recent = match({ matchDateTime: '2026-12-23T10:00:00' })
    const live = match({ status: 'LIVE' })
    const off = match({ status: 'CANCELLED' })
    const g = groupMatches([late, old, soon, live, recent, off])
    expect(g.upcoming.map((m) => m.id)).toEqual([soon.id, late.id])
    expect(g.completed.map((m) => m.id)).toEqual([recent.id, old.id])
    expect(g.live.map((m) => m.id)).toEqual([live.id])
    expect(g.cancelled.map((m) => m.id)).toEqual([off.id])
  })

  it('returns empty sections when there is nothing', () => {
    expect(groupMatches([])).toEqual({ live: [], upcoming: [], completed: [], cancelled: [] })
  })
})

describe('labels', () => {
  it('names the knockout stages and leaves league matches unlabelled', () => {
    expect(stageLabel('SEMI_FINAL')).toBe('Semi-final')
    expect(stageLabel('FINAL')).toBe('Final')
    expect(stageLabel('LEAGUE')).toBeNull()
  })

  it('leaves the stage out when the match name already says it', () => {
    expect(stageNote({ stage: 'SEMI_FINAL', matchName: 'Semi-final 1' })).toBeNull()
    expect(stageNote({ stage: 'FINAL', matchName: 'The Final' })).toBeNull()
    expect(stageNote({ stage: 'SEMI_FINAL', matchName: 'Match 7' })).toBe('Semi-final')
    expect(stageNote({ stage: 'LEAGUE', matchName: 'Match 1' })).toBeNull()
  })

  it('writes net run rate with a sign', () => {
    expect(formatNrr(0.5321)).toBe('+0.532')
    expect(formatNrr(-1.2)).toBe('-1.200')
    expect(formatNrr(0)).toBe('0.000')
  })
})
