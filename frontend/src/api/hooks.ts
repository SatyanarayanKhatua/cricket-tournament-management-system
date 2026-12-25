import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query'
import { api } from './client'
import type { Team, Tournament } from './types'

export const useTournaments = () =>
  useQuery({ queryKey: ['tournaments'], queryFn: () => api<Tournament[]>('/api/tournaments') })

export const useTeams = (tournamentId?: number) =>
  useQuery({
    queryKey: ['teams', tournamentId],
    queryFn: () => api<Team[]>(`/api/tournaments/${tournamentId}/teams`),
    enabled: !!tournamentId,
  })

/** What changes with every ball. The playing XI, the squads and the bowler list do not, so they are left alone. */
const CHANGES_EVERY_BALL = ['deliveries', 'batting', 'bowling', 'partnerships', 'fow', 'comments']

/**
 * Refreshes the screen after a ball. The score and who is batting and bowling (the match and innings)
 * are waited for, because the next tap depends on them; the scorecards refresh in the background.
 * Reloading everything, as a plain invalidate would, made a click take many seconds on a hosted server.
 */
export async function refreshAfterBall(queryClient: QueryClient, matchId: number) {
  const state = Promise.all([
    queryClient.invalidateQueries({ queryKey: ['innings', matchId] }),
    queryClient.invalidateQueries({ queryKey: ['match', matchId] }),
  ])
  void queryClient.invalidateQueries({ predicate: (q) => CHANGES_EVERY_BALL.includes(String(q.queryKey[0])) })
  await state
}

/** A write request. Everything is refetched afterwards, since one change can affect many lists. */
export function useSave<T = unknown>(onDone?: (data: T) => void) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ path, method = 'POST', body }: { path: string; method?: string; body?: unknown }) =>
      api<T>(path, { method, body }),
    // A failed write may still have reached the server, so reload in that case too.
    onError: () => queryClient.invalidateQueries(),
    onSuccess: async (data) => {
      await queryClient.invalidateQueries()
      onDone?.(data)
    },
  })
}
