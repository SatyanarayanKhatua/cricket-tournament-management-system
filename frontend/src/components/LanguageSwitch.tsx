import { setLang, useLang } from '../i18n/lang'

/** Switches the guidance text between English and Odia. The label names the language it will switch to. */
export default function LanguageSwitch() {
  const lang = useLang()
  const next = lang === 'en' ? 'or' : 'en'
  return (
    <button type="button" onClick={() => setLang(next)}
      aria-label={lang === 'en' ? 'Switch tips to Odia' : 'Switch tips to English'}
      className="cursor-pointer rounded-lg border border-line-strong px-2.5 py-1 text-sm font-bold text-ink hover:bg-tint">
      {lang === 'en' ? 'ଓଡ଼ିଆ' : 'EN'}
    </button>
  )
}
