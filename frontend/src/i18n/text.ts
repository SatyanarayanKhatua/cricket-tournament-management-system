import { useLang, type Lang } from './lang'

type Entry = { en: string; or: string }

/** Guidance text shown in both languages. Placeholders such as {n} are filled in by t(). */
export const TEXT = {
  'hint.tournaments': {
    en: 'Step 1 of 4: Create your tournament. Give it a name, a place and the dates. Next you will add teams and players.',
    or: 'ପାଦ ୧ / ୪: ଆପଣଙ୍କ ଟୁର୍ନାମେଣ୍ଟ ତିଆରି କରନ୍ତୁ। ନାମ, ସ୍ଥାନ ଓ ତାରିଖ ଦିଅନ୍ତୁ। ତା\'ପରେ ଟିମ୍ ଓ ଖେଳାଳି ଯୋଡ଼ିବେ।',
  },
  'hint.teams': {
    en: 'Step 2 of 4: Add your teams and players. Each team needs at least 11 players. Tip: tap "Paste players" to add a whole squad at once.',
    or: 'ପାଦ ୨ / ୪: ଆପଣଙ୍କ ଟିମ୍ ଓ ଖେଳାଳି ଯୋଡ଼ନ୍ତୁ। ପ୍ରତ୍ୟେକ ଟିମ୍‌ରେ ଅତିକମରେ ୧୧ ଜଣ ଖେଳାଳି ଦରକାର। ଟିପ୍: ପୁରା ଟିମ୍ ଏକାଥରେ ଯୋଡ଼ିବାକୁ "Paste players" ଦବାନ୍ତୁ।',
  },
  'hint.matches': {
    en: 'Step 3 of 4: Schedule matches between your teams, or use "Fixtures and playoffs" to create the whole schedule at once. Then open Score in the top menu to play them.',
    or: 'ପାଦ ୩ / ୪: ଆପଣଙ୍କ ଟିମ୍ ମଧ୍ୟରେ ମ୍ୟାଚ୍ ନିର୍ଦ୍ଧାରଣ କରନ୍ତୁ, କିମ୍ବା "Fixtures and playoffs" ରେ ପୂରା ସୂଚୀ ଏକାଥରେ ତିଆରି କରନ୍ତୁ। ତା\'ପରେ ଖେଳିବାକୁ ଉପର ମେନୁର Score କୁ ଯାଆନ୍ତୁ।',
  },
  'hint.fixtures': {
    en: 'Step 3 of 4: Create every league match in one go. Check the teams and dates, then press "Generate fixtures". Then open Score in the top menu to play them.',
    or: 'ପାଦ ୩ / ୪: ସମସ୍ତ ଲିଗ୍ ମ୍ୟାଚ୍ ଏକାଥରେ ତିଆରି କରନ୍ତୁ। ଟିମ୍ ଓ ତାରିଖ ଦେଖି "Generate fixtures" ଦବାନ୍ତୁ। ତା\'ପରେ ଖେଳିବାକୁ ଉପର ମେନୁର Score କୁ ଯାଆନ୍ତୁ।',
  },
  'hints.hide': { en: 'Hide tips', or: 'ଟିପ୍ସ ଲୁଚାନ୍ତୁ' },
  'hints.show': { en: 'Show tips', or: 'ଟିପ୍ସ ଦେଖାନ୍ତୁ' },
  'teams.next': { en: 'All teams are ready. Next: schedule matches →', or: 'ସବୁ ଟିମ୍ ପ୍ରସ୍ତୁତ। ପରବର୍ତ୍ତୀ: ମ୍ୟାଚ୍ ନିର୍ଦ୍ଧାରଣ କରନ୍ତୁ →' },
  'teams.needMore': { en: '{n} more needed', or: 'ଆଉ {n} ଜଣ ଦରକାର' },
  'teams.ready': { en: 'Ready', or: 'ପ୍ରସ୍ତୁତ' },
  'teams.firstPlayers': {
    en: 'The team is saved. Now add its players: one by one, or use "Paste players" to add the whole squad at once.',
    or: 'ଟିମ୍ ସେଭ୍ ହେଲା। ଏବେ ଏହାର ଖେଳାଳି ଯୋଡ଼ନ୍ତୁ: ଜଣେ ଜଣେ କରି, କିମ୍ବା "Paste players" ଦ୍ୱାରା ପୁରା ଟିମ୍ ଏକାଥରେ।',
  },
  'bulk.help': {
    en: 'Type or paste one player per line. To set a role, add it after a dash, for example: Rohan Das - Bowler. Roles: Batter, Bowler, All rounder, Keeper. A line with no role gets the role chosen below.',
    or: 'ପ୍ରତି ଧାଡ଼ିରେ ଜଣେ ଖେଳାଳି ଲେଖନ୍ତୁ ବା ପେଷ୍ଟ କରନ୍ତୁ। ଭୂମିକା ଦେବାକୁ ନାମ ପରେ ଡ୍ୟାସ୍ (-) ଦେଇ ଲେଖନ୍ତୁ, ଯେପରି: Rohan Das - Bowler। ଭୂମିକା: Batter, Bowler, All rounder, Keeper। ଭୂମିକା ନଥିଲେ ତଳେ ବାଛିଥିବା ଭୂମିକା ଲାଗିବ।',
  },
  'bulk.count': { en: '{n} players ready to add', or: '{n} ଜଣ ଖେଳାଳି ଯୋଡ଼ିବାକୁ ପ୍ରସ୍ତୁତ' },
  'bulk.done': { en: '{n} players added.', or: '{n} ଜଣ ଖେଳାଳି ଯୋଡ଼ାଗଲା।' },
  'bulk.skipped': { en: 'Skipped (already in the team): {names}', or: 'ଛାଡ଼ି ଦିଆଗଲା (ଆଗରୁ ଟିମ୍‌ରେ ଅଛନ୍ତି): {names}' },
} satisfies Record<string, Entry>

export type TextKey = keyof typeof TEXT

export function translate(lang: Lang, key: TextKey, vars: Record<string, string | number> = {}): string {
  let out: string = TEXT[key][lang]
  for (const [name, value] of Object.entries(vars)) out = out.replaceAll(`{${name}}`, String(value))
  return out
}

/** Returns t(key, vars) in the language the visitor chose with the EN / ଓଡ଼ିଆ switch. */
export function useT() {
  const lang = useLang()
  return (key: TextKey, vars?: Record<string, string | number>) => translate(lang, key, vars)
}
