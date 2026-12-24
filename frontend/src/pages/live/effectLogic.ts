import { useQuery } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { api } from '../../api/client'
import type { Delivery } from '../../api/types'

export type EffectKind = 'FOUR' | 'SIX' | 'WICKET'

/** The effect a ball deserves, if any: a wicket, or a boundary (off the bat or byes). */
export function effectFor(d: Delivery): EffectKind | null {
  if (d.wicket) return 'WICKET'
  const runs = Math.max(d.batRuns, d.byeRuns, d.legByeRuns)
  if (runs >= 6) return 'SIX'
  if (runs === 4) return 'FOUR'
  return null
}

/**
 * Compares the deliveries now with the last ball already seen. The first look at an innings,
 * an undo, or a refetch with nothing new never plays an effect; only a newer ball can.
 */
export function detectEffect(deliveries: Delivery[], seen: number | undefined): { kind: EffectKind | null; seen: number } {
  let newest: Delivery | undefined
  for (const d of deliveries) if (!newest || d.deliveryNumber > newest.deliveryNumber) newest = d
  const max = newest?.deliveryNumber ?? 0
  if (seen === undefined || !newest || max <= seen) return { kind: null, seen: max }
  return { kind: effectFor(newest), seen: max }
}

/**
 * Watches the live innings and returns the effect to show for a freshly bowled ball. It reads the
 * same deliveries query the rest of the match page uses, which the live stream keeps fresh.
 */
export function useBallEffect(inningsId: number | undefined, enabled: boolean) {
  const [effect, setEffect] = useState<{ kind: EffectKind; key: number } | null>(null)
  const seen = useRef(new Map<number, number>())
  const counter = useRef(0)

  const deliveries = useQuery({
    queryKey: ['deliveries', inningsId],
    queryFn: () => api<Delivery[]>(`/api/innings/${inningsId}/deliveries`),
    enabled: enabled && inningsId != null,
  })

  useEffect(() => {
    if (inningsId == null || !deliveries.data) return
    const result = detectEffect(deliveries.data, seen.current.get(inningsId))
    seen.current.set(inningsId, result.seen)
    if (result.kind) setEffect({ kind: result.kind, key: ++counter.current })
  }, [deliveries.data, inningsId])

  // The overlay removes itself once the animation is over.
  useEffect(() => {
    if (!effect) return
    const timer = setTimeout(() => setEffect(null), 2800)
    return () => clearTimeout(timer)
  }, [effect])

  return effect
}
