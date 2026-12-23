import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { z } from 'zod'
import { api } from '../../api/client'
import type { Player, Team, Tournament } from '../../api/types'
import { Alert, Button, Card, Check, Field, Select, outline, small } from '../../components/ui'
import Modal from '../../components/Modal'
import { canBowl } from '../../api/bowling'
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

function Squad({ tournament }: { tournament: Tournament }) {
  const teams = useTeams(tournament.id)
  const [teamId, setTeamId] = useState<number>()
  // undefined: team form closed; null: adding a team
  const [teamForm, setTeamForm] = useState<Team | null>()
  const [player, setPlayer] = useState<Player | null>(null)
  // The Add player form is opened with a button, so selecting a team shows only its squad.
  const [addingPlayers, setAddingPlayers] = useState(false)
  // While a new team is being created the previous team's squad and player form are hidden.
  const creating = teamForm === null
  const team = teams.data?.find((t) => t.id === teamId) ?? teams.data?.[0]
  const players = useQuery({
    queryKey: ['players', team?.id],
    queryFn: () => api<Player[]>(`/api/teams/${team!.id}/players`),
    enabled: !!team,
  })
  const removePlayer = useSave(() => setPlayer(null))
  const removeTeam = useSave(() => setTeamId(undefined))
  const error = teams.error ?? players.error ?? removePlayer.error ?? removeTeam.error

  const select = (id: number) => {
    setTeamId(id)
    setPlayer(null)
    setAddingPlayers(false)
    removeTeam.reset()
    removePlayer.reset()
  }

  return (
    <>
      {error && <Alert>{error.message}</Alert>}
      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-[260px_1fr_340px]">
        <Card>
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-base font-bold">Teams</h2>
            <Button type="button" className={small} onClick={() => setTeamForm(null)}>+ New team</Button>
          </div>
          {teams.data?.length === 0 && <p className="text-slate-500">No teams yet.</p>}
          {teams.data?.map((t) => (
            <button key={t.id} onClick={() => select(t.id)} aria-pressed={!creating && t.id === team?.id}
              className={`mb-2 w-full cursor-pointer rounded-lg border-2 p-2 font-semibold ${!creating && t.id === team?.id ? 'border-emerald-700 bg-emerald-50' : 'border-slate-200'}`}>
              {t.name}
            </button>
          ))}
        </Card>

        <Card>
          {creating ? (
            <p className="text-slate-500">Fill in the new team's details, then save. You can add its players right after.</p>
          ) : team ? (
            <>
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-base font-bold">
                  {team.name} players ({players.data?.length ?? 0})
                  <span className="ml-2 text-xs font-normal text-slate-500">{players.data?.filter(canBowl).length ?? 0} can bowl</span>
                </h2>
                <div className="flex gap-2">
                  {!addingPlayers && <Button type="button" className={small} onClick={() => setAddingPlayers(true)}>+ Add player</Button>}
                  <Button type="button" className={`${outline} ${small}`} onClick={() => setTeamForm(team)}>Edit team</Button>
                  <Button type="button" className={`${outline} ${small}`}
                    onClick={() => window.confirm(`Delete ${team.name} and all its players? This cannot be undone.`)
                      && removeTeam.mutate({ path: `/api/teams/${team.id}`, method: 'DELETE' })}>
                    Delete team
                  </Button>
                </div>
              </div>
              <Table heads={['Name', 'Role', '']} rows={players.data?.length ?? 0} empty="No players yet. A match needs at least 11 per team.">
                {players.data?.map((p) => (
                  <tr key={p.id}>
                    <td>{p.name}</td>
                    <td>{ROLES[p.role]}{(p.role === 'BATTER' || p.role === 'WICKET_KEEPER') && p.canBowl ? ' · bowls' : ''}</td>
                    <td>
                      <RowActions name={p.name} onEdit={() => { setPlayer(p); setAddingPlayers(true) }}
                        onDelete={() => removePlayer.mutate({ path: `/api/players/${p.id}`, method: 'DELETE' })} />
                    </td>
                  </tr>
                ))}
              </Table>
            </>
          ) : <p className="text-slate-500">Add a team to start building squads.</p>}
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
          {team && !creating && (addingPlayers || player) && (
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
