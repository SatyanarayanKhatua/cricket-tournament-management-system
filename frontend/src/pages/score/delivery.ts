/** Turns what the scorer tapped into the request the backend expects. */

export interface Extras {
  wide: boolean
  noBall: boolean
  bye: boolean
  legBye: boolean
  penalty: boolean
}

export const noExtras: Extras = { wide: false, noBall: false, bye: false, legBye: false, penalty: false }

/** A wide cannot be combined with another extra; byes and leg byes exclude each other. */
export function toggleExtra(extras: Extras, key: keyof Extras): Extras {
  const next = { ...extras, [key]: !extras[key] }
  if (key === 'penalty' || !next[key]) return next
  if (key === 'wide') return { ...next, noBall: false, bye: false, legBye: false }
  next.wide = false
  if (key === 'bye') next.legBye = false
  if (key === 'legBye') next.bye = false
  return next
}

/** `runs` is what the batters ran (or hit); the one-run wide and no-ball penalties are added here. */
export function runFields(extras: Extras, runs: number) {
  const byes = extras.bye || extras.legBye
  return {
    batRuns: extras.wide || byes ? 0 : runs,
    wideRuns: extras.wide ? runs + 1 : 0,
    noBallRuns: extras.noBall ? 1 : 0,
    byeRuns: extras.bye ? runs : 0,
    legByeRuns: extras.legBye ? runs : 0,
    penaltyRuns: extras.penalty ? 5 : 0,
  }
}

export interface WicketDetails {
  runs: number
  fields: Record<string, unknown>
}

/** The request for a ball on which a wicket fell. */
export const wicketBody = (extras: Extras, wicket: WicketDetails) => ({ ...runFields(extras, wicket.runs), ...wicket.fields })

export const DISMISSALS = {
  BOWLED: 'Bowled',
  CAUGHT: 'Caught',
  LBW: 'LBW',
  RUN_OUT: 'Run out',
  STUMPED: 'Stumped',
  HIT_WICKET: 'Hit wicket',
  OBSTRUCTING_THE_FIELD: 'Obstructing',
  HIT_THE_BALL_TWICE: 'Hit twice',
}
export type Dismissal = keyof typeof DISMISSALS

const STRIKER_ONLY: Dismissal[] = ['BOWLED', 'CAUGHT', 'LBW', 'STUMPED', 'HIT_WICKET', 'HIT_THE_BALL_TWICE']
const NEEDS_FIELDER: Dismissal[] = ['CAUGHT', 'RUN_OUT', 'STUMPED', 'OBSTRUCTING_THE_FIELD']

export const strikerOnly = (d: Dismissal) => STRIKER_ONLY.includes(d)
export const needsFielder = (d: Dismissal) => NEEDS_FIELDER.includes(d)

export function allowedDismissals(extras: Extras, freeHit: boolean): Dismissal[] {
  if (extras.bye || extras.legBye) return ['RUN_OUT']
  if (extras.noBall || freeHit) return ['RUN_OUT', 'OBSTRUCTING_THE_FIELD', 'HIT_THE_BALL_TWICE']
  if (extras.wide) return ['RUN_OUT', 'STUMPED', 'HIT_WICKET']
  return Object.keys(DISMISSALS) as Dismissal[]
}

/**
 * The backend wants to know whether the batters had crossed. That follows from
 * who is out, at which end, and how many runs were completed, so it is not asked.
 */
export function crossedForRunOut(runs: number, end: 'STRIKER_END' | 'NON_STRIKER_END', strikerIsOut: boolean) {
  const strikerAtStrikerEnd = runs % 2 === 0
  const strikerWasAtThatEnd = (end === 'STRIKER_END') === strikerAtStrikerEnd
  return strikerIsOut !== strikerWasAtThatEnd
}

/** Short label for one ball in the "this over" strip. */
export function ballLabel(d: {
  wicket: boolean; wideRuns: number; noBallRuns: number; byeRuns: number; legByeRuns: number; totalRuns: number
}) {
  const extra = d.wideRuns ? 'wd' : d.noBallRuns ? 'nb' : d.byeRuns ? 'b' : d.legByeRuns ? 'lb' : ''
  if (d.wicket) return d.totalRuns ? `W+${d.totalRuns}` : 'W'
  if (!extra) return d.totalRuns ? String(d.totalRuns) : '•'
  return `${d.totalRuns}${extra}`
}

/** Deliveries of the current over, or of the one just finished while the next bowler is chosen. */
export function lastOver<T extends { legalDelivery: boolean }>(deliveries: T[], overJustEnded: boolean): T[] {
  let over: T[] = []
  let previous: T[] = []
  let legal = 0
  for (const d of deliveries) {
    over.push(d)
    if (d.legalDelivery && ++legal % 6 === 0) {
      previous = over
      over = []
    }
  }
  return overJustEnded && !over.length ? previous : over
}
