import type { Delivery, Innings, MatchComment } from '../../api/types'

/** The innings being played now, or the last one when the match is over. */
export const currentInnings = (innings: Innings[]) =>
  [...innings].filter((i) => i.status !== 'NOT_STARTED').sort((a, b) => b.inningsNumber - a.inningsNumber)[0]

/** One ball as shown to viewers: its over.ball label, a short chip symbol and commentary text. */
export interface FeedBall {
  id: number
  deliveryNumber: number
  /** Zero-based over the ball belongs to. A wide after the sixth legal ball belongs to the next over. */
  over: number
  /** Cricket-style label such as 12.3 (twelve overs done, third ball of the next). */
  label: string
  symbol: string
  tone: 'dot' | 'run' | 'boundary' | 'six' | 'wicket' | 'extra'
  text: string
  /** A second line for milestones (fifty, hundred, hat-trick) and for the end of an over. */
  note: string | null
  /** Set on the last ball of an over. It happens after that ball, so lists newest-first show it above the ball. */
  overNote: string | null
  runs: number
  wicket: boolean
}

const dismissalText = (d: Delivery) => {
  const fielder = d.fielderName
  switch (d.dismissalType) {
    case 'BOWLED': return 'bowled'
    case 'CAUGHT': return fielder && fielder === d.bowlerName ? 'caught and bowled' : `caught by ${fielder ?? 'the fielder'}`
    case 'LBW': return 'leg before wicket'
    case 'STUMPED': return `stumped by ${fielder ?? 'the keeper'}`
    case 'RUN_OUT': return `run out${fielder ? ` (${fielder})` : ''}`
    case 'HIT_WICKET': return 'hit wicket'
    case 'OBSTRUCTING_THE_FIELD': return 'out, obstructing the field'
    case 'HIT_THE_BALL_TWICE': return 'out, hit the ball twice'
    default: return 'out'
  }
}

// Several wordings per outcome keep a long feed from reading like a script. The wording is
// picked from the delivery id, so a given ball always reads the same way after a refresh.
const DOT = ['no run', 'dot ball', 'defended, no run', 'no run, good ball']
const SINGLE = ['1 run', 'a single taken', 'they pick up a single']
const DOUBLE = ['2 runs', 'two runs taken', 'they come back for the second']
const TRIPLE = ['3 runs', 'three runs taken']
const FOUR = ['FOUR', 'FOUR! Raced away to the boundary', 'FOUR, that is a boundary']
const SIX = ['SIX!', 'SIX! Cleared the boundary', 'SIX! Maximum']

const pick = <T,>(options: T[], seed: number) => options[Math.abs(seed) % options.length]
const plural = (n: number) => `${n} run${n === 1 ? '' : 's'}`

function describe(d: Delivery): Pick<FeedBall, 'symbol' | 'tone' | 'text'> {
  const lead = `${d.bowlerName ?? 'Bowler'} to ${d.strikerName ?? 'Batter'}`

  let outcome: string
  let symbol: string
  let tone: FeedBall['tone']

  if (d.wideRuns > 0) {
    // The wide itself is one run; anything above that was run or hit.
    symbol = d.wideRuns > 1 ? `${d.wideRuns}Wd` : 'Wd'
    tone = 'extra'
    outcome = `wide, ${plural(d.wideRuns)}`
  } else if (d.noBallRuns > 0) {
    symbol = d.batRuns > 0 ? `${d.batRuns}Nb` : 'Nb'
    tone = d.batRuns >= 6 ? 'six' : d.batRuns >= 4 ? 'boundary' : 'extra'
    outcome = d.batRuns > 0 ? `no ball, ${plural(d.batRuns)} off the bat, free hit next` : 'no ball, free hit next'
  } else if (d.byeRuns > 0) {
    symbol = `${d.byeRuns}B`
    tone = 'extra'
    outcome = `${plural(d.byeRuns)} (bye)`
  } else if (d.legByeRuns > 0) {
    symbol = `${d.legByeRuns}Lb`
    tone = 'extra'
    outcome = `${plural(d.legByeRuns)} (leg bye)`
  } else if (d.batRuns === 0) {
    symbol = '•'
    tone = 'dot'
    outcome = pick(DOT, d.id)
  } else {
    symbol = String(d.batRuns)
    tone = d.batRuns >= 6 ? 'six' : d.batRuns >= 4 ? 'boundary' : 'run'
    const options = { 1: SINGLE, 2: DOUBLE, 3: TRIPLE, 4: FOUR, 6: SIX }[d.batRuns as 1 | 2 | 3 | 4 | 6]
    outcome = options ? pick(options, d.id) : plural(d.batRuns)
  }

  if (d.penaltyRuns > 0) outcome += ` + ${d.penaltyRuns} penalty runs`
  return { symbol, tone, text: `${lead}, ${outcome}` }
}

