import { describe, expect, it } from 'vitest'
import { matchBody, matchSchema, oversError, tournamentSchema, type MatchForm } from './schemas'

const form: MatchForm = {
  matchName: 'Final', venue: 'Oval', matchDateTime: '2027-01-02T19:00', team1Id: '1', team2Id: '2',
  scheduledOvers: '20', scheduledDays: '5', maxOversPerBowler: '4',
  consecutiveOverRestriction: true, superOverEnabled: true, customRules: '',
}

describe('match form', () => {
  it('sends overs but no days for limited-overs matches', () => {
    expect(matchBody(form, 'T20')).toMatchObject({ team1Id: 1, scheduledOvers: 20, maxOversPerBowler: 4, scheduledDays: undefined })
  })

  it('sends days but no overs for Tests', () => {
    expect(matchBody(form, 'TEST')).toMatchObject({ scheduledDays: 5, scheduledOvers: undefined, maxOversPerBowler: undefined, superOverEnabled: false })
  })

  it('rejects a team playing itself', () => {
    expect(matchSchema.safeParse({ ...form, team2Id: '1' }).success).toBe(false)
  })

  it('checks overs against the format', () => {
    expect(oversError('T20', '21')).toBeDefined()
    expect(oversError('CUSTOM', '')).toBeDefined()
    expect(oversError('ODI', '50')).toBeUndefined()
    expect(oversError('TEST', '')).toBeUndefined()
  })
})

describe('tournament form', () => {
  it('rejects an end date before the start date', () => {
    const t = { name: 'Cup', location: 'Pune', format: 'T20', startDate: '2027-01-10', endDate: '2027-01-09', playoffsEnabled: false }
    expect(tournamentSchema.safeParse(t).success).toBe(false)
  })
})
