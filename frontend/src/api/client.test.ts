import { beforeEach, describe, expect, it, vi } from 'vitest'
import { getSession, setSession } from '../auth/sessionStore'
import { api, cleanBaseUrl } from './client'

const store = new Map<string, string>()
vi.stubGlobal('localStorage', {
  getItem: (k: string) => store.get(k) ?? null,
  setItem: (k: string, v: string) => store.set(k, v),
  removeItem: (k: string) => store.delete(k),
})

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status })
const old = { accessToken: 'old', refreshToken: 'r', username: 'ravi', role: 'SCORER' as const }

/** A fake backend that accepts only the "new" access token. */
function server(refreshStatus: number) {
  const calls: string[] = []
  vi.stubGlobal('fetch', async (url: string, init: RequestInit) => {
    calls.push(url)
    if (url.endsWith('/api/auth/refresh')) {
      return json(refreshStatus, refreshStatus === 200 ? { ...old, accessToken: 'new' } : {})
    }
    const auth = (init.headers as Record<string, string>).Authorization
    return auth === 'Bearer new' ? json(200, { ok: true }) : json(401, { message: 'expired' })
  })
  return () => calls.filter((c) => c.endsWith('/refresh')).length
}

describe('api', () => {
  beforeEach(() => setSession(old))

  it('refreshes once for concurrent expired requests and retries them', async () => {
    const refreshes = server(200)
    await expect(Promise.all([api('/a'), api('/b')])).resolves.toEqual([{ ok: true }, { ok: true }])
    expect(refreshes()).toBe(1)
    expect(getSession()?.accessToken).toBe('new')
  })

  it('signs out when the refresh token is rejected', async () => {
    server(401)
    await expect(api('/a')).rejects.toThrow('expired')
    expect(getSession()).toBeNull()
  })

  it('keeps the session when refreshing fails for another reason', async () => {
    server(500)
    await expect(api('/a')).rejects.toThrow()
    expect(getSession()).toEqual(old)
  })
})

describe('cleanBaseUrl', () => {
  it('drops stray spaces and trailing slashes', () => {
    expect(cleanBaseUrl('https://api.example.com ')).toBe('https://api.example.com')
    expect(cleanBaseUrl('  https://api.example.com/')).toBe('https://api.example.com')
    expect(cleanBaseUrl('https://api.example.com///')).toBe('https://api.example.com')
  })

  it('leaves a clean address alone', () => {
    expect(cleanBaseUrl('https://api.example.com')).toBe('https://api.example.com')
    expect(cleanBaseUrl('http://localhost:8081')).toBe('http://localhost:8081')
  })

  it('falls back to the local backend when nothing usable is set', () => {
    expect(cleanBaseUrl(undefined)).toBe('http://localhost:8081')
    expect(cleanBaseUrl('')).toBe('http://localhost:8081')
    expect(cleanBaseUrl('   ')).toBe('http://localhost:8081')
  })
})
