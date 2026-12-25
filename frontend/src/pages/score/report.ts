import type { BatterFigures, Delivery, Player } from '../../api/types'

const pretty = (s: string) => s.toLowerCase().replaceAll('_', ' ')

/** How a batter was out, written as on a paper scorecard: "c Smith b Jones", "lbw b Khan", "run out (Rao)". */
export function dismissalText(batter: BatterFigures, deliveries: Delivery[]): string {
  if (!batter.out) return 'not out'
  const d = [...deliveries].reverse().find((x) => x.dismissedPlayerId === batter.batterId && x.dismissalType)
  const type = d?.dismissalType ?? batter.dismissalType
  const bowler = d?.bowlerName
  const fielder = d?.fielderName
  const by = bowler ? ` b ${bowler}` : ''

  switch (type) {
    case 'BOWLED': return bowler ? `b ${bowler}` : 'bowled'
    case 'CAUGHT':
      if (!fielder) return `caught${by}`
      return fielder === bowler ? `c & b ${bowler}` : `c ${fielder}${by}`
    case 'LBW': return `lbw${by}`
    case 'STUMPED': return `st ${fielder ?? ''}${by}`.replace('st  b', 'st b')
    case 'RUN_OUT': return fielder ? `run out (${fielder})` : 'run out'
    case 'HIT_WICKET': return `hit wicket${by}`
    case 'OBSTRUCTING_THE_FIELD': return 'obstructing the field'
    case 'HIT_THE_BALL_TWICE': return 'hit the ball twice'
    case 'RETIRED_HURT': return 'retired hurt'
    case 'RETIRED_OUT': return 'retired out'
    default: return type ? pretty(type) : 'out'
  }
}

export interface ExtrasBreakdown {
  byes: number
  legByes: number
  wides: number
  noBalls: number
  penalty: number
  total: number
}

export function extrasOf(deliveries: Delivery[]): ExtrasBreakdown {
  const sum = (pick: (d: Delivery) => number) => deliveries.reduce((n, d) => n + pick(d), 0)
  const e = {
    byes: sum((d) => d.byeRuns),
    legByes: sum((d) => d.legByeRuns),
    wides: sum((d) => d.wideRuns),
    noBalls: sum((d) => d.noBallRuns),
    penalty: sum((d) => d.penaltyRuns),
  }
  return { ...e, total: e.byes + e.legByes + e.wides + e.noBalls + e.penalty }
}

/** "8 (b 1, lb 2, w 4, nb 1)": only the kinds that happened. */
export function extrasLine(e: ExtrasBreakdown): string {
  const parts = [['b', e.byes], ['lb', e.legByes], ['w', e.wides], ['nb', e.noBalls], ['pen', e.penalty]]
    .filter(([, n]) => (n as number) > 0)
    .map(([k, n]) => `${k} ${n}`)
  return parts.length ? `${e.total} (${parts.join(', ')})` : String(e.total)
}

/** Squad members of the batting side who never came in to bat. */
export function didNotBat(players: Player[], batting: BatterFigures[]): string[] {
  const batted = new Set(batting.map((b) => b.batterId))
  return players.filter((p) => !batted.has(p.id)).map((p) => p.name)
}

export const runRateText = (runs: number, legalBalls: number) =>
  legalBalls > 0 ? ((runs * 6) / legalBalls).toFixed(2) : '0.00'
