import type { Delivery, Innings } from '../../api/types'
import { buildFeed, overSummaries } from './ballFeed'

/** One innings drawn on the charts and shown in the comparison table. */
export interface Series {
  id: number
  team: string
  /** Same as the team name, plus the innings number when a side batted more than once. */
  label: string
  color: string
  runs: number
  wickets: number
  legalBalls: number
  oversText: string
  overs: { over: number; runs: number; wickets: number }[]
  /** Running total after each over. */
  cumulative: number[]
  runRate: number
  fours: number
  sixes: number
  extras: number
  dotPercent: number
  bestOver: { over: number; runs: number } | null
  target: number | null
}

export const SERIES_COLORS = ['#2f9e44', '#1c7ed6', '#f59f00', '#7048e8']

const count = (list: Delivery[], test: (d: Delivery) => boolean) => list.filter(test).length

/** Everything the comparison needs from one innings and its deliveries. */
export function buildSeries(innings: Innings[], deliveries: Delivery[][]): Series[] {
  const played = innings
    .map((i, index) => ({ i, list: deliveries[index] ?? [] }))
    .filter(({ i }) => i.status !== 'NOT_STARTED' && !i.superOver)
    .sort((a, b) => a.i.inningsNumber - b.i.inningsNumber)

  return played.map(({ i, list }, n) => {
    const overs = overSummaries(buildFeed(list))
    const legal = list.filter((d) => d.legalDelivery)
    const sameTeam = played.filter((p) => p.i.battingTeamId === i.battingTeamId).length > 1
    const best = overs.reduce<{ over: number; runs: number } | null>(
      (top, o) => (!top || o.runs > top.runs ? { over: o.over + 1, runs: o.runs } : top),
      null,
    )
    return {
      id: i.id,
      team: i.battingTeamName,
      label: sameTeam ? `${i.battingTeamName} (inn ${i.inningsNumber})` : i.battingTeamName,
      color: SERIES_COLORS[n % SERIES_COLORS.length],
      runs: i.totalRuns,
      wickets: i.wickets,
      legalBalls: i.legalBalls,
      oversText: i.oversCompleted,
      overs,
      cumulative: overs.map((_, k) => overs.slice(0, k + 1).reduce((sum, o) => sum + o.runs, 0)),
      runRate: i.legalBalls > 0 ? (i.totalRuns * 6) / i.legalBalls : 0,
      fours: count(list, (d) => d.batRuns === 4),
      sixes: count(list, (d) => d.batRuns === 6),
      extras: list.reduce((sum, d) => sum + d.wideRuns + d.noBallRuns + d.byeRuns + d.legByeRuns + d.penaltyRuns, 0),
      dotPercent: legal.length ? (count(legal, (d) => d.totalRuns === 0) * 100) / legal.length : 0,
      bestOver: best,
      target: i.target,
    }
  })
}

/** A "nice" top for the vertical axis and the gridline values up to it. */
export function axisTicks(max: number): { top: number; ticks: number[] } {
  const rough = Math.max(max, 1) / 4
  const magnitude = 10 ** Math.floor(Math.log10(rough))
  const step = [1, 2, 5, 10].map((m) => m * magnitude).find((s) => s >= rough) ?? magnitude * 10
  const top = Math.ceil(Math.max(max, 1) / step) * step
  return { top, ticks: Array.from({ length: top / step + 1 }, (_, k) => k * step) }
}
