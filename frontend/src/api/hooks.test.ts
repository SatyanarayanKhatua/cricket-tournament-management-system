import { QueryClient } from '@tanstack/react-query'
import { describe, expect, it } from 'vitest'
import { refreshAfterBall } from './hooks'

/** A client holding one cached answer for each kind of data the scoring screen uses. */
async function cachedClient() {
  const qc = new QueryClient()
  const keys = [
    ['match', 1], ['innings', 1], ['deliveries', 10], ['batting', 10], ['bowling', 10], ['partnerships', 10],
    ['xi', 1], ['players', 5], ['players', 6], ['eligible', 10], ['tournaments'],
  ]
  for (const key of keys) await qc.fetchQuery({ queryKey: key, queryFn: () => 'data' })
  return qc
}
const stale = (qc: QueryClient, key: unknown[]) => qc.getQueryState(key)?.isInvalidated

describe('refreshAfterBall', () => {
  it('refreshes what a ball changes', async () => {
    const qc = await cachedClient()
    await refreshAfterBall(qc, 1)
    for (const key of [['match', 1], ['innings', 1], ['deliveries', 10], ['batting', 10], ['bowling', 10], ['partnerships', 10]]) {
      expect(stale(qc, key)).toBe(true)
    }
  })

  it('leaves the playing XI, the squads and the bowler list alone', async () => {
    const qc = await cachedClient()
    await refreshAfterBall(qc, 1)
    for (const key of [['xi', 1], ['players', 5], ['players', 6], ['eligible', 10], ['tournaments']]) {
      expect(stale(qc, key)).toBe(false)
    }
  })

  it('does not touch another match', async () => {
    const qc = await cachedClient()
    await qc.fetchQuery({ queryKey: ['innings', 2], queryFn: () => 'other' })
    await refreshAfterBall(qc, 1)
    expect(stale(qc, ['innings', 2])).toBe(false)
  })
})
