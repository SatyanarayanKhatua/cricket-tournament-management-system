import { describe, expect, it } from 'vitest'
import { SPLASH_MAX_MS, SPLASH_MIN_MS, splashFinished, splashProgress } from './splash'

describe('splashFinished', () => {
  it('lasts the full ten seconds, whether or not the server has answered', () => {
    expect(SPLASH_MAX_MS).toBe(10000)
    expect(splashFinished(SPLASH_MAX_MS - 1, true)).toBe(false)
    expect(splashFinished(SPLASH_MAX_MS - 1, false)).toBe(false)
    expect(splashFinished(SPLASH_MAX_MS, true)).toBe(true)
    expect(splashFinished(SPLASH_MAX_MS, false)).toBe(true)
  })
})

describe('splashProgress', () => {
  it('fills evenly and is full after ten seconds', () => {
    expect(splashProgress(0)).toBe(0)
    expect(splashProgress(SPLASH_MIN_MS / 2)).toBeCloseTo(0.5)
    expect(splashProgress(SPLASH_MIN_MS)).toBe(1)
    expect(splashProgress(SPLASH_MIN_MS * 2)).toBe(1)
  })
})
