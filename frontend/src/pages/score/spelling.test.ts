import { describe, expect, it } from 'vitest'
import { autoCorrect } from './spelling'

describe('autoCorrect', () => {
  it('fixes known cricket misspellings', () => {
    expect(autoCorrect('cought at slps, big wiket')).toBe('Caught at slips, big wicket')
  })

  it('keeps the original capitalisation of the word', () => {
    expect(autoCorrect('Wiket! WIKET')).toBe('Wicket! WICKET')
  })

  it('leaves names and unknown words alone', () => {
    expect(autoCorrect('Kohli drives Zampa beautifully')).toBe('Kohli drives Zampa beautifully')
  })

  it('tidies spaces and punctuation and capitalises the first letter', () => {
    expect(autoCorrect('  great   shot , well played ')).toBe('Great shot, well played')
  })

  it('handles empty text', () => {
    expect(autoCorrect('   ')).toBe('')
  })

  it('does not change correct words', () => {
    expect(autoCorrect('Bowled him with a yorker')).toBe('Bowled him with a yorker')
  })
})
