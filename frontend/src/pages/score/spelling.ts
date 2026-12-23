/**
 * Fixes common typing mistakes in the scorer's ball note. Only whole words found in the list
 * below are changed, so names and unusual words are never touched. The browser's own spellcheck
 * (spellCheck on the input) still underlines anything else.
 */
const FIXES: Record<string, string> = {
  // cricket terms
  wiket: 'wicket', wicet: 'wicket', wickit: 'wicket', wikcet: 'wicket', wickets: 'wickets',
  boundry: 'boundary', bounday: 'boundary', boundery: 'boundary',
  maden: 'maiden', maidan: 'maiden',
  bowld: 'bowled', bowlled: 'bowled', bolwed: 'bowled', bowler: 'bowler', bowlar: 'bowler', boler: 'bowler',
  batsmen: 'batsmen', batsman: 'batsman', batter: 'batter', batsmin: 'batsman', battar: 'batter',
  cought: 'caught', caugth: 'caught', cuaght: 'caught', caght: 'caught',
  stumpd: 'stumped', stumpt: 'stumped', stmped: 'stumped',
  runout: 'run out', runnout: 'run out',
  legbye: 'leg bye', lbyes: 'leg byes',
  wied: 'wide', wde: 'wide', noball: 'no ball',
  fielder: 'fielder', feilder: 'fielder', fileder: 'fielder', fielde: 'fielder',
  keeper: 'keeper', kepeer: 'keeper', wicketkeeper: 'wicketkeeper',
  slps: 'slips', gulley: 'gully', gully: 'gully', coverr: 'cover', midwicket: 'midwicket', midwickt: 'midwicket',
  yorker: 'yorker', yoker: 'yorker', yorkar: 'yorker', bouncar: 'bouncer', bouncr: 'bouncer', bouncer: 'bouncer',
  edgd: 'edged', egded: 'edged', eged: 'edged', drivn: 'driven', driev: 'drive', pul: 'pull', pulld: 'pulled',
  swepth: 'swept', swep: 'swept', glanc: 'glance', glanced: 'glanced',
  apeal: 'appeal', appel: 'appeal', apppeal: 'appeal', umpier: 'umpire', umpire: 'umpire', umpirr: 'umpire',
  overthrow: 'overthrow', overthow: 'overthrow', overthrows: 'overthrows',
  // everyday words that are often mistyped on a phone
  teh: 'the', thier: 'their', recieve: 'receive', definately: 'definitely', alot: 'a lot',
  beutiful: 'beautiful', beatiful: 'beautiful', excellant: 'excellent', excelent: 'excellent',
  brillant: 'brilliant', briliant: 'brilliant', amazin: 'amazing', fantasic: 'fantastic',
  spectacluar: 'spectacular', spectaclar: 'spectacular', unlukcy: 'unlucky', unlucy: 'unlucky',
  agian: 'again', becuase: 'because', untill: 'until', wich: 'which', whcih: 'which',
  shoot: 'shoot', ballll: 'ball', bal: 'ball', balll: 'ball', ovr: 'over', ovrs: 'overs',
  runs: 'runs', rns: 'runs', ruun: 'run', ruuns: 'runs', singel: 'single', doubel: 'double',
  tripel: 'triple', frist: 'first', secnd: 'second', lenght: 'length', strenght: 'strength',
  catch: 'catch', cathc: 'catch', droped: 'dropped', droppd: 'dropped', misfeild: 'misfield', misfeld: 'misfield',
}

// Entries that map to themselves only reserve the word so it is never "corrected" elsewhere.
const CHANGES = Object.fromEntries(Object.entries(FIXES).filter(([wrong, right]) => wrong !== right))

function matchCase(original: string, fixed: string) {
  if (original.length > 1 && original === original.toUpperCase()) return fixed.toUpperCase()
  if (original[0] === original[0].toUpperCase() && original[0] !== original[0].toLowerCase()) {
    return fixed[0].toUpperCase() + fixed.slice(1)
  }
  return fixed
}

/** Corrects known misspellings, tidies spaces and capitalises the first letter. */
export function autoCorrect(text: string): string {
  const fixed = text
    .replace(/[A-Za-z']+/g, (word) => {
      const right = CHANGES[word.toLowerCase()]
      return right ? matchCase(word, right) : word
    })
    .replace(/\s{2,}/g, ' ')
    .replace(/\s+([,.!?])/g, '$1')
    .trim()
  return fixed ? fixed[0].toUpperCase() + fixed.slice(1) : fixed
}
