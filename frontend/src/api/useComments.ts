import { useQuery } from '@tanstack/react-query'
import { api } from './client'
import type { MatchComment } from './types'

/** The scorer's own comments for a match. The live stream keeps this cache fresh while a match is on. */
export const useComments = (matchId: number) =>
  useQuery({ queryKey: ['comments', matchId], queryFn: () => api<MatchComment[]>(`/api/matches/${matchId}/comments`) })
