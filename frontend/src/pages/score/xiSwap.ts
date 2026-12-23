import type { Delivery, Innings, Match, Player, PlayingXi } from '../../api/types'
import { canBowl } from '../../api/bowling'

type Entries = PlayingXi['team1']

/**
 * Squad players who can come in as an additional player. Once the match is live, anyone who has
 * ever been in the XI (even if replaced) is excluded, because the backend does not let them return.
 */
export function additionalCandidates(squad: Player[], entries: Entries, live: boolean, bowlersOnly: boolean): Player[] {
  const everInXi = new Set(entries.map((e) => e.playerId))
  const playing = new Set(entries.filter((e) => e.playing).map((e) => e.playerId))
  return squad.filter((p) => (live ? !everInXi.has(p.id) : !playing.has(p.id)) && (!bowlersOnly || canBowl(p)))
}

/** The two playing XIs with `outId` replaced by `inId` in one team; used before the match starts. */
export function swapInXi(xi: PlayingXi, match: Match, teamId: number, outId: number, inId: number) {
  const ids = (entries: Entries, side: number) =>
    entries.filter((e) => e.playing).map((e) => (side === teamId && e.playerId === outId ? inId : e.playerId))
  return { team1PlayerIds: ids(xi.team1, match.team1Id), team2PlayerIds: ids(xi.team2, match.team2Id) }
}

/**
 * Everyone who has already batted (at either end), bowled, or is at the crease or bowling right now.
 * Such players cannot be replaced by an additional player.
 */
export function playedIds(innings: Innings[], deliveries: Delivery[][]): Set<number> {
  const ids = new Set<number>()
  const add = (id: number | null | undefined) => {
    if (id != null) ids.add(id)
  }
  for (const i of innings) {
    add(i.strikerId)
    add(i.nonStrikerId)
    add(i.currentBowlerId)
  }
  for (const list of deliveries) {
    for (const d of list) {
      add(d.strikerId)
      add(d.nonStrikerId)
      add(d.bowlerId)
    }
  }
  return ids
}
