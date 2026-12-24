import { useState } from 'react'
import { api } from '../../api/client'
import type { Innings, Match, PlayingXi } from '../../api/types'
import { bowlersNeeded, canBowl } from '../../api/bowling'
import { useSave } from '../../api/hooks'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Select, outline } from '../../components/ui'
import { AdditionalPlayerButton } from './AdditionalPlayer'
import CancelMatchButton from './CancelMatch'
import type { Side } from './useMatchData'

type Sides = readonly [Side, Side]

const choice = (on: boolean) =>
  `cursor-pointer rounded-lg border-2 p-3 font-semibold ${on ? 'border-accent bg-accent/15 text-accent' : 'border-line bg-surface'}`

function Toss({ match, onDone }: { match: Match; onDone: () => void }) {
  const [winner, setWinner] = useState(match.tossWinnerTeamId)
  const [decision, setDecision] = useState(match.tossDecision)
  const save = useSave(onDone)

  return (
    <Card className="mx-auto max-w-xl">
      {save.error && <Alert>{save.error.message}</Alert>}
      <h2 className="mb-2 text-base font-bold">Who won the toss?</h2>
      <div className="grid grid-cols-2 gap-3">
        {[[match.team1Id, match.team1Name], [match.team2Id, match.team2Name]].map(([id, name]) => (
          <button key={id} type="button" aria-pressed={winner === id} className={choice(winner === id)} onClick={() => setWinner(id as number)}>{name}</button>
        ))}
      </div>
      <h2 className="mt-4 mb-2 text-base font-bold">Chose to</h2>
      <div className="grid grid-cols-2 gap-3">
        {(['BAT', 'BOWL'] as const).map((d) => (
          <button key={d} type="button" aria-pressed={decision === d} className={choice(decision === d)} onClick={() => setDecision(d)}>{d === 'BAT' ? 'Bat' : 'Bowl'}</button>
        ))}
      </div>
      <div className="mt-4 flex justify-end">
        <Button disabled={!winner || !decision || save.isPending}
          onClick={() => save.mutate({ path: `/api/matches/${match.id}/toss`, body: { winnerTeamId: winner, decision } })}>
          Save and continue
        </Button>
      </div>
    </Card>
  )
}

function ElevenPicker({ match, sides, xi, onBack, onDone }: { match: Match; sides: Sides; xi: PlayingXi; onBack: () => void; onDone: () => void }) {
  const initial = (side: Side) => (xi.defined ? side.players : side.squad.slice(0, 11)).map((p) => p.id)
  const [picked, setPicked] = useState(() => [initial(sides[0]), initial(sides[1])])
  const save = useSave(onDone)
  const toggle = (team: number, id: number) =>
    setPicked((all) => all.map((ids, i) => (i !== team ? ids : ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id])))

  return (
    <>
      {save.error && <Alert>{save.error.message}</Alert>}
      <div className="grid grid-cols-1 items-start gap-4 md:grid-cols-2">
        {sides.map((side, team) => (
          <Card key={side.id}>
            <div className="mb-2 flex items-center justify-between">
              <h2 className="text-base font-bold">{side.name}</h2>
              <span className={`rounded-full px-2 py-0.5 text-xs font-bold ${picked[team].length === 11 ? 'bg-accent/20 text-accent' : 'bg-warn/15 text-amber-700'}`}>
                {picked[team].length} / 11 selected
              </span>
            </div>
            {side.squad.map((p) => (
              <label key={p.id} className="mb-1 flex items-center gap-2 rounded-lg border border-line px-3 py-2">
                <input type="checkbox" className="size-4 accent-green-700" checked={picked[team].includes(p.id)} onChange={() => toggle(team, p.id)} />
                <span className="flex-1">{p.name}</span>
                {canBowl(p) && <span className="rounded-full bg-accent/15 px-2 text-xs font-semibold text-accent">bowls</span>}
              </label>
            ))}
            {picked[team].length === 11 && (
              <BowlerWarning match={match} team={side.name} bowlers={side.squad.filter((p) => picked[team].includes(p.id) && canBowl(p)).length} />
            )}
            {side.squad.length < 11 && <p className="text-amber-700">This team needs at least 11 players. An admin can add them.</p>}
          </Card>
        ))}
      </div>
      <div className="mt-3 flex justify-between">
        <Button type="button" className={outline} onClick={onBack}>Back</Button>
        <Button disabled={picked.some((ids) => ids.length !== 11) || save.isPending}
          onClick={() => save.mutate({ path: `/api/matches/${match.id}/playing-xi`, method: 'PUT', body: { team1PlayerIds: picked[0], team2PlayerIds: picked[1] } })}>
          Save and continue
        </Button>
      </div>
    </>
  )
}

/** A side with too few bowlers would leave the match stuck part way through an innings. */
function BowlerWarning({ match, team, bowlers }: { match: Match; team: string; bowlers: number }) {
  const needed = bowlersNeeded(match.currentOvers, match.maxOversPerBowler, match.consecutiveOverRestriction)
  if (bowlers >= needed) return null
  return (
    <p role="alert" className="mt-2 mb-2 rounded-lg bg-warn/15 px-3 py-2 text-amber-700">
      {team} has {bowlers} {bowlers === 1 ? 'player' : 'players'} who can bowl but needs at least {needed} under these match rules.
      Add a bowler, or tick "Can also bowl" for a batter or keeper.
    </p>
  )
}

