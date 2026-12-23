import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { API_URL } from './client'
import type { Innings, Match, MatchComment } from './types'

interface LivePayload {
  match: Match
  innings: Innings[]
  /** Missing when the server is older than this app. */
  comments?: MatchComment[]
}

/**
 * Subscribes to the server-sent event stream of a match and pushes every update into the
 * query cache, so the page re-renders without polling. EventSource reconnects by itself
 * after a dropped connection or the server's 30-minute stream timeout.
 * Returns whether the stream is currently connected.
 */
export function useLiveMatch(matchId: number, enabled: boolean) {
  const queryClient = useQueryClient()
  const [connected, setConnected] = useState(false)

  useEffect(() => {
    if (!enabled || !Number.isFinite(matchId)) return
    const source = new EventSource(`${API_URL}/api/matches/${matchId}/live`)

    const apply = (event: MessageEvent<string>) => {
      const { match, innings, comments } = JSON.parse(event.data) as LivePayload
      queryClient.setQueryData(['match', matchId], match)
      queryClient.setQueryData(['innings', matchId], innings)
      if (comments) queryClient.setQueryData(['comments', matchId], comments)
      // Per-innings tables (scorecards, fall of wickets, ...) are cheap to refetch on each ball.
      const ids = new Set(innings.map((i) => i.id))
      queryClient.invalidateQueries({
        predicate: ({ queryKey }) => typeof queryKey[1] === 'number' && ids.has(queryKey[1]) &&
          ['deliveries', 'batting', 'bowling', 'fow', 'partnerships'].includes(String(queryKey[0])),
      })
    }

    source.onopen = () => setConnected(true)
    source.onerror = () => setConnected(false)
    source.addEventListener('snapshot', (e) => apply(e as MessageEvent<string>))
    source.addEventListener('update', (e) => apply(e as MessageEvent<string>))
    return () => {
      source.close()
      setConnected(false)
    }
  }, [matchId, enabled, queryClient])

  return connected
}
