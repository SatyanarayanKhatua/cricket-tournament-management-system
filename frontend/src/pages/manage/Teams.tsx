import { zodResolver } from '@hookform/resolvers/zod'
import { useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { Link } from 'react-router-dom'
import { z } from 'zod'
import { api } from '../../api/client'
import type { Player, Team, Tournament } from '../../api/types'
import { Alert, Button, Card, Check, Field, Select, outline, small } from '../../components/ui'
import Modal from '../../components/Modal'
import { canBowl } from '../../api/bowling'
import { useT } from '../../i18n/text'
import { parsePlayerList, type Role } from './playerList'
import { text } from './schemas'
import { useSave, useTeams } from '../../api/hooks'
import { Panel, RowActions, Table, TournamentPicker } from './shared'

const ROLES = { BATTER: 'Batter', BOWLER: 'Bowler', ALL_ROUNDER: 'All rounder', WICKET_KEEPER: 'Wicket keeper' }
const BATTING = { RIGHT_HAND: 'Right hand', LEFT_HAND: 'Left hand' }
const BOWLING: Record<string, string> = {
  RIGHT_ARM_FAST: 'Right arm fast', RIGHT_ARM_MEDIUM: 'Right arm medium', RIGHT_ARM_OFF_SPIN: 'Right arm off spin',
  RIGHT_ARM_LEG_SPIN: 'Right arm leg spin', LEFT_ARM_FAST: 'Left arm fast', LEFT_ARM_MEDIUM: 'Left arm medium',
  LEFT_ARM_SPIN: 'Left arm spin',
}

const MIN_SQUAD = 11

const options = (map: Record<string, string>) =>
  Object.entries(map).map(([value, label]) => <option key={value} value={value}>{label}</option>)

const teamSchema = z.object({ name: text('Name', 100), shortName: text('Short name', 10), homeCity: text('Home city') })

function TeamForm({ tournamentId, editing, onDone }: { tournamentId: number; editing: Team | null; onDone: (team?: Team) => void }) {
  const { register, handleSubmit, reset, formState: { errors } } = useForm({
    resolver: zodResolver(teamSchema),
    defaultValues: { name: editing?.name ?? '', shortName: editing?.shortName ?? '', homeCity: editing?.homeCity ?? '' },
  })
  const save = useSave<Team>((team) => {
    reset()
    onDone(team)
  })
  const submit = handleSubmit((body) =>
    save.mutate(editing
      ? { path: `/api/teams/${editing.id}`, method: 'PUT', body }
      : { path: `/api/tournaments/${tournamentId}/teams`, body }))

  return (
    <Panel title={editing ? 'Edit team' : 'New team'} onCancel={() => onDone()}>
      <form onSubmit={submit} noValidate>
        {save.error && <Alert>{save.error.message}</Alert>}
        <Field label="Team name" error={errors.name?.message} {...register('name')} />
        <Field label="Short name" error={errors.shortName?.message} {...register('shortName')} />
        <Field label="Home city" error={errors.homeCity?.message} {...register('homeCity')} />
        <Button className="w-full" disabled={save.isPending}>Save team</Button>
      </form>
    </Panel>
  )
}

const playerSchema = z.object({ name: text('Name', 100), role: z.string(), battingStyle: z.string(), bowlingStyle: z.string(), canBowl: z.boolean() })

function PlayerForm({ teamId, editing, count, onDone, onClose }: {
  teamId: number; editing: Player | null; count: number; onDone: () => void; onClose: () => void
}) {
  const [confirming, setConfirming] = useState(false)
  const closeAfterSave = useRef(false)
  const { register, handleSubmit, reset, getValues, control, formState: { errors } } = useForm({
    resolver: zodResolver(playerSchema),
    defaultValues: {
      name: editing?.name ?? '',
      role: editing?.role ?? 'BATTER',
      battingStyle: editing?.battingStyle ?? 'RIGHT_HAND',
      bowlingStyle: editing?.bowlingStyle ?? '',
      canBowl: editing?.canBowl ?? false,
    },
  })
  const save = useSave(() => {
    // Role and styles stay selected, which speeds up entering a whole squad.
    reset({ ...getValues(), name: '', canBowl: false })
    onDone()
    if (closeAfterSave.current) onClose()
    closeAfterSave.current = false
  })
  // Bowlers and all rounders always bowl; for the others it is a choice.
  const role = useWatch({ control, name: 'role' })
  const typedName = (useWatch({ control, name: 'name' }) ?? '').trim()
  const optional = !['BOWLER', 'ALL_ROUNDER'].includes(role)
  const submit = handleSubmit((values) => {
    const body = { ...values, canBowl: optional && values.canBowl }
    return save.mutate(editing
      ? { path: `/api/players/${editing.id}`, method: 'PUT', body }
      : { path: `/api/teams/${teamId}/players`, body })
  })

  const unsaved = !editing && typedName !== ''
  const total = count + (unsaved ? 1 : 0)
  const saveAndClose = () => {
    setConfirming(false)
    closeAfterSave.current = true
    submit()
  }

  // Keep a style saved through the API that is not in the list above.
  const current = editing?.bowlingStyle
  const styles = current && !BOWLING[current] ? { ...BOWLING, [current]: current } : BOWLING

  return (
    <Panel title={editing ? 'Edit player' : 'Add player'} onCancel={editing ? onDone : () => setConfirming(true)}
      cancelLabel={editing ? 'Cancel' : 'Close'}>
      <form onSubmit={submit} noValidate>
        {save.error && <Alert>{save.error.message}</Alert>}
        <Field label="Player name" error={errors.name?.message} {...register('name')} />
        <Select label="Role" {...register('role')}>{options(ROLES)}</Select>
        {optional && <Check label="Can also bowl" {...register('canBowl')} />}
        <Select label="Batting style" {...register('battingStyle')}>{options(BATTING)}</Select>
        <Select label="Bowling style" {...register('bowlingStyle')}>
          <option value="">None</option>
          {options(styles)}
        </Select>
        <Button className="w-full" disabled={save.isPending}>Save player</Button>
      </form>

      {confirming && (
        <Modal title="Close Add player?" hideClose onClose={() => setConfirming(false)}>
          {unsaved && (
            <Alert>You typed a player (“{typedName}”) that has not been saved yet.</Alert>
          )}
          {count < MIN_SQUAD || (unsaved && total < MIN_SQUAD) ? (
            <Alert>
              This team has {unsaved ? `${count} saved player${count === 1 ? '' : 's'}` : `${count} player${count === 1 ? '' : 's'}`}.
              A match needs at least {MIN_SQUAD} players per team. You can add more later with “+ Add player”.
            </Alert>
          ) : (
            <p className="mb-3">This team has {count} players. You can add more later with “+ Add player”.</p>
          )}
          <div className="mt-4 flex flex-wrap justify-end gap-2">
            <Button type="button" className={outline} onClick={() => setConfirming(false)}>Cancel</Button>
            {unsaved ? (
              <>
                <Button type="button" className={outline} onClick={() => { reset({ ...getValues(), name: '' }); setConfirming(false); onClose() }}>
                  Discard &amp; close
                </Button>
                <Button type="button" onClick={saveAndClose}>Save &amp; close</Button>
              </>
            ) : (
              <Button type="button" onClick={() => { setConfirming(false); onClose() }}>Close</Button>
            )}
          </div>
        </Modal>
      )}
    </Panel>
  )
}

/** Adds a whole squad from one box: one player per line, with an optional role after a dash. */
function BulkPlayers({ teamId, existing, onClose }: { teamId: number; existing: string[]; onClose: () => void }) {
  const t = useT()
  const queryClient = useQueryClient()
  const [list, setList] = useState('')
  const [role, setRole] = useState<Role>('BATTER')
  const [busy, setBusy] = useState(false)
  const [result, setResult] = useState<{ added: number; skipped: string[] }>()
  const [error, setError] = useState<string>()
  const parsed = parsePlayerList(list, role, existing)

  const add = async () => {
    setBusy(true); setError(undefined); setResult(undefined)
    let added = 0
    try {
      for (const p of parsed.players) {
        await api(`/api/teams/${teamId}/players`, {
          method: 'POST',
          body: { name: p.name, role: p.role, battingStyle: 'RIGHT_HAND', bowlingStyle: '', canBowl: false },
        })
        added++
      }
      setList('')
      setResult({ added, skipped: parsed.skipped })
    } catch (e) {
      setError(`${added} added, then: ${(e as Error).message}`)
    } finally {
      await queryClient.invalidateQueries({ queryKey: ['players', teamId] })
      setBusy(false)
    }
  }

  return (
    <Panel title="Paste players" onCancel={onClose} cancelLabel="Close">
      <p className="mb-2 text-sm text-soft">{t('bulk.help')}</p>
      {error && <Alert>{error}</Alert>}
      {result && (
        <p className="mb-2 font-semibold text-accent" role="status">
          {t('bulk.done', { n: result.added })}
          {result.skipped.length > 0 && ' ' + t('bulk.skipped', { names: result.skipped.join(', ') })}
        </p>
      )}
      <textarea aria-label="Players, one per line" rows={10} value={list} onChange={(e) => { setList(e.target.value); setResult(undefined) }}
        placeholder={'Rohan Das\nAman Roy - Bowler\nSagar Nayak - Keeper'}
        className="mb-3 w-full rounded-lg border border-line-strong px-3 py-2 text-base sm:text-sm" />
      <Select label="Role when none is written" value={role} onChange={(e) => setRole(e.target.value as Role)}>{options(ROLES)}</Select>
      {parsed.tooLong.length > 0 && <Alert>Too long (100 characters at most): {parsed.tooLong.join(', ')}</Alert>}
      <p className="mb-2 text-sm text-muted">{t('bulk.count', { n: parsed.players.length })}</p>
      <Button className="w-full" disabled={busy || parsed.players.length === 0} onClick={add}>
        {busy ? 'Adding…' : `Add ${parsed.players.length} player${parsed.players.length === 1 ? '' : 's'}`}
      </Button>
    </Panel>
  )
}

/** "7 / 11" in amber until the squad is big enough for a match, then green. */
function SquadCount({ count }: { count: number }) {
  const t = useT()
  const ready = count >= MIN_SQUAD
  return (
    <span className={`rounded-full px-2 py-0.5 text-xs font-bold ${ready ? 'bg-accent/20 text-accent' : 'bg-warn/15 text-amber-700'}`}>
      {ready ? `${count} · ${t('teams.ready')}` : `${count} / ${MIN_SQUAD} · ${t('teams.needMore', { n: MIN_SQUAD - count })}`}
    </span>
  )
}

function Squad({ tournament }: { tournament: Tournament }) {
  const t = useT()
  const teams = useTeams(tournament.id)
  const [teamId, setTeamId] = useState<number>()
  // undefined: team form closed; null: adding a team
  const [teamForm, setTeamForm] = useState<Team | null>()
  const [player, setPlayer] = useState<Player | null>(null)
  // The Add player form is opened with a button, so selecting a team shows only its squad.
  const [addingPlayers, setAddingPlayers] = useState(false)
  const [pasting, setPasting] = useState(false)
  // While a new team is being created the previous team's squad and player form are hidden.
  const creating = teamForm === null
  const team = teams.data?.find((t) => t.id === teamId) ?? teams.data?.[0]
  const players = useQuery({
    queryKey: ['players', team?.id],
    queryFn: () => api<Player[]>(`/api/teams/${team!.id}/players`),
    enabled: !!team,
  })
  // How many players each team has, so every team can show whether it is ready for a match.
  const counts = useQueries({
    queries: (teams.data ?? []).map((tm) => ({
      queryKey: ['players', tm.id],
      queryFn: () => api<Player[]>(`/api/teams/${tm.id}/players`),
    })),
  })
  const countOf = (id: number) => counts[(teams.data ?? []).findIndex((tm) => tm.id === id)]?.data?.length
  const allReady = (teams.data?.length ?? 0) >= 2 && (teams.data ?? []).every((tm) => (countOf(tm.id) ?? 0) >= MIN_SQUAD)
  const removePlayer = useSave(() => setPlayer(null))
  const removeTeam = useSave(() => setTeamId(undefined))
  const error = teams.error ?? players.error ?? removePlayer.error ?? removeTeam.error

  const select = (id: number) => {
    setTeamId(id)
    setPlayer(null)
    setAddingPlayers(false)
    setPasting(false)
    removeTeam.reset()
    removePlayer.reset()
  }

  return (
    <>
      {error && <Alert>{error.message}</Alert>}
      {allReady && (
        <Link to={`/manage/matches?tournament=${tournament.id}`}
          className="mb-4 block rounded-xl bg-accent px-4 py-3 text-center font-bold text-white shadow-sm hover:brightness-110">
          {t('teams.next')}
        </Link>
      )}
      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-[260px_1fr_340px]">
        <Card>
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-base font-bold">Teams</h2>
            <Button type="button" className={small} onClick={() => setTeamForm(null)}>+ New team</Button>
          </div>
          {teams.data?.length === 0 && <p className="text-muted">No teams yet.</p>}
          {teams.data?.map((tm) => (
            <button key={tm.id} onClick={() => select(tm.id)} aria-pressed={!creating && tm.id === team?.id}
              className={`mb-2 w-full cursor-pointer rounded-lg border-2 p-2 font-semibold ${!creating && tm.id === team?.id ? 'border-accent bg-accent/15' : 'border-line'}`}>
              <span className="block">{tm.name}</span>
              {countOf(tm.id) != null && <span className="mt-1 inline-block"><SquadCount count={countOf(tm.id)!} /></span>}
            </button>
          ))}
        </Card>

        <Card>
          {creating ? (
            <p className="text-muted">Fill in the new team's details, then save. You can add its players right after.</p>
          ) : team ? (
            <>
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-base font-bold">
                  {team.name} players ({players.data?.length ?? 0})
                  <span className="ml-2 text-xs font-normal text-muted">{players.data?.filter(canBowl).length ?? 0} can bowl</span>
                  <span className="ml-2"><SquadCount count={players.data?.length ?? 0} /></span>
                </h2>
                <div className="flex gap-2">
                  {!addingPlayers && !pasting && <Button type="button" className={small} onClick={() => setAddingPlayers(true)}>+ Add player</Button>}
                  {!pasting && <Button type="button" className={small} onClick={() => { setPasting(true); setAddingPlayers(false); setPlayer(null) }}>Paste players</Button>}
                  <Button type="button" className={`${outline} ${small}`} onClick={() => setTeamForm(team)}>Edit team</Button>
                  <Button type="button" className={`${outline} ${small}`}
                    onClick={() => window.confirm(`Delete ${team.name} and all its players? This cannot be undone.`)
                      && removeTeam.mutate({ path: `/api/teams/${team.id}`, method: 'DELETE' })}>
                    Delete team
                  </Button>
                </div>
              </div>
              {players.data?.length === 0 && <p className="mb-3 rounded-lg bg-accent/10 px-3 py-2">{t('teams.firstPlayers')}</p>}
              <Table heads={['Name', 'Role', '']} rows={players.data?.length ?? 0} empty="No players yet. A match needs at least 11 per team.">
                {players.data?.map((p) => (
                  <tr key={p.id}>
                    <td>{p.name}</td>
                    <td>{ROLES[p.role]}{(p.role === 'BATTER' || p.role === 'WICKET_KEEPER') && p.canBowl ? ' · bowls' : ''}</td>
                    <td>
                      <RowActions name={p.name} onEdit={() => { setPlayer(p); setAddingPlayers(true); setPasting(false) }}
                        onDelete={() => removePlayer.mutate({ path: `/api/players/${p.id}`, method: 'DELETE' })} />
                    </td>
                  </tr>
                ))}
              </Table>
            </>
          ) : <p className="text-muted">Add a team to start building squads.</p>}
        </Card>

        <div className="flex flex-col gap-4">
          {teamForm !== undefined && (
            <TeamForm key={teamForm?.id ?? 'new'} tournamentId={tournament.id} editing={teamForm}
              onDone={(saved) => {
                const isNew = teamForm === null
                if (saved) select(saved.id)
                // A brand new team has no players, so go straight to adding them.
                if (saved && isNew) setAddingPlayers(true)
                setTeamForm(undefined)
              }} />
          )}
          {team && !creating && pasting && (
            <BulkPlayers key={team.id} teamId={team.id} existing={players.data?.map((p) => p.name) ?? []} onClose={() => setPasting(false)} />
          )}
          {team && !creating && !pasting && (addingPlayers || player) && (
            <PlayerForm key={`${team.id}-${player?.id ?? 'new'}`} teamId={team.id} editing={player}
              count={players.data?.length ?? 0} onDone={() => setPlayer(null)} onClose={() => setAddingPlayers(false)} />
          )}
        </div>
      </div>
    </>
  )
}

export default function Teams() {
  return <TournamentPicker>{(t) => <Squad tournament={t} />}</TournamentPicker>
}
