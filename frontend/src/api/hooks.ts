import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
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
