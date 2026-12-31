import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router-dom'
import { z } from 'zod'
import { api } from '../../api/client'
import type { Match, Standing, Tournament } from '../../api/types'
import { Alert, Button, Check, Field, Select, smallButton } from '../../components/ui'
import { hasRepeatedTeam, suggestedPairs, type Pair } from './playoffs'
import { useT } from '../../i18n/text'
import { optionalCount, text, toNumber } from './schemas'
import { useSave } from '../../api/hooks'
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
  const t = useT()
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
      <p className="mb-3 text-muted">Creates every pairing. This works once, while the tournament has no matches.</p>
      <form onSubmit={submit} noValidate>
        {save.error && <Alert>{save.error.message}</Alert>}
        {created > 0 && (
          <Alert tone="success">
            Created {created} matches. <Link className={`${smallButton} ml-1`} to={`/manage/matches?tournament=${tournament.id}`}>View them</Link>
          </Alert>
        )}
        <div className="grid grid-cols-2 gap-x-3">
          <Field label="First match date" type="date" error={errors.startDate?.message} {...register('startDate')} />
          <Field label="Start time" type="time" error={errors.matchTime?.message} {...register('matchTime')} />
          <Field label="Matches per day" type="number" error={errors.matchesPerDay?.message} {...register('matchesPerDay')} />
          <Field label="Hours between matches" type="number" error={errors.slotHours?.message} {...register('slotHours')} />
        </div>
        <Field label="Venue" error={errors.venue?.message} {...register('venue')} />
        {tournament.format !== 'TEST' && <Field label="Overs per team (blank for the format default)" type="number" hint={t('hint.oversFixtures')} error={errors.scheduledOvers?.message} {...register('scheduledOvers')} />}
        <Check label="Play each other twice" {...register('doubleRoundRobin')} />
        <Button className="mt-2 w-full" disabled={save.isPending}>Generate fixtures</Button>
      </form>
    </Panel>
  )
}

const playoffSchema = z.object({ matchDateTime: z.string().min(1, 'Date and time are required'), venue: text('Venue'), scheduledOvers: optionalCount })

function Playoffs({ tournament }: { tournament: Tournament }) {
  const t = useT()
  const standings = useQuery({
    queryKey: ['standings', tournament.id],
    queryFn: () => api<Standing[]>(`/api/tournaments/${tournament.id}/standings`),
  })
  const [created, setCreated] = useState('')
  const matches = useQuery({
    queryKey: ['matches', tournament.id],
    queryFn: () => api<Match[]>(`/api/tournaments/${tournament.id}/matches`),
  })
  const [manual, setManual] = useState(false)
  const [chosen, setChosen] = useState<Pair[]>()
  const table = standings.data ?? []
  const suggested = suggestedPairs(table)
  const pairs = chosen ?? suggested
  // Once the semi-finals exist the final is simply between their winners.
  const semisDrawn = !!matches.data?.some((m) => m.stage !== 'LEAGUE')
  const repeated = manual && !semisDrawn && hasRepeatedTeam(pairs)
  const teamName = (id: number) => table.find((s) => s.teamId === id)?.teamName
  const title = (i: number) => (suggested.length === 2 ? `Semi-final ${i + 1}` : 'Final')
  const choose = (index: number, key: keyof Pair, id: number) =>
    setChosen(pairs.map((p, i) => (i === index ? { ...p, [key]: id } : p)))
  const save = useSave<Match[]>((matches) => setCreated(matches.map((m) => m.matchName).join(', ')))
  const { register, handleSubmit, formState: { errors } } = useForm({
    resolver: zodResolver(playoffSchema),
    defaultValues: { matchDateTime: '', venue: '', scheduledOvers: '' },
  })
  const submit = handleSubmit((v) => {
    setCreated('')
    if (repeated) return
    save.mutate({
      path: `/api/tournaments/${tournament.id}/playoffs`,
      body: { ...v, scheduledOvers: toNumber(v.scheduledOvers), pairings: manual && !semisDrawn ? pairs : undefined },
    })
  })

  return (
    <Panel title="Playoffs">
      {!tournament.playoffsEnabled ? (
        <p className="text-muted">
          Playoffs are turned off for this tournament. You can enable them on the <Link className={`${smallButton} mx-1`} to="/manage/tournaments">Tournaments</Link> tab.
        </p>
      ) : (
        <>
          <p className="mb-3 text-muted">
            Seeded from the standings once every league match has finished. Run it again after the semi-finals to create the final.
          </p>
          <Table heads={['Seed', 'Team', 'Points']} rows={standings.data?.length ?? 0} empty="No teams yet.">
            {standings.data?.map((s) => <tr key={s.teamId}><td>{s.position}</td><td>{s.teamName}</td><td>{s.points}</td></tr>)}
          </Table>
          <form onSubmit={submit} noValidate className="mt-3">
            {!semisDrawn && suggested.length > 0 && (
              <fieldset className="mb-3">
                <legend className="mb-1 text-xs font-semibold text-soft">Who plays whom</legend>
                <div className="mb-2 flex flex-wrap gap-4">
                  <label className="flex items-center gap-2">
                    <input type="radio" name="mode" checked={!manual} onChange={() => setManual(false)} />
                    System recommendation
                  </label>
                  <label className="flex items-center gap-2">
                    <input type="radio" name="mode" checked={manual} onChange={() => setManual(true)} />
                    Choose myself
                  </label>
                </div>
                {!manual && suggested.map((p, i) => (
                  <p key={i}><b>{title(i)}:</b> {teamName(p.team1Id)} v {teamName(p.team2Id)}</p>
                ))}
                {manual && pairs.map((p, i) => (
                  <div key={i} className="grid grid-cols-2 gap-x-3">
                    {(['team1Id', 'team2Id'] as const).map((key, side) => (
                      <Select key={key} label={`${title(i)}: team ${side + 1}`} value={p[key]} onChange={(e) => choose(i, key, Number(e.target.value))}>
                        {table.map((s) => <option key={s.teamId} value={s.teamId}>{s.position}. {s.teamName}</option>)}
                      </Select>
                    ))}
                  </div>
                ))}
                {repeated && <Alert>A team can only be chosen once.</Alert>}
              </fieldset>
            )}
            {save.error && <Alert>{save.error.message}</Alert>}
            {created && <Alert tone="success">Created: {created}</Alert>}
            <Field label="Date and time" type="datetime-local" error={errors.matchDateTime?.message} {...register('matchDateTime')} />
            <Field label="Venue" error={errors.venue?.message} {...register('venue')} />
            {tournament.format !== 'TEST' && <Field label="Overs per team (blank for the format default)" type="number" hint={t('hint.oversFixtures')} error={errors.scheduledOvers?.message} {...register('scheduledOvers')} />}
            <Button className="w-full" disabled={save.isPending || repeated}>{semisDrawn ? 'Create the final' : 'Create playoff matches'}</Button>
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
