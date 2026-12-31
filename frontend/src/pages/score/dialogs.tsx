import { useQuery } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'
import { api } from '../../api/client'
import { useSave } from '../../api/hooks'
import type { BowlerFigures, Innings, Match, Player } from '../../api/types'
import Modal from '../../components/Modal'
import { Alert, Button, Field, Select, outline } from '../../components/ui'
import {
  DISMISSALS, allowedDismissals, crossedForRunOut, needsFielder, strikerOnly,
  type Dismissal, type Extras, type WicketDetails,
} from './delivery'
import { useT } from '../../i18n/text'
import { overs, type Side } from './useMatchData'

const choice = (on: boolean) =>
  `cursor-pointer rounded-lg border-2 p-2 font-semibold ${on ? 'border-accent bg-accent/15 text-accent' : 'border-line'}`

export function WicketDialog({ innings, extras, fielders, substituteFielders = [], pending, error, onClose, onConfirm }: {
  innings: Innings; extras: Extras; fielders: Player[]; pending: boolean; error: Error | null
  /** Squad members outside the playing XI; any of them may field as a substitute. */
  substituteFielders?: Player[]
  onClose: () => void; onConfirm: (wicket: WicketDetails) => void
}) {
  const allowed = allowedDismissals(extras, innings.freeHit)
  const [type, setType] = useState<Dismissal>(allowed[0])
  const [out, setOut] = useState(String(innings.strikerId))
  const [fielder, setFielder] = useState('')
  const [runs, setRuns] = useState('0')
  const [end, setEnd] = useState<'STRIKER_END' | 'NON_STRIKER_END'>('STRIKER_END')

  const runOut = type === 'RUN_OUT'
  const dismissed = strikerOnly(type) ? innings.strikerId! : Number(out)
  const completed = runOut ? Number(runs) : 0
  // The next batter is chosen after the wicket is recorded, so viewers see it straight away.
  const incomplete = needsFielder(type) && !fielder

  const confirm = () => onConfirm({
    runs: completed,
    fields: {
      wicket: true,
      dismissalType: type,
      dismissedPlayerId: dismissed,
      fielderId: needsFielder(type) ? Number(fielder) : undefined,
      ...(runOut && {
        runOutEnd: end,
        battersCrossed: crossedForRunOut(completed, end, dismissed === innings.strikerId),
      }),
    },
  })

  return (
    <Modal title="Wicket" onClose={onClose}>
      {error && <Alert>{error.message}</Alert>}
      <div className="mb-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
        {allowed.map((d) => (
          <button key={d} type="button" aria-pressed={type === d} className={choice(type === d)} onClick={() => setType(d)}>{DISMISSALS[d]}</button>
        ))}
      </div>
      <div className="grid gap-x-3 sm:grid-cols-2">
        {!strikerOnly(type) && (
          <Select label="Who is out?" value={out} onChange={(e) => setOut(e.target.value)}>
            <option value={innings.strikerId!}>{innings.strikerName} (striker)</option>
            <option value={innings.nonStrikerId!}>{innings.nonStrikerName}</option>
          </Select>
        )}
        {needsFielder(type) && (
          <Select label="Fielder" value={fielder} onChange={(e) => setFielder(e.target.value)}>
            <option value="">Choose a player</option>
            {fielders.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
            {substituteFielders.length > 0 && (
              <optgroup label="Other squad players (substitute fielders)">
                {substituteFielders.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
              </optgroup>
            )}
          </Select>
        )}
        {runOut && (
          <>
            <Select label="Wicket broken at" value={end} onChange={(e) => setEnd(e.target.value as typeof end)}>
              <option value="STRIKER_END">Striker's end</option>
              <option value="NON_STRIKER_END">Bowler's end</option>
            </Select>
            <Select label="Runs completed" value={runs} onChange={(e) => setRuns(e.target.value)}>
              {[0, 1, 2, 3].map((n) => <option key={n}>{n}</option>)}
            </Select>
          </>
        )}
      </div>
      <div className="flex justify-between">
        <Button type="button" className={outline} onClick={onClose}>Cancel</Button>
        <Button className="!bg-red-600 !text-white !shadow-none" disabled={incomplete || pending} onClick={confirm}>Confirm wicket</Button>
      </div>
    </Modal>
  )
}

/** Second step of a wicket: the scorer names the batter who walks in. */
export function NextBatterDialog({ innings, nextBatters, additional, onClose }: {
  innings: Innings; nextBatters: Player[]; onClose: () => void
  additional?: (onAdded: (playerId: number) => void) => ReactNode
}) {
  const save = useSave(onClose)
  // The next batter in the batting order is suggested; the scorer can pick anyone else.
  const [picked, setPicked] = useState<number | undefined>(nextBatters[0]?.id)

  return (
    <Modal title="Next batter" onClose={onClose}>
      <p className="mb-3 text-muted">The wicket is recorded. Choose the batter who comes in.</p>
      {save.error && <Alert>{save.error.message}</Alert>}
      {nextBatters.length === 0 && <Alert>No batter is left in the playing XI. Add an additional player.</Alert>}
      {nextBatters.map((p) => (
        <button key={p.id} type="button" aria-pressed={picked === p.id} onClick={() => setPicked(p.id)}
          className={`mb-2 flex w-full justify-between gap-2 text-left ${choice(picked === p.id)}`}>
          <span>{p.name}</span>
        </button>
      ))}
      {additional && <div className="mt-1">{additional(setPicked)}</div>}
      <div className="mt-3 flex justify-end">
        <Button disabled={!picked || save.isPending}
          onClick={() => save.mutate({ path: `/api/innings/${innings.id}/batter`, method: 'PUT', body: { batterId: picked } })}>
          Send in batter
        </Button>
      </div>
    </Modal>
  )
}

export function BowlerDialog({ innings, match, figures, additional, onClose }: {
  innings: Innings; match: Match; figures: BowlerFigures[]; onClose: () => void
  additional?: (onAdded: (playerId: number) => void) => ReactNode
}) {
  const save = useSave()
  const eligible = useQuery({
    queryKey: ['eligible', innings.id],
    queryFn: () => api<{ playerId: number; playerName: string }[]>(`/api/innings/${innings.id}/eligible-bowlers`),
    // Once a bowler is chosen the list no longer applies, so it must not reload.
    enabled: !save.isPending && !save.isSuccess,
    // The list changes every over, so an old copy must never be shown while the new one loads.
    gcTime: 0,
  })
  const [picked, setPicked] = useState<number>()

  return (
    <Modal title={innings.legalBalls ? 'Over complete' : 'Opening bowler'} onClose={onClose}>
      <p className="mb-3 text-muted">Choose the bowler. Only eligible bowlers are listed.</p>
      {(eligible.error ?? save.error) && <Alert>{(eligible.error ?? save.error)!.message}</Alert>}
      {eligible.data?.length === 0 && <Alert>No eligible bowler is left. Check the match rules and the playing XI.</Alert>}
      {eligible.data?.map((p) => {
        const f = figures.find((x) => x.bowlerId === p.playerId)
        const left = match.maxOversPerBowler == null ? null : match.maxOversPerBowler - Math.floor((f?.legalBalls ?? 0) / 6)
        return (
          <button key={p.playerId} type="button" aria-pressed={picked === p.playerId} onClick={() => setPicked(p.playerId)}
            className={`mb-2 flex w-full justify-between gap-2 text-left ${choice(picked === p.playerId)}`}>
            <span>{p.playerName}</span>
            <span className="font-normal text-muted">
              {overs(f?.legalBalls ?? 0)}-{f?.runsConceded ?? 0}-{f?.wickets ?? 0}{left != null && ` · ${left} left`}
            </span>
          </button>
        )
      })}
      {additional && <div className="mt-1">{additional(setPicked)}</div>}
      <div className="mt-3 flex justify-end">
        <Button disabled={!picked || save.isPending}
          onClick={() => save.mutate({ path: `/api/innings/${innings.id}/bowler`, method: 'PUT', body: { bowlerId: picked } })}>
          Start over
        </Button>
      </div>
    </Modal>
  )
}

type Action = 'bowler' | 'retire' | 'substitute' | 'overs' | 'target'

export function MoreActions({ match, innings, sides, nextBatters, xiDefined, onClose }: {
  match: Match; innings: Innings; sides: readonly [Side, Side]; nextBatters: Player[]; xiDefined: boolean; onClose: () => void
}) {
  const t = useT()
  const [action, setAction] = useState<Action>()
  const [values, setValues] = useState<Record<string, string>>({})
  const save = useSave(onClose)
  const replacements = useQuery({
    queryKey: ['replacements', innings.id],
    queryFn: () => api<{ playerId: number; playerName: string }[]>(`/api/innings/${innings.id}/replacement-bowlers`),
    enabled: action === 'bowler' && !save.isPending && !save.isSuccess,
  })
  const set = (key: string) => (e: { target: { value: string } }) => setValues((v) => ({ ...v, [key]: e.target.value }))
  const value = (key: string, fallback = '') => values[key] ?? fallback

  const base = `/api/matches/${match.id}`
  const test = match.format === 'TEST'
  const post = (path: string, body?: unknown, method = 'POST') => save.mutate({ path, body, method })
  const confirmThen = (message: string, run: () => void) => window.confirm(message) && run()

  const menu: [string, () => void][] = [
    ...(!innings.bowlerSelectionRequired && innings.currentBowlerId != null
      ? [['Replace bowler', () => setAction('bowler')] as [string, () => void]] : []),
    ['Retire batter', () => setAction('retire')],
    ...(xiDefined ? [['Substitution', () => setAction('substitute')] as [string, () => void]] : []),
    ...(test ? [
      ['Declare innings', () => confirmThen('Declare this innings closed?', () => post(`${base}/innings/${innings.id}/declare`))],
      ['End session', () => post(`${base}/end-session`)],
      ['Next day', () => post(`${base}/next-day`)],
      ['Declare draw', () => confirmThen('End the match as a draw?', () => post(`${base}/draw`))],
    ] as [string, () => void][] : [
      ['Revise overs', () => setAction('overs')],
      ...(innings.inningsNumber === 2 ? [['Set revised target', () => setAction('target')] as [string, () => void]] : []),
    ] as [string, () => void][]),
  ]

  const team = sides.find((s) => String(s.id) === value('team', String(innings.battingTeamId)))!
  const bench = team.squad.filter((p) => !team.players.some((x) => x.id === p.id))
  const options = (players: Player[]) => (
    <>
      <option value="">Choose a player</option>
      {players.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
    </>
  )
  const submit = (label: string, disabled: boolean, run: () => void) => (
    <div className="mt-2 flex justify-between">
      <Button type="button" className={outline} onClick={() => { setAction(undefined); save.reset() }}>Back</Button>
      <Button disabled={disabled || save.isPending} onClick={run}>{label}</Button>
    </div>
  )

  return (
    <Modal title="More actions" onClose={onClose}>
      {save.error && <Alert>{save.error.message}</Alert>}
      {!action && (
        <>
          <div className="grid grid-cols-2 gap-2">
            {menu.map(([label, run]) => <button key={label} type="button" className={choice(false)} disabled={save.isPending} onClick={run}>{label}</button>)}
          </div>
        </>
      )}
      {action === 'bowler' && (
        <>
          <p className="mb-3 text-muted">
            For an injury or suspension: {innings.currentBowlerName} stops and someone else finishes the over.
            The part over counts towards both bowlers' limits.
          </p>
          {replacements.error && <Alert>{replacements.error.message}</Alert>}
          {replacements.data?.length === 0 && <Alert>No other bowler is eligible to finish this over.</Alert>}
          <Select label="New bowler" value={value('bowler')} onChange={set('bowler')}>
            <option value="">Choose a player</option>
            {replacements.data?.map((p) => <option key={p.playerId} value={p.playerId}>{p.playerName}</option>)}
          </Select>
          {submit('Replace bowler', !value('bowler'), () => post(`/api/innings/${innings.id}/bowler/replacement`, { bowlerId: Number(value('bowler')) }))}
        </>
      )}
      {action === 'retire' && (
        <>
          <Select label="Batter" value={value('batter', String(innings.strikerId))} onChange={set('batter')}>
            <option value={innings.strikerId!}>{innings.strikerName}</option>
            <option value={innings.nonStrikerId!}>{innings.nonStrikerName}</option>
          </Select>
          <Select label="Type" value={value('type', 'RETIRED_HURT')} onChange={set('type')}>
            <option value="RETIRED_HURT">Retired hurt (may return)</option>
            <option value="RETIRED_OUT">Retired out</option>
          </Select>
          <Select label="Next batter" value={value('next')} onChange={set('next')}>{options(nextBatters)}</Select>
          {submit('Retire batter', !value('next') && nextBatters.length > 0, () => post(`/api/innings/${innings.id}/retire`, {
            batterId: Number(value('batter', String(innings.strikerId))),
            type: value('type', 'RETIRED_HURT'),
            incomingBatterId: value('next') ? Number(value('next')) : undefined,
          }))}
        </>
      )}
      {action === 'substitute' && (
        <>
          <Select label="Team" value={team.id} onChange={(e) => setValues({ team: e.target.value })}>
            {sides.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </Select>
          <Select label="Going off" value={value('out')} onChange={set('out')}>{options(team.players)}</Select>
          <Select label="Coming on" value={value('in')} onChange={set('in')}>{options(bench)}</Select>
          <Select label="Reason" value={value('reason', 'INJURY')} onChange={set('reason')}>
            <option value="INJURY">Injury</option>
            <option value="CONCUSSION">Concussion</option>
            <option value="OTHER">Other</option>
          </Select>
          {submit('Substitute', !value('out') || !value('in'), () => post(`${base}/substitutions`, {
            teamId: team.id, outPlayerId: Number(value('out')), inPlayerId: Number(value('in')), reason: value('reason', 'INJURY'),
          }))}
        </>
      )}
      {action === 'overs' && (
        <>
          <Field label="Overs per team" type="number" min={1} hint={t('hint.reviseOvers')} value={value('overs', String(match.currentOvers ?? ''))} onChange={set('overs')} />
          <Field label="Reason" value={value('reason')} onChange={set('reason')} />
          {submit('Revise overs', !(Number(value('overs', String(match.currentOvers ?? ''))) > 0) || !value('reason').trim(),
            () => post(`${base}/overs`, { revisedOvers: Number(value('overs', String(match.currentOvers ?? ''))), reason: value('reason') }, 'PATCH'))}
        </>
      )}
      {action === 'target' && (
        <>
          <Field label="Target set by the umpires" type="number" min={1} hint={t('hint.revisedTarget')} value={value('target')} onChange={set('target')} />
          {submit('Set target', !(Number(value('target')) > 0), () => post(`${base}/revised-target`, { target: Number(value('target')) }, 'PATCH'))}
        </>
      )}
    </Modal>
  )
}
