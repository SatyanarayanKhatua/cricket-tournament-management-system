import { describe, expect, it } from 'vitest'
import { TEXT, translate, type TextKey } from './text'

describe('translate', () => {
  it('fills placeholders in either language', () => {
    expect(translate('en', 'teams.needMore', { n: 4 })).toBe('4 more needed')
    expect(translate('or', 'teams.needMore', { n: 4 })).toContain('4')
  })
  it('has an English and an Odia text for every key, and the same placeholders in both', () => {
    const holes = (s: string) => (s.match(/\{\w+\}/g) ?? []).sort().join()
    for (const key of Object.keys(TEXT) as TextKey[]) {
      expect(TEXT[key].en.length, key).toBeGreaterThan(0)
      expect(TEXT[key].or.length, key).toBeGreaterThan(0)
      expect(holes(TEXT[key].or), key).toBe(holes(TEXT[key].en))
    }
  })
})
