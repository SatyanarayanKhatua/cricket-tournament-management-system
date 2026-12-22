import { z } from 'zod'

// These mirror the backend's validation so mistakes show next to the field.
// The server stays the authority; its messages are shown when it rejects something.

export const text = (label: string, max = 255) =>
  z.string().trim().min(1, `${label} is required`).max(max, `${label} cannot exceed ${max} characters`)

/** An optional positive whole number typed into an input; blank means "not set". */
export const optionalCount = z
  .string()
  .refine((v) => v === '' || /^[1-9]\d*$/.test(v), 'Enter a whole number above 0')

export const toNumber = (v: string) => (v === '' ? undefined : Number(v))

export const tournamentSchema = z
  .object({
    name: text('Name'),
    location: text('Location'),
    format: z.enum(['T20', 'ODI', 'TEST', 'CUSTOM']),
    startDate: z.string().min(1, 'Start date is required'),
    endDate: z.string().min(1, 'End date is required'),
    playoffsEnabled: z.boolean(),
  })
  .refine((v) => !v.endDate || v.endDate >= v.startDate, {
    message: 'End date must be on or after start date',
    path: ['endDate'],
  })

export const matchSchema = z
  .object({
    matchName: text('Match name', 150),
    venue: text('Venue'),
    matchDateTime: z.string().min(1, 'Date and time are required'),
    team1Id: z.string().min(1, 'Choose a team'),
    team2Id: z.string().min(1, 'Choose a team'),
    scheduledOvers: optionalCount,
    scheduledDays: optionalCount,
    maxOversPerBowler: optionalCount,
    consecutiveOverRestriction: z.boolean(),
    superOverEnabled: z.boolean(),
    customRules: z.string().max(500, 'Custom rules cannot exceed 500 characters'),
  })
  .refine((v) => !v.team2Id || v.team1Id !== v.team2Id, {
    message: 'A team cannot play against itself',
    path: ['team2Id'],
  })

export type MatchForm = z.infer<typeof matchSchema>

const OVERS_LIMIT: Record<string, number> = { T20: 20, ODI: 50 }

/** Overs rules depend on the tournament format; returns a message when broken. */
export function oversError(format: string, overs: string) {
  if (format === 'TEST') return undefined
  const max = OVERS_LIMIT[format]
  if (overs === '') return 'Overs are required'
  if (max && Number(overs) > max) return `${format} matches have at most ${max} overs`
}

/** Request body for creating or updating a match; Tests have no overs, others have no days. */
export function matchBody(v: MatchForm, format: string) {
  const test = format === 'TEST'
  return {
    matchName: v.matchName,
    format,
    venue: v.venue,
    matchDateTime: v.matchDateTime,
    team1Id: Number(v.team1Id),
    team2Id: Number(v.team2Id),
    scheduledOvers: test ? undefined : toNumber(v.scheduledOvers),
    scheduledDays: test ? toNumber(v.scheduledDays) : undefined,
    maxOversPerBowler: test ? undefined : toNumber(v.maxOversPerBowler),
    consecutiveOverRestriction: v.consecutiveOverRestriction,
    superOverEnabled: test ? false : v.superOverEnabled,
    customRules: v.customRules,
  }
}
