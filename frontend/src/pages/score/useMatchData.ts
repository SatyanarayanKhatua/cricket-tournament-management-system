import { useQuery } from '@tanstack/react-query'
import { api } from '../../api/client'
import type { BatterFigures, BowlerFigures, Delivery, Innings, Match, Player, PlayingXi } from '../../api/types'

export function useMatch(matchId: number) {
  const match = useQuery({ queryKey: ['match', matchId], queryFn: () => api<Match>(`/api/matches/${matchId}`) })
  const innings = useQuery({ queryKey: ['innings', matchId], queryFn: () => api<Innings[]>(`/api/matches/${matchId}/innings`) })
  const xi = useQuery({ queryKey: ['xi', matchId], queryFn: () => api<PlayingXi>(`/api/matches/${matchId}/playing-xi`) })
  return { match, innings, xi }
}

export interface Side {
  id: number
  name: string
  squad: Player[]
  /** The playing XI, or the whole squad when no XI was named. */
  players: Player[]
}

export function useSides(match: Match, xi: PlayingXi) {
  const squad = (teamId: number) => ({
    queryKey: ['players', teamId],
    queryFn: () => api<Player[]>(`/api/teams/${teamId}/players`),
  })
  const first = useQuery(squad(match.team1Id))
  const second = useQuery(squad(match.team2Id))

  const side = (id: number, name: string, players: Player[], entries: PlayingXi['team1']): Side => ({
    id,
    name,
    squad: players,
    players: xi.defined ? players.filter((p) => entries.some((e) => e.playerId === p.id && e.playing)) : players,
  })
  const sides = first.data && second.data
    ? [side(match.team1Id, match.team1Name, first.data, xi.team1), side(match.team2Id, match.team2Name, second.data, xi.team2)] as const
    : undefined
  return { sides, error: first.error ?? second.error }
}

export function useInningsDetail(inningsId: number) {
  const base = `/api/innings/${inningsId}`
  const deliveries = useQuery({ queryKey: ['deliveries', inningsId], queryFn: () => api<Delivery[]>(`${base}/deliveries`) })
  const batting = useQuery({ queryKey: ['batting', inningsId], queryFn: () => api<BatterFigures[]>(`${base}/scorecard/batting`) })
  const bowling = useQuery({ queryKey: ['bowling', inningsId], queryFn: () => api<BowlerFigures[]>(`${base}/scorecard/bowling`) })
  return { deliveries, batting, bowling }
}

export const overs = (legalBalls: number) => `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`
