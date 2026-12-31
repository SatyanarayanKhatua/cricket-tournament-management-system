import { useSyncExternalStore } from 'react'
import { useT, type TextKey } from '../i18n/text'

const KEY = 'crickethub.hints-hidden'
const listeners = new Set<() => void>()
const hidden = () => { try { return localStorage.getItem(KEY) === '1' } catch { return false } }
const setHidden = (value: boolean) => {
  try { localStorage.setItem(KEY, value ? '1' : '0') } catch { /* lasts until the page closes */ }
  listeners.forEach((l) => l())
}
const subscribe = (l: () => void) => { listeners.add(l); return () => { listeners.delete(l) } }
const useHintsHidden = () => useSyncExternalStore(subscribe, hidden, () => false)

/** A guidance strip telling the user where they are and what to do next. It can be hidden and shown again. */
export default function Hint({ textKey }: { textKey: TextKey }) {
  const t = useT()
  const off = useHintsHidden()

  if (off) {
    return (
      <div className="mb-3 text-right">
        <button type="button" onClick={() => setHidden(false)} className="cursor-pointer text-sm text-accent underline">
          💡 {t('hints.show')}
        </button>
      </div>
    )
  }
  return (
    <div role="note" className="mb-4 flex items-start gap-3 rounded-xl border border-accent/40 bg-accent/10 px-4 py-3">
      <span aria-hidden="true" className="text-lg leading-6">💡</span>
      <p className="flex-1 leading-6">{t(textKey)}</p>
      <button type="button" onClick={() => setHidden(true)} className="shrink-0 cursor-pointer text-sm text-muted underline">
        {t('hints.hide')}
      </button>
    </div>
  )
}
