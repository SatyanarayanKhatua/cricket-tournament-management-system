import { useSyncExternalStore } from 'react'
import { api } from '../api/client'
import type { Session } from '../api/types'
import { getSession, setSession, subscribe } from './sessionStore'

export function useSession() {
  return useSyncExternalStore(subscribe, getSession)
}

export async function login(username: string, password: string) {
  setSession(await api<Session>('/api/auth/login', { method: 'POST', body: { username, password } }))
}

export async function logout() {
  // Sign out locally even if the server cannot be reached.
  await api('/api/auth/logout', { method: 'POST' }).catch(() => {})
  setSession(null)
}
