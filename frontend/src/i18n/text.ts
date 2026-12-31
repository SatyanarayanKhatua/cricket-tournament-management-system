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
  'hint.format': {
    en: 'T20 = 20 overs per team. ODI = 50 overs per team. TEST = a multi-day match with no over limit. CUSTOM = you choose the number of overs for each match, for example 5 or 10 overs for a local tournament.',
    or: 'T20 = ପ୍ରତି ଦଳକୁ ୨୦ ଓଭର୍। ODI = ପ୍ରତି ଦଳକୁ ୫୦ ଓଭର୍। TEST = ଅନେକ ଦିନର ମ୍ୟାଚ୍, ଓଭର୍ ସୀମା ନାହିଁ। CUSTOM = ପ୍ରତି ମ୍ୟାଚ୍‌ର ଓଭର୍ ସଂଖ୍ୟା ଆପଣ ନିଜେ ଠିକ୍ କରନ୍ତି, ଯେପରି ସ୍ଥାନୀୟ ଟୁର୍ନାମେଣ୍ଟ ପାଇଁ ୫ କିମ୍ବା ୧୦ ଓଭର୍।',
  },
  'hint.overs': {
    en: 'Overs per team: how many overs each team gets to bat. For example, 10 means each team bats for 10 overs (60 balls). T20 allows up to 20, ODI up to 50, and CUSTOM any number.',
    or: 'ପ୍ରତି ଦଳର ଓଭର୍: ପ୍ରତ୍ୟେକ ଦଳ କେତେ ଓଭର୍ ବ୍ୟାଟିଂ କରିବ। ଯେପରି, ୧୦ ମାନେ ପ୍ରତି ଦଳ ୧୦ ଓଭର୍ (୬୦ ବଲ୍) ବ୍ୟାଟିଂ କରିବ। T20 ରେ ସର୍ବାଧିକ ୨୦, ODI ରେ ୫୦, ଏବଂ CUSTOM ରେ ଯେକୌଣସି ସଂଖ୍ୟା।',
  },
  'hint.oversFixtures': {
    en: 'Overs per team for every match created. Leave blank to use the format default (T20 = 20, ODI = 50). A CUSTOM tournament needs a number, for example 10.',
    or: 'ତିଆରି ହେଉଥିବା ପ୍ରତ୍ୟେକ ମ୍ୟାଚ୍ ପାଇଁ ପ୍ରତି ଦଳର ଓଭର୍। ଖାଲି ଛାଡ଼ିଲେ ଫର୍ମାଟ୍‌ର ସାଧାରଣ ସଂଖ୍ୟା ଲାଗିବ (T20 = ୨୦, ODI = ୫୦)। CUSTOM ଟୁର୍ନାମେଣ୍ଟରେ ସଂଖ୍ୟା ଦେବା ଜରୁରୀ, ଯେପରି ୧୦।',
  },
  'hint.maxBowler': {
    en: 'The most overs one bowler can bowl in an innings. If left blank: T20 = 4, ODI = 10, CUSTOM = one fifth of the overs (a 10 over match gives 2 overs each).',
    or: 'ଗୋଟିଏ ଇନିଂସ୍‌ରେ ଜଣେ ବୋଲର୍ ସର୍ବାଧିକ କେତେ ଓଭର୍ ବୋଲିଂ କରିପାରିବ। ଖାଲି ଛାଡ଼ିଲେ: T20 = ୪, ODI = ୧୦, CUSTOM = ଓଭର୍‌ର ଏକ ପଞ୍ଚମାଂଶ (୧୦ ଓଭର୍ ମ୍ୟାଚ୍‌ରେ ଜଣକୁ ୨ ଓଭର୍)।',
  },
  'hint.consecutive': {
    en: 'A bowler cannot bowl two overs in a row. This is the normal rule, so keep it ticked.',
    or: 'ଜଣେ ବୋଲର୍ ଲଗାତାର ଦୁଇଟି ଓଭର୍ ବୋଲିଂ କରିପାରିବ ନାହିଁ। ଏହା ସାଧାରଣ ନିୟମ, ତେଣୁ ଟିକ୍ ରଖନ୍ତୁ।',
  },
  'hint.superOver': {
    en: 'If both teams score the same, each team plays one more over and the higher score wins.',
    or: 'ଦୁଇ ଦଳର ସ୍କୋର୍ ସମାନ ହେଲେ, ପ୍ରତ୍ୟେକ ଦଳ ଆଉ ଗୋଟିଏ ଓଭର୍ ଖେଳିବ ଏବଂ ଅଧିକ ସ୍କୋର୍ କରିଥିବା ଦଳ ଜିତିବ।',
  },
  'hint.reviseOvers': {
    en: 'Use this when rain or bad light cuts the match short. Enter the new number of overs for each team. The target and the overs left will update.',
    or: 'ବର୍ଷା ବା ଅନ୍ଧାର ଯୋଗୁଁ ମ୍ୟାଚ୍ ଛୋଟ ହେଲେ ଏହା ବ୍ୟବହାର କରନ୍ତୁ। ପ୍ରତ୍ୟେକ ଦଳ ପାଇଁ ନୂଆ ଓଭର୍ ସଂଖ୍ୟା ଦିଅନ୍ତୁ। ଟାର୍ଗେଟ୍ ଓ ବାକି ଓଭର୍ ବଦଳିବ।',
  },
  'hint.revisedTarget': {
    en: 'After rain the umpires may set a new target (Duckworth-Lewis). Enter the number they give you.',
    or: 'ବର୍ଷା ପରେ ଅମ୍ପାୟାର୍ ନୂଆ ଟାର୍ଗେଟ୍ ଦେଇପାରନ୍ତି (ଡକ୍‌ୱର୍ଥ-ଲୁଇସ୍)। ସେମାନେ ଦେଇଥିବା ସଂଖ୍ୟା ଲେଖନ୍ତୁ।',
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
