import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { api } from '../../api/client'
import type { Match, Team, Tournament } from '../../api/types'
import { Alert, Button, Card, Check, Field, Select, outline } from '../../components/ui'
import { useT } from '../../i18n/text'
import { matchBody, matchSchema, oversError } from './schemas'
import { useSave, useTeams } from '../../api/hooks'
import { Panel, RowActions, Table, TournamentPicker } from './shared'

interface FormProps { tournament: Tournament; teams: Team[]; editing: Match | null; onDone: () => void }

function MatchForm({ tournament, teams, editing, onDone }: FormProps) {
  const t = useT()
  const { format } = tournament
  const test = format === 'TEST'
  const save = useSave(onDone)
  const { register, handleSubmit, setError, formState: { errors } } = useForm({
    resolver: zodResolver(matchSchema),
    defaultValues: {
      matchName: editing?.matchName ?? '',
      venue: editing?.venue ?? '',
      matchDateTime: editing?.matchDateTime.slice(0, 16) ?? '',
      team1Id: String(editing?.team1Id ?? ''),
      team2Id: String(editing?.team2Id ?? ''),
      scheduledOvers: String(editing ? editing.scheduledOvers ?? '' : { T20: 20, ODI: 50 }[format] ?? ''),
      scheduledDays: String(editing?.scheduledDays ?? 5),
      // Blank lets the server apply the standard limit for the format.
      maxOversPerBowler: String(editing?.maxOversPerBowler ?? ''),
      consecutiveOverRestriction: editing?.consecutiveOverRestriction ?? true,
      superOverEnabled: editing?.superOverEnabled ?? false,
      customRules: editing?.customRules ?? '',
    },
  })

  const submit = handleSubmit((values) => {
    const overs = oversError(format, values.scheduledOvers)
    if (overs) return setError('scheduledOvers', { message: overs })
    const body = matchBody(values, format)
    save.mutate(editing
      ? { path: `/api/matches/${editing.id}`, method: 'PUT', body }
      : { path: `/api/tournaments/${tournament.id}/matches`, body })
  })

  const teamOptions = (
    <>
      <option value="">Choose a team</option>
      {teams.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
    </>
  )

  return (
    <form onSubmit={submit} noValidate>
      {save.error && <Alert>{save.error.message}</Alert>}
      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
        <Panel title={editing ? `Edit ${editing.matchName}` : 'Match details'} onCancel={onDone}>
          <Field label="Match name" error={errors.matchName?.message} {...register('matchName')} />
          <div className="grid gap-x-3 sm:grid-cols-2">
            <Select label="Team 1" error={errors.team1Id?.message} {...register('team1Id')}>{teamOptions}</Select>
            <Select label="Team 2" error={errors.team2Id?.message} {...register('team2Id')}>{teamOptions}</Select>
          </div>
          <Field label="Venue" error={errors.venue?.message} {...register('venue')} />
          <Field label="Date and time" type="datetime-local" error={errors.matchDateTime?.message} {...register('matchDateTime')} />
          {test
            ? <Field label="Scheduled days (1 to 5)" type="number" min={1} max={5} error={errors.scheduledDays?.message} {...register('scheduledDays')} />
            : <Field label={`Overs per team (${format})`} type="number" min={1} hint={t('hint.overs')} error={errors.scheduledOvers?.message} {...register('scheduledOvers')} />}
        </Panel>
        <Panel title="Match rules">
          <p className="mb-3 text-amber-700">Rules are locked once the match starts.</p>
          {!test && <Field label="Max overs per bowler (blank for the standard limit)" type="number" min={1} hint={t('hint.maxBowler')} error={errors.maxOversPerBowler?.message} {...register('maxOversPerBowler')} />}
          <Check label="Stop a bowler bowling consecutive overs" hint={t('hint.consecutive')} {...register('consecutiveOverRestriction')} />
          {!test && <Check label="Super over if tied" hint={t('hint.superOver')} {...register('superOverEnabled')} />}
          <Field label="Custom rules" error={errors.customRules?.message} {...register('customRules')} />
          <Button className="w-full" disabled={save.isPending}>{editing ? 'Save changes' : 'Schedule match'}</Button>
        </Panel>
      </div>
    </form>
  )
}

const dateTime = (iso: string) =>
  new Date(iso).toLocaleString('en-GB', { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' })

function MatchList({ tournament }: { tournament: Tournament }) {
  const teams = useTeams(tournament.id)
  const matches = useQuery({
    queryKey: ['matches', tournament.id],
    queryFn: () => api<Match[]>(`/api/tournaments/${tournament.id}/matches`),
  })
  // undefined: showing the list; null: adding a match
  const [editing, setEditing] = useState<Match | null>()
  const remove = useSave()
  const error = teams.error ?? matches.error ?? remove.error

  if (editing !== undefined) {
    return <MatchForm tournament={tournament} teams={teams.data ?? []} editing={editing} onDone={() => setEditing(undefined)} />
  }
  const sorted = [...(matches.data ?? [])].sort((a, b) => a.matchDateTime.localeCompare(b.matchDateTime))

  return (
    <Card>
      {error && <Alert>{error.message}</Alert>}
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="text-base font-bold">Matches</h2>
        <Button type="button" className={outline} disabled={(teams.data?.length ?? 0) < 2} onClick={() => setEditing(null)}>+ New match</Button>
      </div>
      {teams.data && teams.data.length < 2 && <p className="mb-2 text-amber-700">Add at least two teams before scheduling a match.</p>}
      <Table heads={['Match', 'Teams', 'Date', 'Venue', 'Status', '']} rows={sorted.length} empty="No matches yet.">
        {sorted.map((m) => (
          <tr key={m.id}>
            <td className="font-semibold">{m.matchName}</td>
            <td>{m.team1Name} v {m.team2Name}</td>
            <td>{dateTime(m.matchDateTime)}</td>
            <td>{m.venue}</td>
            <td>{m.status}</td>
            <td>
              <RowActions name={m.matchName}
                onEdit={m.status === 'SCHEDULED' ? () => setEditing(m) : undefined}
                onDelete={m.status === 'SCHEDULED' || m.status === 'CANCELLED'
                  ? () => remove.mutate({ path: `/api/matches/${m.id}`, method: 'DELETE' }) : undefined} />
            </td>
          </tr>
        ))}
      </Table>
    </Card>
  )
}

export default function Matches() {
  return <TournamentPicker>{(t) => <MatchList tournament={t} />}</TournamentPicker>
}
