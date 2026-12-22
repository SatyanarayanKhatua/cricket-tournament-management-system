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
  playoffsEnabled: boolean
}

export interface Match {
  id: number
  matchName: string
  format: string
  venue: string
  matchDateTime: string
  status: 'SCHEDULED' | 'LIVE' | 'COMPLETED' | 'CANCELLED'
  tournamentName: string
  team1Id: number
  team1Name: string
  team2Id: number
  team2Name: string
  scheduledOvers: number | null
  maxOversPerBowler: number | null
  consecutiveOverRestriction: boolean
  superOverEnabled: boolean
  customRules: string | null
  scheduledDays: number | null
}

export interface Team {
  id: number
  name: string
  shortName: string
  homeCity: string
}

export interface Player {
  id: number
  name: string
  role: 'BATTER' | 'BOWLER' | 'ALL_ROUNDER' | 'WICKET_KEEPER'
  battingStyle: string
  bowlingStyle: string | null
}

export interface Standing {
  position: number
  teamId: number
  teamName: string
  points: number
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
