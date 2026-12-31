import { useSyncExternalStore } from 'react'

export type Lang = 'en' | 'or'
const KEY = 'crickethub.lang'
const listeners = new Set<() => void>()

export function getLang(): Lang {
  try { return localStorage.getItem(KEY) === 'or' ? 'or' : 'en' } catch { return 'en' }
}

export function setLang(lang: Lang) {
  try { localStorage.setItem(KEY, lang) } catch { /* private mode: the choice lasts until the page closes */ }
  listeners.forEach((l) => l())
}

function subscribe(listener: () => void) {
  listeners.add(listener)
  window.addEventListener('storage', listener)
  return () => {
    listeners.delete(listener)
    window.removeEventListener('storage', listener)
  }
}

export const useLang = () => useSyncExternalStore(subscribe, getLang, () => 'en' as Lang)
