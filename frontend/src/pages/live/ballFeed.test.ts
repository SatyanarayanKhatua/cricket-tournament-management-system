import { describe, expect, it } from 'vitest'
import type { Delivery, MatchComment } from '../../api/types'
import { buildFeed, mergeComments, overSummaries, runRate, thisOver } from './ballFeed'

let n = 0
const ball = (o: Partial<Delivery> = {}): Delivery => ({
  id: ++n,
  strikerId: 1,
  nonStrikerId: 2,
  bowlerId: 9,
  dismissedPlayerId: null,
  deliveryNumber: n,
  strikerName: 'Rohit',
  bowlerName: 'Starc',
  dismissedPlayerName: null,
  fielderName: null,
  commentary: null,
  batRuns: 0,
  wideRuns: 0,
  noBallRuns: 0,
  byeRuns: 0,
  legByeRuns: 0,
  penaltyRuns: 0,
  totalRuns: 0,
  legalDelivery: true,
  wicket: false,
  dismissalType: null,
  ...o,
})

describe('buildFeed', () => {
  it('labels balls like 0.1 and moves to the next over after six legal balls', () => {
    const feed = buildFeed(Array.from({ length: 7 }, () => ball()))
    expect(feed.map((b) => b.label)).toEqual(['0.1', '0.2', '0.3', '0.4', '0.5', '0.6', '1.1'])
    expect(feed[6].over).toBe(1)
  })

  it('does not advance the ball count on a wide', () => {
    const feed = buildFeed([ball(), ball({ wideRuns: 1, totalRuns: 1, legalDelivery: false }), ball()])
    expect(feed.map((b) => b.label)).toEqual(['0.1', '0.2', '0.2'])
    expect(feed[1]).toMatchObject({ symbol: 'Wd', tone: 'extra' })
  })

  it('puts a wide after the sixth legal ball into the next over', () => {
    const feed = buildFeed([...Array.from({ length: 6 }, () => ball()), ball({ wideRuns: 1, legalDelivery: false })])
    expect(feed[6].over).toBe(1)
  })

  it('describes runs, boundaries and dots', () => {
    const feed = buildFeed([ball(), ball({ batRuns: 1, totalRuns: 1 }), ball({ batRuns: 4, totalRuns: 4 }), ball({ batRuns: 6, totalRuns: 6 })])
    expect(feed.map((b) => b.symbol)).toEqual(['•', '1', '4', '6'])
    expect(feed[2].text).toMatch(/^Starc to Rohit, FOUR/)
    expect(feed[3].tone).toBe('six')
    expect(feed[3].text).toMatch(/^Starc to Rohit, SIX/)
  })

  it('always words the same ball the same way', () => {
    const d = [ball({ batRuns: 4, totalRuns: 4 })]
    expect(buildFeed(d)[0].text).toBe(buildFeed(d)[0].text)
  })

  it('varies the wording across balls', () => {
    const feed = buildFeed(Array.from({ length: 12 }, () => ball()))
    expect(new Set(feed.map((b) => b.text)).size).toBeGreaterThan(1)
  })

  it('describes a caught wicket with the fielder', () => {
    const [w] = buildFeed([ball({ wicket: true, dismissalType: 'CAUGHT', fielderName: 'Smith', dismissedPlayerName: 'Rohit' })])
    expect(w).toMatchObject({ symbol: 'W', tone: 'wicket' })
    expect(w.text).toBe('Starc to Rohit, OUT! Rohit caught by Smith')
  })

  it('says caught and bowled when the bowler took it', () => {
    const [w] = buildFeed([ball({ wicket: true, dismissalType: 'CAUGHT', fielderName: 'Starc' })])
    expect(w.text).toContain('caught and bowled')
  })

  it('describes byes, leg byes, no balls and penalties', () => {
    const feed = buildFeed([
      ball({ byeRuns: 2, totalRuns: 2 }),
      ball({ legByeRuns: 1, totalRuns: 1 }),
      ball({ noBallRuns: 1, batRuns: 4, totalRuns: 5, legalDelivery: false }),
      ball({ penaltyRuns: 5, totalRuns: 5 }),
    ])
    expect(feed.map((b) => b.symbol)).toEqual(['2B', '1Lb', '4Nb', '•'])
    expect(feed[3].text).toContain('5 penalty runs')
  })

  it('appends manual commentary', () => {
    const [b] = buildFeed([ball({ batRuns: 4, totalRuns: 4, commentary: 'Cracked through cover' })])
    expect(b.text).toMatch(/^Starc to Rohit, FOUR.*\. Cracked through cover$/)
  })

  it('marks a fifty once, on the ball that reaches it', () => {
    const feed = buildFeed([ball({ batRuns: 4, totalRuns: 4 }), ...Array.from({ length: 12 }, () => ball({ batRuns: 4, totalRuns: 4 }))])
    const notes = feed.map((b) => b.note).filter((x) => x?.includes('FIFTY'))
    expect(notes).toHaveLength(1)
    expect(notes[0]).toContain('FIFTY for Rohit, off 13 balls')
  })

  it('does not count a wide as a ball faced', () => {
    const feed = buildFeed([ball({ wideRuns: 1, totalRuns: 1, legalDelivery: false }), ball({ batRuns: 6, totalRuns: 6 })])
    expect(feed[1].note).toBeNull()
  })

  it('announces the wicket number and a hat-trick', () => {
    const w = (id: number) => ball({ strikerId: id, wicket: true, dismissalType: 'BOWLED', dismissedPlayerName: 'X' })
    const feed = buildFeed([w(1), w(2), w(3)])
    expect(feed[0].note).toContain('Wicket 1')
    expect(feed[2].note).toContain('Wicket 3')
    expect(feed[2].note).toContain('HAT-TRICK for Starc')
    expect(feed[1].note).not.toContain('HAT-TRICK')
  })

  it('does not call run-outs a hat-trick', () => {
    const r = () => ball({ wicket: true, dismissalType: 'RUN_OUT' })
    expect(buildFeed([r(), r(), r()])[2].note).not.toContain('HAT-TRICK')
  })

  it('summarises the over after the sixth legal ball and flags a maiden', () => {
    const maiden = buildFeed(Array.from({ length: 6 }, () => ball()))
    expect(maiden[5].overNote).toBe('End of over 1: 0 runs (maiden)')
    expect(maiden[4].overNote).toBeNull()
    expect(maiden[5].note).toBeNull()

    const busy = buildFeed([ball({ batRuns: 4, totalRuns: 4 }), ball({ wicket: true, dismissalType: 'BOWLED' }), ...Array.from({ length: 4 }, () => ball({ batRuns: 1, totalRuns: 1 }))])
    expect(busy[5].overNote).toContain('End of over 1: 8 runs, 1 wicket')
    expect(busy[5].overNote).not.toContain('maiden')
  })

  it('does not call an over a maiden when byes were the only runs', () => {
    const feed = buildFeed([ball({ byeRuns: 1, totalRuns: 1 }), ...Array.from({ length: 5 }, () => ball())])
    expect(feed[5].overNote).toBe('End of over 1: 1 run (maiden)')
  })

  it('orders by delivery number', () => {
    const a = ball()
    const b = ball()
    expect(buildFeed([b, a]).map((x) => x.id)).toEqual([a.id, b.id])
  })
})

