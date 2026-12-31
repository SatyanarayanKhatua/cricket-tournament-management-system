import { describe, expect, it } from 'vitest'
import { parsePlayerList } from './playerList'

describe('parsePlayerList', () => {
  it('adds one player per line with the default role', () => {
    const r = parsePlayerList('Rohan Das\nAman Roy\n\n  Sagar Nayak  ', 'BATTER')
    expect(r.players).toEqual([
      { name: 'Rohan Das', role: 'BATTER' }, { name: 'Aman Roy', role: 'BATTER' }, { name: 'Sagar Nayak', role: 'BATTER' },
    ])
  })
  it('reads a role after a dash, comma or bar', () => {
    const r = parsePlayerList('Rohan Das - Bowler\nAman Roy, WK\nSagar Nayak | All rounder\nKunal - Keeper', 'BATTER')
    expect(r.players.map((p) => p.role)).toEqual(['BOWLER', 'WICKET_KEEPER', 'ALL_ROUNDER', 'WICKET_KEEPER'])
    expect(r.players[3].name).toBe('Kunal')
  })
  it('keeps a hyphenated name and ignores an unknown suffix', () => {
    const r = parsePlayerList('Mary-Ann Das\nRohan Das - captain', 'BOWLER')
    expect(r.players).toEqual([{ name: 'Mary-Ann Das', role: 'BOWLER' }, { name: 'Rohan Das - captain', role: 'BOWLER' }])
  })
  it('strips list numbers and bullets', () => {
    const r = parsePlayerList('1. Rohan Das\n2) Aman Roy\n- Sagar Nayak\n• Kunal Behera', 'BATTER')
    expect(r.players.map((p) => p.name)).toEqual(['Rohan Das', 'Aman Roy', 'Sagar Nayak', 'Kunal Behera'])
  })
  it('skips repeats and players already in the team', () => {
    const r = parsePlayerList('Rohan Das\nrohan das\nAman Roy', 'BATTER', ['AMAN ROY'])
    expect(r.players.map((p) => p.name)).toEqual(['Rohan Das'])
    expect(r.skipped).toEqual(['rohan das', 'Aman Roy'])
  })
  it('flags names the server would reject as too long', () => {
    const r = parsePlayerList('x'.repeat(101), 'BATTER')
    expect(r.players).toHaveLength(0)
    expect(r.tooLong).toHaveLength(1)
  })
})
