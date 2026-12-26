export type Theme = 'light' | 'dark'

export const THEME_KEY = 'crickethub-theme'

/** The user's own choice wins; without one the app follows the device. */
export function resolveTheme(saved: string | null, deviceIsDark: boolean): Theme {
  if (saved === 'light' || saved === 'dark') return saved
  return deviceIsDark ? 'dark' : 'light'
}
