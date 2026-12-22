export type Role = 'ADMIN' | 'SCORER'

export interface Session {
  accessToken: string
  refreshToken: string
  username: string
  role: Role
}

export interface Tournament {
  id: number
  name: string
  location: string
  format: string
  startDate: string
  endDate: string
  status: 'UPCOMING' | 'ONGOING' | 'COMPLETED'
}

export interface Match {
  id: number
  matchName: string
  status: 'SCHEDULED' | 'LIVE' | 'COMPLETED' | 'CANCELLED'
  tournamentName: string
  team1Id: number
  team1Name: string
  team2Id: number
  team2Name: string
}

export interface Innings {
  inningsNumber: number
  battingTeamId: number
  totalRuns: number
  wickets: number
  oversCompleted: string
  target: number | null
  runsLeft: number | null
  ballsRemaining: number | null
}