/** Builds the ball-by-ball feed (oldest first) for one innings, with milestone and over-end notes. */
export function buildFeed(deliveries: Delivery[]): FeedBall[] {
  const ordered = [...deliveries].sort((a, b) => a.deliveryNumber - b.deliveryNumber)

  let legal = 0
  let wickets = 0
  const batters = new Map<number, { runs: number; balls: number }>()
  const bowlerWickets = new Map<number, boolean[]>() // dismissal flag of each of the bowler's deliveries
  const overBalls = new Map<number, Delivery[]>()

  const feed: FeedBall[] = ordered.map((d) => {
    const over = Math.floor(legal / 6)
    const label = `${over}.${(legal % 6) + 1}`
    if (d.legalDelivery) legal++
    overBalls.set(over, [...(overBalls.get(over) ?? []), d])

    const base = describe(d)
    const notes: string[] = []
    let overNote: string | null = null
    let text = base.text

    // Batter milestones: crossing a multiple of 50 on this ball.
    if (d.strikerId != null) {
      const b = batters.get(d.strikerId) ?? { runs: 0, balls: 0 }
      const before = b.runs
      b.runs += d.batRuns
      if (d.wideRuns === 0) b.balls++
      batters.set(d.strikerId, b)
      const milestone = Math.floor(b.runs / 50) * 50
      if (!d.wicket && milestone > 0 && Math.floor(before / 50) * 50 < milestone) {
        const name = d.strikerName ?? 'The batter'
        notes.push(milestone === 50 ? `FIFTY for ${name}, off ${b.balls} balls` : milestone === 100 ? `HUNDRED for ${name}, off ${b.balls} balls!` : `${milestone} for ${name}!`)
      }
    }

    if (d.wicket) {
      wickets++
      const out = d.dismissedPlayerName ?? d.strikerName ?? 'The batter'
      text = `${d.bowlerName ?? 'Bowler'} to ${d.strikerName ?? 'Batter'}, OUT! ${out} ${dismissalText(d)}`
      if (d.batRuns > 0) text += ` (${plural(d.batRuns)} taken)`
      notes.push(`Wicket ${wickets}`)
    }

    // Hat-trick: three wickets in a row from the same bowler.
    if (d.bowlerId != null && d.wideRuns === 0) {
      const history = [...(bowlerWickets.get(d.bowlerId) ?? []), d.wicket && d.dismissalType !== 'RUN_OUT']
      bowlerWickets.set(d.bowlerId, history)
      if (history.length >= 3 && history.slice(-3).every(Boolean)) {
        notes.unshift(`HAT-TRICK for ${d.bowlerName ?? 'the bowler'}!`)
      }
    }

    if (d.commentary) text = `${text}. ${d.commentary}`

    // End of an over: the sixth legal ball closes it.
    if (d.legalDelivery && legal % 6 === 0) {
      const list = overBalls.get(over) ?? []
      const total = list.reduce((s, x) => s + x.totalRuns, 0)
      const wk = list.filter((x) => x.wicket).length
      const bowlerRuns = list.reduce((s, x) => s + x.batRuns + x.wideRuns + x.noBallRuns, 0)
      const maiden = bowlerRuns === 0 && list.filter((x) => x.legalDelivery).length === 6
      overNote = `End of over ${over + 1}: ${plural(total)}${wk ? `, ${wk} wicket${wk === 1 ? '' : 's'}` : ''}${maiden ? ' (maiden)' : ''}`
    }

    return {
      id: d.id,
      deliveryNumber: d.deliveryNumber,
      over,
      label,
      symbol: d.wicket ? 'W' : base.symbol,
      tone: d.wicket ? 'wicket' : base.tone,
      text,
      note: notes.length ? notes.join(' · ') : null,
      overNote,
      runs: d.totalRuns,
      wicket: d.wicket,
    }
  })
  return feed
}

/** The balls of the over in progress (or the one just finished), oldest first. */
export function thisOver(feed: FeedBall[]): FeedBall[] {
  if (!feed.length) return []
  const current = feed[feed.length - 1].over
  return feed.filter((b) => b.over === current)
}

/** Runs and wickets for each over, for a quick "last overs" strip. */
export function overSummaries(feed: FeedBall[]) {
  const byOver = new Map<number, { over: number; runs: number; wickets: number }>()
  for (const b of feed) {
    const o = byOver.get(b.over) ?? { over: b.over, runs: 0, wickets: 0 }
    o.runs += b.runs
    if (b.wicket) o.wickets++
    byOver.set(b.over, o)
  }
  return [...byOver.values()]
}

export const runRate = (runs: number, legalBalls: number) => (legalBalls > 0 ? (runs * 6) / legalBalls : 0)

export type FeedItem = { kind: 'ball'; ball: FeedBall } | { kind: 'comment'; comment: MatchComment }

/**
 * Puts the scorer's own comments into the ball-by-ball feed, each right after the ball it followed,
 * grouped by over (oldest first). A comment whose ball no longer exists (after an undo) goes to the end.
 */
export function mergeComments(feed: FeedBall[], comments: MatchComment[]): { over: number; items: FeedItem[] }[] {
  const byBall = new Map<number, MatchComment[]>()
  const last = feed.length ? feed[feed.length - 1].deliveryNumber : 0
  const known = new Set(feed.map((b) => b.deliveryNumber))
  for (const c of comments) {
    const after = c.afterDeliveryNumber === 0 || known.has(c.afterDeliveryNumber) ? c.afterDeliveryNumber : last
    byBall.set(after, [...(byBall.get(after) ?? []), c])
  }

  const groups = new Map<number, FeedItem[]>()
  const push = (over: number, item: FeedItem) => groups.set(over, [...(groups.get(over) ?? []), item])
  const firstOver = feed.length ? feed[0].over : 0

  for (const c of byBall.get(0) ?? []) push(firstOver, { kind: 'comment', comment: c })
  for (const b of feed) {
    push(b.over, { kind: 'ball', ball: b })
    for (const c of byBall.get(b.deliveryNumber) ?? []) push(b.over, { kind: 'comment', comment: c })
  }
  return [...groups.entries()].sort((x, y) => x[0] - y[0]).map(([over, items]) => ({ over, items }))
}
