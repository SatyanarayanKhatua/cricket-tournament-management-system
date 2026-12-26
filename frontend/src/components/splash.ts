/** The welcome screen lasts exactly this long (it can be skipped). */
export const SPLASH_MIN_MS = 10000
export const SPLASH_MAX_MS = 10000
const KEY = 'crickethub.splash-seen'

/** It ends after the minimum once the server has answered, or at the maximum even if it has not. */
export function splashFinished(elapsedMs: number, serverReady: boolean): boolean {
  return elapsedMs >= SPLASH_MAX_MS || (elapsedMs >= SPLASH_MIN_MS && serverReady)
}

/** How full the progress bar is (0 to 1): it fills evenly over the whole time. */
export function splashProgress(elapsedMs: number): number {
  return Math.min(1, Math.max(0, elapsedMs / SPLASH_MIN_MS))
}

/** Shown once per browser session, so moving around the app never repeats it. */
export const splashSeen = () => {
  try { return sessionStorage.getItem(KEY) === '1' } catch { return true }
}
export const markSplashSeen = () => {
  try { sessionStorage.setItem(KEY, '1') } catch { /* private mode: it just shows again next time */ }
}
