import { describe, expect, it } from 'vitest'
import { allowedDismissals, crossedForRunOut, lastOver, noExtras, runFields, toggleExtra } from './delivery'

describe('runFields', () => {
  it('adds the one-run penalty to a wide', () => {
    expect(runFields({ ...noExtras, wide: true }, 2)).toMatchObject({ wideRuns: 3, batRuns: 0 })
  })
  it('keeps bat runs on a no ball', () => {
    expect(runFields({ ...noExtras, noBall: true }, 4)).toMatchObject({ noBallRuns: 1, batRuns: 4 })
  })
  it('records byes off a no ball as byes', () => {
    expect(runFields({ ...noExtras, noBall: true, bye: true }, 2)).toMatchObject({ noBallRuns: 1, byeRuns: 2, batRuns: 0 })
  })
})

describe('toggleExtra', () => {
  it('never allows a wide with another extra, or byes with leg byes', () => {
    const nb = toggleExtra(noExtras, 'noBall')
    expect(toggleExtra(nb, 'wide')).toMatchObject({ wide: true, noBall: false })
    expect(toggleExtra(toggleExtra(nb, 'bye'), 'legBye')).toMatchObject({ noBall: true, bye: false, legBye: true })
  })
})

describe('allowedDismissals', () => {
  it('follows the extra and free-hit rules', () => {
    expect(allowedDismissals({ ...noExtras, wide: true }, false)).toEqual(['RUN_OUT', 'STUMPED', 'HIT_WICKET'])
    expect(allowedDismissals(noExtras, true)).not.toContain('BOWLED')
    expect(allowedDismissals({ ...noExtras, legBye: true }, false)).toEqual(['RUN_OUT'])
  })
})

describe('crossedForRunOut', () => {
  // Mirrors the backend: the batter it expects to be out must be the one chosen.
  const backendExpectsStriker = (runs: number, end: string, crossed: boolean) => {
    const atStrikerEnd = runs % 2 === 0
    return end === 'STRIKER_END' ? (crossed ? !atStrikerEnd : atStrikerEnd) : (crossed ? atStrikerEnd : !atStrikerEnd)
  }
  it('always produces a combination the backend accepts', () => {
    for (const runs of [0, 1, 2, 3]) {
      for (const end of ['STRIKER_END', 'NON_STRIKER_END'] as const) {
        for (const strikerOut of [true, false]) {
          expect(backendExpectsStriker(runs, end, crossedForRunOut(runs, end, strikerOut))).toBe(strikerOut)
        }
      }
    }
  })
})

describe('lastOver', () => {
  const legal = { legalDelivery: true }
  const wide = { legalDelivery: false }
  it('counts only legal balls towards the over', () => {
    expect(lastOver([legal, legal, legal, wide, legal, legal, legal, wide, legal], false)).toEqual([wide, legal])
    expect(lastOver([legal, legal, legal, legal, legal, legal], true)).toHaveLength(6)
    expect(lastOver([legal, legal, legal, legal, legal, legal], false)).toHaveLength(0)
  })
})
