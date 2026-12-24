import { describe, expect, it } from 'vitest'
import { cancelFormProblems } from './cancelForm'

const ok = { reason: 'Heavy rain', adminUsername: 'admin', adminPassword: 'secret' }

describe('cancelFormProblems', () => {
  it('accepts a complete form', () => {
    expect(cancelFormProblems(ok)).toEqual([])
  })

  it('needs a real reason, ignoring surrounding spaces', () => {
    expect(cancelFormProblems({ ...ok, reason: '' })).toHaveLength(1)
    expect(cancelFormProblems({ ...ok, reason: '  ab  ' })).toHaveLength(1)
    expect(cancelFormProblems({ ...ok, reason: '  rain  ' })).toEqual([])
  })

  it('rejects a reason over 200 characters', () => {
    expect(cancelFormProblems({ ...ok, reason: 'x'.repeat(201) })).toHaveLength(1)
    expect(cancelFormProblems({ ...ok, reason: 'x'.repeat(200) })).toEqual([])
  })

  it('needs the administrator user ID and password', () => {
    expect(cancelFormProblems({ ...ok, adminUsername: '  ' })).toHaveLength(1)
    expect(cancelFormProblems({ ...ok, adminPassword: '' })).toHaveLength(1)
    expect(cancelFormProblems({ reason: '', adminUsername: '', adminPassword: '' })).toHaveLength(3)
  })
})
