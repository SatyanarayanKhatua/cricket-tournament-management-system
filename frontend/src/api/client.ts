import { getSession, setSession } from '../auth/sessionStore'
import type { Session } from './types'

/**
 * The backend address from the build settings, tidied: stray spaces and trailing slashes are dropped.
 * (A single trailing space in VITE_API_URL once turned every request into an invalid address.)
 */
export function cleanBaseUrl(raw: string | undefined, fallback = 'http://localhost:8081'): string {
  const cleaned = (raw ?? '').trim().replace(/\/+$/, '')
  return cleaned || fallback
}

export const API_URL = cleanBaseUrl(import.meta.env.VITE_API_URL)

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

interface Options {
  method?: string
  body?: unknown
}

function send(path: string, { method = 'GET', body }: Options, token?: string) {
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`
  return fetch(API_URL + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  }).catch(() => {
    throw new ApiError(0, 'Cannot reach the server. Check your connection and try again.')
  })
}

// Several requests can expire at once; they share one refresh call.
let refreshing: Promise<Session | null> | null = null

function refresh(refreshToken: string) {
  refreshing ??= send('/api/auth/refresh', { method: 'POST', body: { refreshToken } })
    .then(async (res) => {
      if (res.ok) {
        const session = (await res.json()) as Session
        setSession(session)
        return session
      }
      // Only a rejected token signs the user out, not a server hiccup.
      if (res.status === 401) setSession(null)
      return null
    })
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

export async function api<T>(path: string, options: Options = {}): Promise<T> {
  const session = getSession()
  let res = await send(path, options, session?.accessToken)

  if (res.status === 401 && session) {
    const renewed = await refresh(session.refreshToken)
    if (renewed) res = await send(path, options, renewed.accessToken)
  }

  const data = await res.json().catch(() => null)
  if (!res.ok) {
    throw new ApiError(res.status, data?.message ?? `Request failed (${res.status})`)
  }
  return data as T
}
