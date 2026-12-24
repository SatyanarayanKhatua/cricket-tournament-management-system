import { describe, expect, it } from 'vitest'
import type { Delivery, Innings } from '../../api/types'
import { axisTicks, buildSeries } from './chartData'

let n = 0
const ball = (o: Partial<Delivery> = {}): Delivery => ({
  id: ++n, deliveryNumber: n, strikerId: 1, nonStrikerId: 2, bowlerId: 9, dismissedPlayerId: null,
  strikerName: 'A', bowlerName: 'B', dismissedPlayerName: null, fielderName: null, commentary: null,
  batRuns: 0, wideRuns: 0, noBallRuns: 0, byeRuns: 0, legByeRuns: 0, penaltyRuns: 0, totalRuns: 0,
  legalDelivery: true, wicket: false, dismissalType: null, ...o,
})
const run = (r: number) => ball({ batRuns: r, totalRuns: r })
const innings = (o: Partial<Innings>): Innings => ({
  id: 1, inningsNumber: 1, battingTeamId: 10, battingTeamName: 'XYA', bowlingTeamId: 20, bowlingTeamName: 'ggg',
  totalRuns: 0, wickets: 0, legalBalls: 0, oversLimit: 10, oversCompleted: '0.0', status: 'COMPLETED', superOver: false,
  target: null, ...o,
} as Innings)

describe('buildSeries', () => {
  const first = [run(4), run(6), run(0), run(1), run(0), run(1), ball({ wideRuns: 1, totalRuns: 1, legalDelivery: false }), run(0)]
  const a = innings({ id: 1, totalRuns: 13, legalBalls: 7, oversCompleted: '1.1' })
  const b = innings({ id: 2, inningsNumber: 2, battingTeamId: 20, battingTeamName: 'ggg', totalRuns: 4, legalBalls: 2, target: 14, status: 'IN_PROGRESS' })

  it('counts boundaries, extras, dots and the run rate for each side', () => {
    const [x] = buildSeries([a], [first])
    expect(x).toMatchObject({ team: 'XYA', runs: 13, fours: 1, sixes: 1, extras: 1 })
    expect(x.runRate).toBeCloseTo(11.14, 2)
    expect(x.dotPercent).toBeCloseTo((3 * 100) / 7, 1) // 3 dot balls out of 7 legal
  })

  it('builds per-over runs, the running total and the best over', () => {
    const [x] = buildSeries([a], [first])
    expect(x.overs.map((o) => o.runs)).toEqual([12, 1])
    expect(x.cumulative).toEqual([12, 13])
    expect(x.bestOver).toEqual({ over: 1, runs: 12 })
  })

  it('returns one series per innings with different colours, in innings order', () => {
    const series = buildSeries([b, a], [[run(4)], first])
    expect(series.map((s) => s.team)).toEqual(['XYA', 'ggg'])
    expect(new Set(series.map((s) => s.color)).size).toBe(2)
    expect(series[1].target).toBe(14)
  })

  it('skips innings not started and super overs, and tags a side that batted twice', () => {
    const notStarted = innings({ id: 3, inningsNumber: 3, status: 'NOT_STARTED' })
    const superOver = innings({ id: 4, inningsNumber: 4, superOver: true })
    expect(buildSeries([a, notStarted, superOver], [first, [], []])).toHaveLength(1)
    const again = innings({ id: 5, inningsNumber: 3 })
    expect(buildSeries([a, again], [first, []]).map((s) => s.label)).toEqual(['XYA (inn 1)', 'XYA (inn 3)'])
  })

  it('copes with an innings without balls', () => {
    const [x] = buildSeries([innings({})], [[]])
    expect(x).toMatchObject({ runRate: 0, dotPercent: 0, bestOver: null, overs: [] })
  })
})

describe('axisTicks', () => {
  it('rounds the top up to a tidy step', () => {
    const { top, ticks } = axisTicks(14)
    expect(top).toBeGreaterThanOrEqual(14)
    expect(ticks[0]).toBe(0)
    expect(ticks[ticks.length - 1]).toBe(top)
  })

  it('handles zero and large totals', () => {
    expect(axisTicks(0).top).toBeGreaterThan(0)
    const big = axisTicks(168)
    expect(big.top).toBeGreaterThanOrEqual(168)
    expect(big.ticks.length).toBeLessThanOrEqual(7)
  })
})
