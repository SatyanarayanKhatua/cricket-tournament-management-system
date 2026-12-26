import { useQueries } from '@tanstack/react-query'
import { api } from '../../api/client'
import type { Delivery, Innings } from '../../api/types'
import { Alert, Card } from '../../components/ui'
import { axisTicks, buildSeries, type Series } from './chartData'

const W = 720
const H = 270
const PAD = { left: 38, right: 14, top: 18, bottom: 28 }
const plotW = W - PAD.left - PAD.right
const plotH = H - PAD.top - PAD.bottom

function Legend({ series }: { series: Series[] }) {
  return (
    <p className="flex flex-wrap gap-x-5 gap-y-1 text-sm font-semibold">
      {series.map((s) => (
        <span key={s.id} className="flex items-center gap-1.5">
          <i className="inline-block size-3 rounded-sm" style={{ background: s.color }} />{s.label}
        </span>
      ))}
      <span className="flex items-center gap-1.5 text-muted"><i className="inline-block size-3 rounded-full bg-bad" />Wicket in the over</span>
    </p>
  )
}

/** Both sides' scores, big, side by side. */
function ScoreStrip({ series }: { series: Series[] }) {
  return (
    <div className="grid gap-3 sm:grid-cols-2">
      {series.map((s) => (
        <div key={s.id} className="rounded-xl border-l-8 bg-tint px-4 py-3" style={{ borderColor: s.color }}>
          <p className="font-bold text-soft">{s.label}</p>
          <p className="text-3xl font-black tabular-nums text-deep">
            {s.runs}/{s.wickets} <span className="text-base font-semibold text-muted">({s.oversText} ov)</span>
          </p>
          <p className="text-xs text-muted">Run rate {s.runRate.toFixed(2)}{s.target != null ? ` · chasing ${s.target}` : ''}</p>
        </div>
      ))}
    </div>
  )
}