describe('thisOver and summaries', () => {
  it('returns the balls of the latest over', () => {
    const feed = buildFeed(Array.from({ length: 8 }, () => ball()))
    expect(thisOver(feed)).toHaveLength(2)
    expect(thisOver([])).toEqual([])
  })

  it('totals runs and wickets per over', () => {
    const feed = buildFeed([ball({ batRuns: 4, totalRuns: 4 }), ball({ wicket: true, dismissalType: 'BOWLED' }), ...Array.from({ length: 4 }, () => ball({ batRuns: 1, totalRuns: 1 }))])
    expect(overSummaries(feed)).toEqual([{ over: 0, runs: 8, wickets: 1 }])
  })

  it('computes run rate and guards against zero balls', () => {
    expect(runRate(30, 12)).toBe(15)
    expect(runRate(0, 0)).toBe(0)
  })
})

describe('mergeComments', () => {
  let c = 0
  const comment = (afterDeliveryNumber: number, text = 'note'): MatchComment =>
    ({ id: ++c, inningsId: 1, afterDeliveryNumber, text, createdAt: '' })
  const kinds = (items: { kind: string }[]) => items.map((i) => i.kind)

  it('puts a comment right after the ball it followed', () => {
    const d = Array.from({ length: 3 }, () => ball())
    const feed = buildFeed(d)
    const [group] = mergeComments(feed, [comment(feed[1].deliveryNumber)])
    expect(kinds(group.items)).toEqual(['ball', 'ball', 'comment', 'ball'])
  })

  it('shows a comment posted before any ball at the start of the first over', () => {
    const feed = buildFeed([ball(), ball()])
    const [group] = mergeComments(feed, [comment(0)])
    expect(kinds(group.items)).toEqual(['comment', 'ball', 'ball'])
  })

  it('creates a group for comments when no ball has been bowled yet', () => {
    expect(mergeComments([], [comment(0)])).toEqual([{ over: 0, items: [expect.objectContaining({ kind: 'comment' })] }])
  })

  it('groups by over and keeps comments in posting order', () => {
    const feed = buildFeed(Array.from({ length: 7 }, () => ball()))
    const groups = mergeComments(feed, [comment(feed[5].deliveryNumber, 'first'), comment(feed[5].deliveryNumber, 'second')])
    expect(groups.map((g) => g.over)).toEqual([0, 1])
    const texts = groups[0].items.filter((i) => i.kind === 'comment').map((i) => (i as { comment: MatchComment }).comment.text)
    expect(texts).toEqual(['first', 'second'])
  })

  it('moves a comment whose ball was undone to the end', () => {
    const feed = buildFeed([ball(), ball()])
    const groups = mergeComments(feed, [comment(999)])
    expect(kinds(groups[0].items)).toEqual(['ball', 'ball', 'comment'])
  })
})
