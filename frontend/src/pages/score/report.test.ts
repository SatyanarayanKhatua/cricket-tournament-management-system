import { describe, expect, it } from 'vitest'
import type { BatterFigures, Delivery, Player } from '../../api/types'
import { didNotBat, dismissalText, extrasLine, extrasOf, runRateText } from './report'

const batter = (id: number, out = true): BatterFigures => ({
  batterId: id, batterName: `P${id}`, runs: 0, ballsFaced: 0, fours: 0, sixes: 0, strikeRate: 0, out, dismissalType: null,
})
const ball = (o: Partial<Delivery>): Delivery => ({
  id: 1, deliveryNumber: 1, strikerId: 1, nonStrikerId: 2, bowlerId: 9, dismissedPlayerId: null, strikerName: null,
  bowlerName: 'Jones', dismissedPlayerName: null, fielderName: null, commentary: null, batRuns: 0, wideRuns: 0,
  noBallRuns: 0, byeRuns: 0, legByeRuns: 0, penaltyRuns: 0, totalRuns: 0, legalDelivery: true, wicket: false,
  dismissalType: null, ...o,
})
const out = (type: string, fielder: string | null = null) =>
  ball({ wicket: true, dismissedPlayerId: 1, dismissalType: type, fielderName: fielder })

describe('dismissalText', () => {
  it('is not out for a batter still in', () => expect(dismissalText(batter(1, false), [])).toBe('not out'))
  it('writes the usual scorebook forms', () => {
    expect(dismissalText(batter(1), [out('BOWLED')])).toBe('b Jones')
    expect(dismissalText(batter(1), [out('LBW')])).toBe('lbw b Jones')
    expect(dismissalText(batter(1), [out('CAUGHT', 'Smith')])).toBe('c Smith b Jones')
    expect(dismissalText(batter(1), [out('CAUGHT', 'Jones')])).toBe('c & b Jones')
    expect(dismissalText(batter(1), [out('STUMPED', 'Rao')])).toBe('st Rao b Jones')
    expect(dismissalText(batter(1), [out('RUN_OUT', 'Rao')])).toBe('run out (Rao)')
    expect(dismissalText(batter(1), [out('RUN_OUT')])).toBe('run out')
    expect(dismissalText(batter(1), [out('HIT_WICKET')])).toBe('hit wicket b Jones')
    expect(dismissalText(batter(1), [out('RETIRED_OUT')])).toBe('retired out')
  })
})

describe('extras', () => {
  const ds = [ball({ wideRuns: 2 }), ball({ noBallRuns: 1 }), ball({ byeRuns: 1 }), ball({ legByeRuns: 3 }), ball({ penaltyRuns: 5 })]
  it('adds each kind up', () => {
    expect(extrasOf(ds)).toEqual({ byes: 1, legByes: 3, wides: 2, noBalls: 1, penalty: 5, total: 12 })
  })
  it('lists only what happened', () => {
    expect(extrasLine(extrasOf(ds))).toBe('12 (b 1, lb 3, w 2, nb 1, pen 5)')
    expect(extrasLine(extrasOf([ball({})]))).toBe('0')
  })
})

describe('did not bat and run rate', () => {
  const players = [1, 2, 3].map((id) => ({ id, name: `P${id}` }) as Player)
  it('names those who never batted', () => expect(didNotBat(players, [batter(1), batter(2)])).toEqual(['P3']))
  it('gives the run rate, and zero before a ball', () => {
    expect(runRateText(30, 12)).toBe('15.00')
    expect(runRateText(0, 0)).toBe('0.00')
  })
})
