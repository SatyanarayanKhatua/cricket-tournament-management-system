import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router-dom'
import type { Tournament } from '../../api/types'
import { Alert, Button, Card, Check, Field, Select } from '../../components/ui'
import { useT } from '../../i18n/text'
import { tournamentSchema } from './schemas'
import { useSave, useTournaments } from '../../api/hooks'
import { Panel, RowActions, Table } from './shared'

function TournamentForm({ editing, onDone }: { editing: Tournament | null; onDone: () => void }) {
  const t = useT()
  const { register, handleSubmit, reset, formState: { errors } } = useForm({
    resolver: zodResolver(tournamentSchema),
    defaultValues: {
      name: editing?.name ?? '',
      location: editing?.location ?? '',
      format: (editing?.format ?? 'T20') as 'T20',
      startDate: editing?.startDate ?? '',
      endDate: editing?.endDate ?? '',
      playoffsEnabled: editing?.playoffsEnabled ?? false,
    },
  })
  const save = useSave(() => {
    reset()
    onDone()
  })

  const submit = handleSubmit((body) =>
    save.mutate(editing
      ? { path: `/api/tournaments/${editing.id}`, method: 'PUT', body }
      : { path: '/api/tournaments', body }))

  return (
    <Panel title={editing ? `Edit ${editing.name}` : 'New tournament'} onCancel={editing ? onDone : undefined}>
      <form onSubmit={submit} noValidate>
        {save.error && <Alert>{save.error.message}</Alert>}
        <Field label="Name" error={errors.name?.message} {...register('name')} />
        <Field label="Location" error={errors.location?.message} {...register('location')} />
        <Select label="Format" hint={t('hint.format')} {...register('format')}>
          {['T20', 'ODI', 'TEST', 'CUSTOM'].map((f) => <option key={f}>{f}</option>)}
        </Select>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Start date" type="date" error={errors.startDate?.message} {...register('startDate')} />
          <Field label="End date" type="date" error={errors.endDate?.message} {...register('endDate')} />
        </div>
        <Check label="Playoffs enabled" {...register('playoffsEnabled')} />
        <Button className="mt-2 w-full" disabled={save.isPending}>{editing ? 'Save changes' : 'Create tournament'}</Button>
      </form>
    </Panel>
  )
}

export default function Tournaments() {
  const { data = [], error } = useTournaments()
  const [editing, setEditing] = useState<Tournament | null>(null)
  const remove = useSave(() => setEditing(null))

  return (
    <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-[2fr_1fr]">
      <Card>
        {error && <Alert>{error.message}</Alert>}
        {remove.error && <Alert>{remove.error.message}</Alert>}
        <Table heads={['Name', 'Format', 'Status', '']} rows={data.length} empty="No tournaments yet. Create the first one.">
          {data.map((t) => (
            <tr key={t.id}>
              <td><Link className="font-semibold text-accent underline" to={`/manage/teams?tournament=${t.id}`}>{t.name}</Link></td>
              <td>{t.format}</td>
              <td>{t.status}</td>
              <td>
                <RowActions name={t.name} onEdit={() => setEditing(t)}
                  onDelete={() => remove.mutate({ path: `/api/tournaments/${t.id}`, method: 'DELETE' })} />
              </td>
            </tr>
          ))}
        </Table>
      </Card>
      <TournamentForm key={editing?.id ?? 'new'} editing={editing} onDone={() => setEditing(null)} />
    </div>
  )
}
