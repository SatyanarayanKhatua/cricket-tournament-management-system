import { useQuery } from '@tanstack/react-query'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { api } from '../api/client'
import type { Match, PlayerStats, Standing, Tournament } from '../api/types'
import { Alert, Card, smallButton } from '../components/ui'
import MatchRow from './MatchRow'
import { formatNrr, groupMatches } from './results'

const TABS = [
  { key: 'matches', label: 'Matches' },
  { key: 'table', label: 'Points table' },
  { key: 'stats', label: 'Top performers' },
] as const

const date = (iso: string) => new Date(`${iso}T00:00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })

function Section({ title, matches, empty }: { title: string; matches: Match[]; empty?: string }) {
  if (!matches.length && !empty) return null
  return (
    <section className="mb-6">
      <h2 className="mb-2 text-sm font-extrabold tracking-wider text-muted uppercase">{title} ({matches.length})</h2>
      {matches.length ? (
        <div className="grid gap-3 md:grid-cols-2">{matches.map((m) => <MatchRow key={m.id} match={m} />)}</div>
      ) : (
        <p className="text-muted">{empty}</p>
      )}
    </section>
  )
}

function MatchesTab({ id }: { id: number }) {
  const matches = useQuery({
    queryKey: ['tournament-matches', id],
    queryFn: () => api<Match[]>(`/api/tournaments/${id}/matches`),
    // a live match changes result, so keep the lists fresh
    refetchInterval: 20_000,
  })
  if (matches.error) return <Alert>{matches.error.message}</Alert>
  if (!matches.data) return <p className="text-muted">Loading…</p>
  if (!matches.data.length) return <p className="text-muted">No matches have been scheduled yet.</p>

  const g = groupMatches(matches.data)
  return (
    <>
      <Section title="Live now" matches={g.live} />
      <Section title="Upcoming" matches={g.upcoming} />
      <Section title="Completed" matches={g.completed} empty="No match has finished yet." />
      <Section title="Cancelled" matches={g.cancelled} />
    </>
  )
}

function PointsTable({ id, champion }: { id: number; champion: number | null }) {
  const standings = useQuery({ queryKey: ['standings', id], queryFn: () => api<Standing[]>(`/api/tournaments/${id}/standings`) })
  if (standings.error) return <Alert>{standings.error.message}</Alert>
  if (!standings.data) return <p className="text-muted">Loading…</p>
  if (!standings.data.length) return <p className="text-muted">No teams have been added yet.</p>

  const showDrawn = standings.data.some((s) => s.drawn > 0)
  const heads = ['#', 'Team', 'P', 'W', 'L', 'T', ...(showDrawn ? ['D'] : []), 'NR', 'Pts', 'NRR']
  return (
    <Card className="overflow-x-auto !p-2 sm:!p-4">
      <table className="w-full text-right text-xs tabular-nums sm:text-sm">
        <thead className="text-xs text-muted uppercase">
          <tr>{heads.map((h, i) => <th key={h} className={`px-1 py-2 sm:px-2 ${i < 2 ? 'text-left' : ''}`}>{h}</th>)}</tr>
        </thead>
        <tbody>
          {standings.data.map((s) => (
            <tr key={s.teamId} className="border-t border-line">
              <td className="px-1 py-2 sm:px-2 text-left font-bold text-muted">{s.position}</td>
              <td className="px-1 py-2 sm:px-2 text-left font-bold">
                {s.teamName}
                {champion === s.teamId && <span className="ml-2 hidden rounded-full bg-warn px-2 py-0.5 text-[10px] font-black text-[#3a2300] sm:inline">CHAMPION</span>}
              </td>
              <td className="px-1 py-2 sm:px-2">{s.played}</td>
              <td className="px-1 py-2 sm:px-2">{s.won}</td>
              <td className="px-1 py-2 sm:px-2">{s.lost}</td>
              <td className="px-1 py-2 sm:px-2">{s.tied}</td>
              {showDrawn && <td className="px-1 py-2 sm:px-2">{s.drawn}</td>}
              <td className="px-1 py-2 sm:px-2">{s.noResult}</td>
              <td className="px-1 py-2 sm:px-2 font-black text-deep">{s.points}</td>
              <td className="px-1 py-2 sm:px-2 text-muted">{formatNrr(s.netRunRate)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </Card>
  )
}

function Leaders({ title, rows, empty }: { title: string; rows: { key: number; name: string; team: string; main: string; unit: string; detail: string }[]; empty: string }) {
  return (
    <Card>
      <h2 className="mb-2 text-sm font-extrabold tracking-wider text-muted uppercase">{title}</h2>
      {rows.length === 0 && <p className="text-muted">{empty}</p>}
      <ol>
        {rows.map((r, i) => (
          <li key={r.key} className="flex items-center gap-3 border-t border-line py-2 first:border-t-0">
            <span className="w-5 text-center font-bold text-muted">{i + 1}</span>
            <span className="min-w-0 flex-1">
              <b className="block truncate">{r.name}</b>
              <small className="text-muted">{r.team} · {r.detail}</small>
            </span>
            <span className="text-right">
              <b className="text-2xl font-black text-deep tabular-nums">{r.main}</b>
              <small className="block text-xs text-muted">{r.unit}</small>
            </span>
          </li>
        ))}
      </ol>
    </Card>
  )
}

function TopPerformers({ id }: { id: number }) {
  const batters = useQuery({ queryKey: ['top-batters', id], queryFn: () => api<PlayerStats[]>(`/api/tournaments/${id}/stats/top-batters?limit=5`) })
  const bowlers = useQuery({ queryKey: ['top-bowlers', id], queryFn: () => api<PlayerStats[]>(`/api/tournaments/${id}/stats/top-bowlers?limit=5`) })
  const error = batters.error ?? bowlers.error
  if (error) return <Alert>{error.message}</Alert>
  if (!batters.data || !bowlers.data) return <p className="text-muted">Loading…</p>

  return (
    <div className="grid gap-4 md:grid-cols-2">
      <Leaders
        title="Most runs"
        empty="No runs scored yet."
        rows={batters.data.filter((p) => p.batting.runs > 0).map((p) => ({
          key: p.playerId, name: p.name, team: p.teamName, main: String(p.batting.runs), unit: 'runs',
          detail: `HS ${p.batting.highScore} · SR ${p.batting.strikeRate.toFixed(1)} · ${p.batting.fours}×4 ${p.batting.sixes}×6`,
        }))}
      />
      <Leaders
        title="Most wickets"
        empty="No wickets taken yet."
        rows={bowlers.data.filter((p) => p.bowling.wickets > 0).map((p) => ({
          key: p.playerId, name: p.name, team: p.teamName, main: String(p.bowling.wickets), unit: 'wickets',
          detail: `best ${p.bowling.bestFigures ?? '-'} · econ ${p.bowling.economy.toFixed(2)} · ${p.bowling.overs} ov`,
        }))}
      />
    </div>
  )
}

/** Public page for one tournament: all its matches, the points table and the top performers. */
export default function TournamentPage() {
  const id = Number(useParams().tournamentId)
  const [params, setParams] = useSearchParams()
  const tab = TABS.find((t) => t.key === params.get('tab'))?.key ?? 'matches'
  const tournament = useQuery({
    queryKey: ['tournament', id],
    queryFn: () => api<Tournament>(`/api/tournaments/${id}`),
    enabled: Number.isFinite(id),
  })

  if (!Number.isFinite(id)) return <Alert>Invalid tournament.</Alert>
  if (tournament.error) return <Alert>{tournament.error.message}</Alert>
  if (!tournament.data) return <p className="text-muted">Loading…</p>
  const t = tournament.data

  return (
    <>
      <Link to="/" className={smallButton}>← Home</Link>
      <h1 className="mt-1 text-3xl font-black text-deep">{t.name}</h1>
      <p className="text-muted">{t.location} · {t.format} · {date(t.startDate)} – {date(t.endDate)}</p>
      {t.championTeamName && (
        <p className="mt-3 inline-block rounded-lg bg-warn/15 px-4 py-2 font-black text-amber-800">Champions: {t.championTeamName}</p>
      )}

      <div className="mt-4 mb-4 flex flex-wrap gap-1.5">
        {TABS.map((x) => (
          <button
            key={x.key}
            onClick={() => setParams(x.key === 'matches' ? {} : { tab: x.key }, { replace: true })}
            className={`cursor-pointer rounded-full px-4 py-1.5 font-extrabold transition ${tab === x.key ? 'bg-accent text-white shadow-md' : 'bg-tint text-muted hover:bg-tint-strong'}`}
          >
            {x.label}
          </button>
        ))}
      </div>

      {tab === 'matches' && <MatchesTab id={id} />}
      {tab === 'table' && <PointsTable id={id} champion={t.championTeamId} />}
      {tab === 'stats' && <TopPerformers id={id} />}
    </>
  )
}