/** One row per measure; the better side (where one is better) is shown in bold. */
function ComparisonTable({ series }: { series: Series[] }) {
  const rows: { name: string; value: (s: Series) => string; score?: (s: Series) => number }[] = [
    { name: 'Runs', value: (s) => `${s.runs}/${s.wickets}`, score: (s) => s.runs },
    { name: 'Overs', value: (s) => s.oversText },
    { name: 'Run rate', value: (s) => s.runRate.toFixed(2), score: (s) => s.runRate },
    { name: 'Fours', value: (s) => String(s.fours), score: (s) => s.fours },
    { name: 'Sixes', value: (s) => String(s.sixes), score: (s) => s.sixes },
    { name: 'Extras', value: (s) => String(s.extras) },
    { name: 'Dot balls', value: (s) => `${Math.round(s.dotPercent)}%`, score: (s) => s.dotPercent },
    { name: 'Best over', value: (s) => (s.bestOver ? `${s.bestOver.runs} runs (over ${s.bestOver.over})` : '-'), score: (s) => s.bestOver?.runs ?? 0 },
  ]
  return (
    <div className="overflow-x-auto">
      <table className="w-full text-left text-xs sm:text-sm">
        <thead>
          <tr>
            <th className="py-2 text-xs tracking-wider text-muted uppercase">Team comparison</th>
            {series.map((s) => (
              <th key={s.id} className="py-2 text-right" style={{ color: s.color }}>{s.label}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const scores = row.score ? series.map(row.score) : []
            const best = scores.length ? Math.max(...scores) : null
            const tied = scores.length > 0 && scores.every((v) => v === scores[0])
            return (
              <tr key={row.name} className="border-t border-line">
                <td className="py-2 text-muted">{row.name}</td>
                {series.map((s, i) => {
                  const leads = best != null && !tied && scores[i] === best
                  return (
                    <td key={s.id} className={`py-2 text-right tabular-nums ${leads ? 'font-black text-deep' : ''}`}>
                      {row.value(s)}{leads && <span className="ml-1 text-grass" aria-label="leads">▲</span>}
                    </td>
                  )
                })}
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

function YAxis({ ticks, y }: { ticks: number[]; y: (v: number) => number }) {
  return (
    <>
      {ticks.map((t) => (
        <g key={t}>
          <line x1={PAD.left} x2={W - PAD.right} y1={y(t)} y2={y(t)} className="stroke-line" strokeDasharray={t === 0 ? undefined : '3 4'} />
          <text x={PAD.left - 6} y={y(t) + 3} textAnchor="end" fontSize="10" className="fill-muted">{t}</text>
        </g>
      ))}
    </>
  )
}

function XAxis({ total, x }: { total: number; x: (over: number) => number }) {
  const every = total > 30 ? 5 : total > 20 ? 2 : 1
  return (
    <>
      {Array.from({ length: total }, (_, i) => i + 1)
        .filter((n) => n % every === 0 || n === 1)
        .map((n) => (
          <text key={n} x={x(n - 0.5)} y={H - 10} textAnchor="middle" fontSize="10" className="fill-muted">{n}</text>
        ))}
      <text x={W - PAD.right} y={H - 1} textAnchor="end" fontSize="9" className="fill-muted">over</text>
    </>
  )
}

/** Runs in each over for every side, side by side, with the number above each bar. */
function RunsPerOver({ series, total }: { series: Series[]; total: number }) {
  const tallest = Math.max(6, ...series.flatMap((s) => s.overs.map((o) => o.runs)))
  const { top, ticks } = axisTicks(tallest)
  const y = (v: number) => PAD.top + plotH - (v / top) * plotH
  const group = plotW / total
  const bar = Math.max(3, (group - 6) / series.length)
  const labels = bar >= 11
  const x = (over: number) => PAD.left + over * group

  return (
    <svg viewBox={`0 0 ${W} ${H}`} className="block w-full min-w-xl" role="img" aria-label="Runs per over for each team">
      <YAxis ticks={ticks} y={y} />
      <XAxis total={total} x={x} />
      {series.map((s, k) =>
        s.overs.map((o, i) => {
          const bx = x(o.over) + 3 + k * bar
          const by = y(o.runs)
          return (
            <g key={`${s.id}-${o.over}`}>
              <rect className="chart-bar" x={bx} y={by} width={bar - 1.5} height={Math.max(1, y(0) - by)} rx="2" fill={s.color}
                style={{ animationDelay: `${(o.over * series.length + k) * 30}ms` }}>
                <title>{`${s.label}, over ${o.over + 1}: ${o.runs} run${o.runs === 1 ? '' : 's'}${o.wickets ? `, ${o.wickets} wicket${o.wickets === 1 ? '' : 's'}` : ''}`}</title>
              </rect>
              {labels && (
                <text x={bx + (bar - 1.5) / 2} y={by - (o.wickets ? 12 : 4)} textAnchor="middle" fontSize="10" fontWeight="700" fill={s.color}>{o.runs}</text>
              )}
              {o.wickets > 0 && <circle cx={bx + (bar - 1.5) / 2} cy={by - 5} r="3.5" fill="#b91c1c" key={`w${i}`} />}
            </g>
          )
        }),
      )}
    </svg>
  )
}

/** Running total of each side, with the final score written at the end of the line. */
function Worm({ series, total }: { series: Series[]; total: number }) {
  const targets = series.filter((s) => s.target != null)
  const high = Math.max(10, ...series.map((s) => s.cumulative[s.cumulative.length - 1] ?? 0), ...targets.map((s) => s.target as number))
  const { top, ticks } = axisTicks(high)
  const y = (v: number) => PAD.top + plotH - (v / top) * plotH
  const x = (over: number) => PAD.left + (over / total) * plotW

  return (
    <svg viewBox={`0 0 ${W} ${H}`} className="block w-full min-w-xl" role="img" aria-label="Run progression of each team">
      <YAxis ticks={ticks} y={y} />
      <XAxis total={total} x={(n) => x(n + 0.5)} />
      {targets.map((s) => (
        <g key={`t${s.id}`}>
          <line x1={PAD.left} x2={W - PAD.right} y1={y(s.target as number)} y2={y(s.target as number)} stroke={s.color} strokeDasharray="6 5" opacity="0.8" />
          <text x={W - PAD.right} y={y(s.target as number) - 5} textAnchor="end" fontSize="10" fontWeight="700" fill={s.color}>Target {s.target}</text>
        </g>
      ))}
      {series.map((s) => {
        const pts = [[0, 0], ...s.cumulative.map((c, i) => [i + 1, c])] as [number, number][]
        const last = pts[pts.length - 1]
        return (
          <g key={s.id}>
            <polyline className="chart-worm" fill="none" stroke={s.color} strokeWidth="3.5" strokeLinejoin="round" strokeLinecap="round"
              points={pts.map(([o, r]) => `${x(o)},${y(r)}`).join(' ')} />
            {pts.slice(1).map(([o, r]) => (
              <circle key={o} cx={x(o)} cy={y(r)} r="3" className="fill-surface" stroke={s.color} strokeWidth="2">
                <title>{`${s.label}: ${r} after ${o} over${o === 1 ? '' : 's'}`}</title>
              </circle>
            ))}
            <text x={x(last[0]) + (x(last[0]) > W - 70 ? -8 : 6)} y={y(last[1]) - 9} textAnchor={x(last[0]) > W - 70 ? 'end' : 'start'} fontSize="11" fontWeight="800" fill={s.color}>{s.runs}/{s.wickets}</text>
          </g>
        )
      })}
    </svg>
  )
}

export default function ChartsTab({ innings }: { innings: Innings[] }) {
  const started = innings.filter((i) => i.status !== 'NOT_STARTED' && !i.superOver)
  const results = useQueries({
    queries: started.map((i) => ({
      queryKey: ['deliveries', i.id],
      queryFn: () => api<Delivery[]>(`/api/innings/${i.id}/deliveries`),
    })),
  })

  if (!started.length) return <p className="text-muted">The match has not started yet.</p>
  const failed = results.find((r) => r.error)
  if (failed?.error) return <Alert>{failed.error.message}</Alert>
  if (results.some((r) => r.isPending)) return <p className="text-muted">Loading…</p>

  const series = buildSeries(started, results.map((r) => r.data ?? []))
  const total = Math.max(1, ...started.map((i) => i.oversLimit ?? 0), ...series.map((s) => s.overs.length))
  const nothingYet = series.every((s) => s.overs.length === 0)

  return (
    <Card className="space-y-6">
      <ScoreStrip series={series} />
      <ComparisonTable series={series} />
      {nothingYet ? (
        <p className="text-muted">No balls bowled yet.</p>
      ) : (
        <>
          <Legend series={series} />
          <section>
            <h3 className="mb-2 text-xs font-bold tracking-[2px] text-muted uppercase">Runs in each over</h3>
            <div className="overflow-x-auto"><RunsPerOver series={series} total={total} /></div>
          </section>
          <section>
            <h3 className="mb-2 text-xs font-bold tracking-[2px] text-muted uppercase">Worm: total runs after each over</h3>
            <div className="overflow-x-auto"><Worm series={series} total={total} /></div>
          </section>
        </>
      )}
    </Card>
  )
}
