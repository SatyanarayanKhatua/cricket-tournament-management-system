import { useState } from 'react'

const KEY = 'scorer.commentary'

/** Whether the scorer wants the commentary box; remembered on this device between matches. */
export function useCommentaryEnabled() {
  const [enabled, setEnabled] = useState(() => localStorage.getItem(KEY) === 'on')
  const set = (value: boolean) => {
    localStorage.setItem(KEY, value ? 'on' : 'off')
    setEnabled(value)
  }
  return [enabled, set] as const
}