/** Starts an innings: openers and first bowler. `batting` is fixed after the first innings. */
export function Openers({ match, sides, xi, inningsNumber, batting, onBack }: {
  match: Match; sides: Sides; xi: PlayingXi; inningsNumber: number; batting?: number; onBack?: () => void
}) {
  const [chosenBatting, setBatting] = useState(batting ?? match.team1Id)
  const [striker, setStriker] = useState('')
  const [nonStriker, setNonStriker] = useState('')
  const [bowler, setBowler] = useState('')
  const battingId = batting ?? chosenBatting
  const bat = sides.find((s) => s.id === battingId)!
  const bowl = sides.find((s) => s.id !== battingId)!
  const bowlers = bowl.players.filter(canBowl)
  const queryClient = useQueryClient()

  const start = useMutation({
    mutationFn: async () => {
      const innings = await api<Innings>(`/api/matches/${match.id}/innings`, {
        method: 'POST',
        body: { inningsNumber, battingTeamId: bat.id, bowlingTeamId: bowl.id, strikerId: Number(striker), nonStrikerId: Number(nonStriker) },
      })
      // If this fails the console asks for the bowler again, so the innings is not lost.
      await api(`/api/innings/${innings.id}/bowler`, { method: 'PUT', body: { bowlerId: Number(bowler) } }).catch(() => {})
    },
    onSettled: () => queryClient.invalidateQueries(),
  })

  const options = (players: { id: number; name: string }[], exclude = '') => (
    <>
      <option value="">Choose a player</option>
      {players.filter((p) => String(p.id) !== exclude).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
    </>
  )

  return (
    <Card className="mx-auto max-w-xl">
      {start.error && <Alert>{start.error.message}</Alert>}
      <h2 className="mb-3 text-base font-bold">Innings {inningsNumber}</h2>
      {batting ? <p className="mb-3">{bat.name} bat, {bowl.name} bowl.</p> : (
        <Select label="Batting first" value={battingId} onChange={(e) => { setBatting(Number(e.target.value)); setStriker(''); setNonStriker(''); setBowler('') }}>
          {sides.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
        </Select>
      )}
      <Select label="Striker" value={striker} onChange={(e) => setStriker(e.target.value)}>{options(bat.players, nonStriker)}</Select>
      <Select label="Non-striker" value={nonStriker} onChange={(e) => setNonStriker(e.target.value)}>{options(bat.players, striker)}</Select>
      <div className="-mt-1 mb-3">
        <AdditionalPlayerButton match={match} side={bat} xi={xi} unavailableIds={[striker, nonStriker].filter(Boolean).map(Number)}
          onAdded={(id) => (striker ? setNonStriker(String(id)) : setStriker(String(id)))} />
      </div>
      <Select label="Opening bowler" value={bowler} onChange={(e) => setBowler(e.target.value)}>{options(bowlers)}</Select>
      <div className="-mt-1 mb-3">
        <AdditionalPlayerButton match={match} side={bowl} xi={xi} bowlersOnly unavailableIds={[Number(bowler)].filter(Boolean)}
          onAdded={(id) => setBowler(String(id))} />
      </div>
      <BowlerWarning match={match} team={bowl.name} bowlers={bowlers.length} />
      <div className="flex justify-between">
        {onBack ? <Button type="button" className={outline} onClick={onBack}>Back</Button> : <span />}
        <Button disabled={!striker || !nonStriker || !bowler || start.isPending} onClick={() => start.mutate()}>Start innings</Button>
      </div>
    </Card>
  )
}

export default function Setup({ match, sides, xi }: { match: Match; sides: Sides; xi: PlayingXi }) {
  const [step, setStep] = useState(() => (!match.tossWinnerTeamId ? 0 : !xi.defined ? 1 : 2))
  const other = match.tossWinnerTeamId === match.team1Id ? match.team2Id : match.team1Id
  const battingFirst = match.tossWinnerTeamId
    ? (match.tossDecision === 'BAT' ? match.tossWinnerTeamId : other)
    : undefined

  return (
    <>
      <ol className="mb-4 flex gap-3">
        {['1. Toss', '2. Playing XI', '3. Openers and bowler'].map((label, i) => (
          <li key={label} className={`flex-1 border-t-4 pt-1 font-semibold ${i <= step ? 'border-accent text-accent' : 'border-line-strong text-muted'}`}>{label}</li>
        ))}
      </ol>
      {step === 0 && <Toss match={match} onDone={() => setStep(1)} />}
      {step === 1 && <ElevenPicker match={match} sides={sides} xi={xi} onBack={() => setStep(0)} onDone={() => setStep(2)} />}
      {step === 2 && <Openers match={match} sides={sides} xi={xi} inningsNumber={1} batting={battingFirst} onBack={() => setStep(1)} />}
      <div className="mx-auto mt-4 max-w-xl"><CancelMatchButton match={match} /></div>
    </>
  )
}
