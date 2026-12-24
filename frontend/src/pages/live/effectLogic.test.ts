import { describe, expect, it } from 'vitest'
import type { Delivery } from '../../api/types'
import { detectEffect, effectFor } from './effectLogic'

let n = 0
const ball = (o: Partial<Delivery> = {}): Delivery => ({
  id: ++n, deliveryNumber: n, strikerId: 1, nonStrikerId: 2, bowlerId: 9, dismissedPlayerId: null,
  strikerName: 'A', bowlerName: 'B', dismissedPlayerName: null, fielderName: null, commentary: null,
  batRuns: 0, wideRuns: 0, noBallRuns: 0, byeRuns: 0, legByeRuns: 0, penaltyRuns: 0, totalRuns: 0,
  legalDelivery: true, wicket: false, dismissalType: null, ...o,
})

describe('effectFor', () => {
  it('maps wickets, fours and sixes', () => {
    expect(effectFor(ball({ wicket: true }))).toBe('WICKET')
    expect(effectFor(ball({ batRuns: 4 }))).toBe('FOUR')
    expect(effectFor(ball({ batRuns: 6 }))).toBe('SIX')
  })

  it('counts a boundary of byes or off a no ball', () => {
    expect(effectFor(ball({ byeRuns: 4 }))).toBe('FOUR')
    expect(effectFor(ball({ legByeRuns: 4 }))).toBe('FOUR')
    expect(effectFor(ball({ noBallRuns: 1, batRuns: 6 }))).toBe('SIX')
  })

  it('gives a wicket priority and ignores ordinary balls', () => {
    expect(effectFor(ball({ wicket: true, batRuns: 4 }))).toBe('WICKET')
    for (const runs of [0, 1, 2, 3, 5]) expect(effectFor(ball({ batRuns: runs }))).toBeNull()
    expect(effectFor(ball({ wideRuns: 5 }))).toBeNull()
  })
})

describe('detectEffect', () => {
  it('plays nothing the first time an innings is seen, however many fours it holds', () => {
    const list = [ball({ batRuns: 4 }), ball({ batRuns: 6 })]
    expect(detectEffect(list, undefined)).toEqual({ kind: null, seen: list[1].deliveryNumber })
  })

  it('plays the effect of a newly bowled ball', () => {
    const a = ball(), b = ball({ batRuns: 6 })
    expect(detectEffect([a, b], a.deliveryNumber)).toEqual({ kind: 'SIX', seen: b.deliveryNumber })
  })

  it('stays quiet when nothing is new', () => {
    const a = ball({ batRuns: 4 })
    expect(detectEffect([a], a.deliveryNumber).kind).toBeNull()
  })

  it('stays quiet after an undo, and remembers the lower count', () => {
    const a = ball(), b = ball({ batRuns: 4 })
    expect(detectEffect([a], b.deliveryNumber)).toEqual({ kind: null, seen: a.deliveryNumber })
  })

  it('judges only the newest ball when several arrive at once', () => {
    const a = ball(), b = ball({ batRuns: 6 }), c = ball()
    expect(detectEffect([a, b, c], a.deliveryNumber).kind).toBeNull()
  })

  it('handles an innings with no balls', () => {
    expect(detectEffect([], undefined)).toEqual({ kind: null, seen: 0 })
  })
})
