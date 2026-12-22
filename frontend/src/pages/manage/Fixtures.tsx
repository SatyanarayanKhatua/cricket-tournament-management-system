import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router-dom'
import { z } from 'zod'
import { api } from '../../api/client'
import type { Match, Standing, Tournament } from '../../api/types'
import { Alert, Button, Check, Field } from '../../components/ui'
import { optionalCount, text, toNumber } from './schemas'
import { useSave } from './hooks'
import { Panel, Table, TournamentPicker } from './shared'

const count = (min: number, max: number) =>
  z.string().refine((v) => /^\d+$/.test(v) && +v >= min && +v <= max, `Enter a number from ${min} to ${max}`)

const leagueSchema = z.object({
  startDate: z.string().min(1, 'Start date is required'),
  matchTime: z.string().min(1, 'Time is required'),
  venue: text('Venue'),
  matchesPerDay: count(1, 6),
  slotHours: count(1, 12),
  scheduledOvers: optionalCount,
  doubleRoundRobin: z.boolean(),
})

function League({ tournament }: { tournament: Tournament }) {
  const [created, setCreated] = useState(0)
  const save = useSave<Match[]>((matches) => setCreated(matches.length))
  const { register, handleSubmit, formState: { errors } } = useForm({
    resolver: zodResolver(leagueSchema),
    defaultValues: { startDate: tournament.startDate, matchTime: '10:00', venue: '', matchesPerDay: '1', slotHours: '4', scheduledOvers: '', doubleRoundRobin: false },
  })
  const submit = handleSubmit((v) => {
    setCreated(0)
    save.mutate({
      path: `/api/tournaments/${tournament.id}/fixtures/round-robin`,
      body: { ...v, matchesPerDay: Number(v.matchesPerDay), slotHours: Number(v.slotHours), scheduledOvers: toNumber(v.scheduledOvers) },
    })
  })

  return (
    <Panel title="Round-robin fixtures">
      <p className="mb-3 text-slate-500">Creates every pairing. This works once, while the tournament has no matches.</p>
      <form onSubmit={submit} noValidate>
        {save.error && <Alert>{save.error.message}</Alert>}
        {created > 0 && (
          <Alert tone="success">
            Created {created} matches. <Link className="underline" to={`/manage/matches?tournament=${tournament.id}`}>View them</Link>
          </Alert>
        )}
        <div className="grid grid-cols-2 gap-x-3">
          <Field label="First match date" type="date" error={errors.startDate?.message} {...register('startDate')} />
          <Field label="Start time" type="time" error={errors.matchTime?.message} {...register('matchTime')} />
          <Field label="Matches per day" type="number" error={errors.matchesPerDay?.message} {...register('matchesPerDay')} />
          <Field label="Hours between matches" type="number" error={errors.slotHours?.message} {...register('slotHours')} />
        </div>
        <Field label="Venue" error={errors.venue?.message} {...register('venue')} />
        {tournament.format !== 'TEST' && <Field label="Overs (blank for the format default)" type="number" error={errors.scheduledOvers?.message} {...register('scheduledOvers')} />}
        <Check label="Play each other twice" {...register('doubleRoundRobin')} />
        <Button className="mt-2 w-full" disabled={save.isPending}>Generate fixtures</Button>
      </form>
    </Panel>
  )
}

const playoffSchema = z.object({ matchDateTime: z.string().min(1, 'Date and time are required'), venue: text('Venue'), scheduledOvers: optionalCount })

function Playoffs({ tournament }: { tournament: Tournament }) {
  const standings = useQuery({
    queryKey: ['standings', tournament.id],
    queryFn: () => api<Standing[]>(`/api/tournaments/${tournament.id}/standings`),
  })
  const [created, setCreated] = useState('')
  const save = useSave<Match[]>((matches) => setCreated(matches.map((m) => m.matchName).join(', ')))
  const { register, handleSubmit, formState: { errors } } = useForm({
    resolver: zodResolver(playoffSchema),
    defaultValues: { matchDateTime: '', venue: '', scheduledOvers: '' },
  })
  const submit = handleSubmit((v) => {
    setCreated('')
    save.mutate({ path: `/api/tournaments/${tournament.id}/playoffs`, body: { ...v, scheduledOvers: toNumber(v.scheduledOvers) } })
  })

  return (
    <Panel title="Playoffs">
      {!tournament.playoffsEnabled ? (
        <p className="text-slate-500">
          Playoffs are turned off for this tournament. You can enable them on the <Link className="underline" to="/manage/tournaments">Tournaments</Link> tab.
        </p>
      ) : (
        <>
          <p className="mb-3 text-slate-500">
            Seeded from the standings once every league match has finished. Run it again after the semi-finals to create the final.
          </p>
          <Table heads={['Seed', 'Team', 'Points']} rows={standings.data?.length ?? 0} empty="No teams yet.">
            {standings.data?.map((s) => <tr key={s.teamId}><td>{s.position}</td><td>{s.teamName}</td><td>{s.points}</td></tr>)}
          </Table>
          <form onSubmit={submit} noValidate className="mt-3">
            {save.error && <Alert>{save.error.message}</Alert>}
            {created && <Alert tone="success">Created: {created}</Alert>}
            <Field label="Date and time" type="datetime-local" error={errors.matchDateTime?.message} {...register('matchDateTime')} />
            <Field label="Venue" error={errors.venue?.message} {...register('venue')} />
            {tournament.format !== 'TEST' && <Field label="Overs (blank for the format default)" type="number" error={errors.scheduledOvers?.message} {...register('scheduledOvers')} />}
            <Button className="w-full" disabled={save.isPending}>Create playoff matches</Button>
          </form>
        </>
      )}
    </Panel>
  )
}

export default function Fixtures() {
  return (
    <TournamentPicker>
      {(t) => (
        <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
          <League tournament={t} />
          <Playoffs tournament={t} />
        </div>
      )}
    </TournamentPicker>
  )
}
