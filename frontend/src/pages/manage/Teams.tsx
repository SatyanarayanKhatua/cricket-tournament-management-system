import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { z } from 'zod'
import { api } from '../../api/client'
import type { Player, Team, Tournament } from '../../api/types'
import { Alert, Button, Card, Check, Field, Select, outline, small } from '../../components/ui'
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

function PlayerForm({ teamId, editing, onDone }: { teamId: number; editing: Player | null; onDone: () => void }) {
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
  })
  // Bowlers and all rounders always bowl; for the others it is a choice.
  const role = useWatch({ control, name: 'role' })
  const optional = !['BOWLER', 'ALL_ROUNDER'].includes(role)
  const submit = handleSubmit((values) => {
    const body = { ...values, canBowl: optional && values.canBowl }
    return save.mutate(editing
      ? { path: `/api/players/${editing.id}`, method: 'PUT', body }
      : { path: `/api/teams/${teamId}/players`, body })
  })

  // Keep a style saved through the API that is not in the list above.
  const current = editing?.bowlingStyle
  const styles = current && !BOWLING[current] ? { ...BOWLING, [current]: current } : BOWLING

  return (
    <Panel title={editing ? 'Edit player' : 'Add player'} onCancel={editing ? onDone : undefined}>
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
    </Panel>
  )
}

function Squad({ tournament }: { tournament: Tournament }) {
  const teams = useTeams(tournament.id)
  const [teamId, setTeamId] = useState<number>()
  // undefined: team form closed; null: adding a team
  const [teamForm, setTeamForm] = useState<Team | null>()
  const [player, setPlayer] = useState<Player | null>(null)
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
            <button key={t.id} onClick={() => select(t.id)} aria-pressed={t.id === team?.id}
              className={`mb-2 w-full cursor-pointer rounded-lg border-2 p-2 font-semibold ${t.id === team?.id ? 'border-emerald-700 bg-emerald-50' : 'border-slate-200'}`}>
              {t.name}
            </button>
          ))}
        </Card>

        <Card>
          {team ? (
            <>
              <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-base font-bold">
                  {team.name} players ({players.data?.length ?? 0})
                  <span className="ml-2 text-xs font-normal text-slate-500">{players.data?.filter(canBowl).length ?? 0} can bowl</span>
                </h2>
                <div className="flex gap-2">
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
                      <RowActions name={p.name} onEdit={() => setPlayer(p)}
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
              onDone={(saved) => { if (saved) select(saved.id); setTeamForm(undefined) }} />
          )}
          {team && <PlayerForm key={`${team.id}-${player?.id ?? 'new'}`} teamId={team.id} editing={player} onDone={() => setPlayer(null)} />}
        </div>
      </div>
    </>
  )
}

export default function Teams() {
  return <TournamentPicker>{(t) => <Squad tournament={t} />}</TournamentPicker>
}
