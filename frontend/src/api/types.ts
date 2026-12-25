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
  championTeamId: number | null
  championTeamName: string | null
}

export interface Match {
  id: number
  matchName: string
  format: string
  venue: string
  matchDateTime: string
  status: 'SCHEDULED' | 'LIVE' | 'COMPLETED' | 'CANCELLED'
  tournamentId: number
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
  currentOvers: number | null
  followOnEnforced: boolean
  currentDay: number | null
  currentSession: number | null
  resultSummary: string | null
  /** Why the match was abandoned; null for any other match. */
  cancelReason: string | null
  /** True once the finished match has been closed: nothing can be undone after that. */
  resultLocked: boolean
  tossWinnerTeamId: number | null
  tossDecision: 'BAT' | 'BOWL' | null
  playerOfTheMatchId: number | null
  stage: 'LEAGUE' | 'SEMI_FINAL' | 'FINAL'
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
  canBowl: boolean
}

export interface Standing {
  position: number
  teamId: number
  teamName: string
  played: number
  won: number
  lost: number
  tied: number
  drawn: number
  noResult: number
  points: number
  netRunRate: number
}

/** A player's figures across a tournament (the top batters and bowlers lists). */
export interface PlayerStats {
  playerId: number
  name: string
  teamName: string
  matches: number
  batting: { innings: number; notOuts: number; runs: number; ballsFaced: number; fours: number; sixes: number; highScore: number; fifties: number; hundreds: number; average: number | null; strikeRate: number }
  bowling: { innings: number; legalBalls: number; overs: string; runsConceded: number; wickets: number; bestFigures: string | null; average: number | null; economy: number }
}

export interface Innings {
  id: number
  inningsNumber: number
  battingTeamId: number
  battingTeamName: string
  bowlingTeamId: number
  bowlingTeamName: string
  strikerId: number | null
  strikerName: string | null
  nonStrikerId: number | null
  nonStrikerName: string | null
  totalRuns: number
  wickets: number
  legalBalls: number
  oversLimit: number | null
  oversCompleted: string
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED'
  freeHit: boolean
  superOver: boolean
  target: number | null
  runsLeft: number | null
  ballsRemaining: number | null
  currentBowlerId: number | null
  currentBowlerName: string | null
  bowlerSelectionRequired: boolean
  /** A wicket fell and the next batter has not been chosen yet; one end is empty. */
  batterSelectionRequired: boolean
}

export interface Delivery {
  id: number
  deliveryNumber: number
  strikerId: number | null
  nonStrikerId: number | null
  bowlerId: number | null
  dismissedPlayerId: number | null
  strikerName: string | null
  bowlerName: string | null
  dismissedPlayerName: string | null
  fielderName: string | null
  commentary: string | null
  batRuns: number
  wideRuns: number
  noBallRuns: number
  byeRuns: number
  legByeRuns: number
  penaltyRuns: number
  totalRuns: number
  legalDelivery: boolean
  wicket: boolean
  dismissalType: string | null
}

export interface BatterFigures {
  batterId: number
  batterName: string
  runs: number
  ballsFaced: number
  fours: number
  sixes: number
  strikeRate: number
  out: boolean
  dismissalType: string | null
}

export interface BowlerFigures {
  bowlerId: number
  bowlerName: string
  legalBalls: number
  runsConceded: number
  wickets: number
  economy: number
}

export interface XiEntry {
  playerId: number
  name: string
  role: string
  playing: boolean
}

export interface PlayingXi {
  defined: boolean
  team1: XiEntry[]
  team2: XiEntry[]
}

/** A note the scorer posted on its own, placed after ball number `afterDeliveryNumber` of an innings. */
export interface MatchComment {
  id: number
  inningsId: number | null
  afterDeliveryNumber: number
  text: string
  createdAt: string
}
