export type Role = 'BATTER' | 'BOWLER' | 'ALL_ROUNDER' | 'WICKET_KEEPER'

export interface ParsedPlayer { name: string; role: Role }

const ROLE_WORDS: Record<string, Role> = {
  batter: 'BATTER', batsman: 'BATTER', bat: 'BATTER',
  bowler: 'BOWLER', bowl: 'BOWLER',
  'all rounder': 'ALL_ROUNDER', allrounder: 'ALL_ROUNDER', 'all-rounder': 'ALL_ROUNDER', ar: 'ALL_ROUNDER',
  keeper: 'WICKET_KEEPER', 'wicket keeper': 'WICKET_KEEPER', wicketkeeper: 'WICKET_KEEPER', wk: 'WICKET_KEEPER',
}

/** Removes a leading list number or bullet: "1. Rohan", "2) Rohan", "- Rohan". */
const stripMarker = (line: string) => line.replace(/^\s*(\d+\s*[.):-]\s*|[•*-]\s+)/, '').trim()

/** "Rohan Das - Bowler" gives the name and role; with no recognised role the whole line is the name. */
function splitRole(line: string): { name: string; role?: Role } {
  const match = line.match(/^(.*?)\s*(?:\s[-–—]\s|,|\|)\s*([A-Za-z -]+?)\s*$/)
  const role = match && ROLE_WORDS[match[2].toLowerCase().replace(/\s+/g, ' ')]
  return match && role ? { name: match[1].trim(), role } : { name: line }
}

export interface ParsedList {
  players: ParsedPlayer[]
  /** Names left out because they appeared twice or are already in the team. */
  skipped: string[]
  /** Names longer than the 100 characters the server accepts. */
  tooLong: string[]
}

export function parsePlayerList(text: string, defaultRole: Role, existingNames: string[] = []): ParsedList {
  const seen = new Set(existingNames.map((n) => n.trim().toLowerCase()))
  const out: ParsedList = { players: [], skipped: [], tooLong: [] }
  for (const raw of text.split(/\r?\n/)) {
    const line = stripMarker(raw)
    if (!line) continue
    const { name, role } = splitRole(line)
    if (!name) continue
    if (name.length > 100) { out.tooLong.push(name.slice(0, 30) + '…'); continue }
    const id = name.toLowerCase()
    if (seen.has(id)) { out.skipped.push(name); continue }
    seen.add(id)
    out.players.push({ name, role: role ?? defaultRole })
  }
  return out
}
