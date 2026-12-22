import { describe, expect, it } from 'vitest'
import { bowlersNeeded } from './bowling'

describe('bowlersNeeded', () => {
  it('follows the per-bowler limit', () => {
    expect(bowlersNeeded(15, 4, true)).toBe(4)
    expect(bowlersNeeded(20, 4, true)).toBe(5)
  })
  it('needs two when a bowler cannot bowl consecutive overs', () => {
    expect(bowlersNeeded(null, null, true)).toBe(2)
    expect(bowlersNeeded(1, 1, true)).toBe(1)
    expect(bowlersNeeded(5, null, false)).toBe(1)
  })
})
