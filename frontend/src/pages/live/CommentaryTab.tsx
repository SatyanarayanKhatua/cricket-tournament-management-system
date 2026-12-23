import { useState } from 'react'
import { useComments } from '../../api/useComments'
import type { Innings } from '../../api/types'
import { Alert, Card } from '../../components/ui'
import { useInningsDetail } from '../score/useMatchData'
import { buildFeed, currentInnings, mergeComments, overSummaries } from './ballFeed'
import { BallChip } from './LiveTab'

function InningsCommentary({ innings, matchId }: { innings: Innings; matchId: number }) {
  const { deliveries } = useInningsDetail(innings.id)
  const comments = useComments(matchId)
  if (deliveries.error) return <Alert>{deliveries.error.message}</Alert>
  if (!deliveries.data) return <p className="text-slate-500">Loading…</p>

  const feed = buildFeed(deliveries.data)
  const mine = (comments.data ?? []).filter((c) => c.inningsId === innings.id)
  if (!feed.length && !mine.length) return <p className="text-slate-500">No balls bowled yet.</p>

  const summaries = overSummaries(feed)
  const groups = mergeComments(feed, mine).reverse()

  return (
    <div className="space-y-4">
      {groups.map((g) => {
        const o = summaries.find((s) => s.over === g.over)
        const items = [...g.items].reverse()
        return (
          <Card key={g.over}>
            <div className="mb-2 flex items-baseline justify-between border-b border-slate-100 pb-2">
              <span className="font-bold">Over {g.over + 1}</span>
              {o && (
                <span className="text-sm text-slate-600">
                  {o.runs} run{o.runs === 1 ? '' : 's'}{o.wickets > 0 && <span className="font-semibold text-red-600"> · {o.wickets} wicket{o.wickets === 1 ? '' : 's'}</span>}
                </span>
              )}
            </div>
            <ul className="space-y-2">
              {items.map((item) => item.kind === 'comment' ? (
                <li key={`c${item.comment.id}`} className="rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-900">
                  <span className="mr-2 font-bold">Update</span>{item.comment.text}
                </li>
              ) : (
                <li key={item.ball.id} className="flex items-start gap-3">
                  <span className="w-9 shrink-0 pt-1 font-mono text-sm text-slate-500">{item.ball.label}</span>
                  <BallChip ball={item.ball} />
                  <span className="pt-1 text-sm">
                    <span className={item.ball.wicket ? 'font-semibold text-red-700' : ''}>{item.ball.text}</span>
                    {item.ball.note && <span className="mt-0.5 block font-semibold text-emerald-700">{item.ball.note}</span>}
                  </span>
                </li>
              ))}
            </ul>
          </Card>
        )
      })}
    </div>
  )
}

export default function CommentaryTab({ innings, matchId }: { innings: Innings[]; matchId: number }) {
  const started = innings.filter((i) => i.status !== 'NOT_STARTED').sort((a, b) => a.inningsNumber - b.inningsNumber)
  const [picked, setPicked] = useState<number | null>(null)

  if (!started.length) return <p className="text-slate-500">The match has not started yet.</p>
  const selected = started.find((i) => i.id === picked) ?? currentInnings(started)

  return (
    <>
      {started.length > 1 && (
        <div className="mb-3 flex flex-wrap gap-2">
          {started.map((i) => (
            <button
              key={i.id}
              onClick={() => setPicked(i.id)}
              className={`rounded-full px-3 py-1 text-sm font-semibold ${i.id === selected.id ? 'bg-emerald-700 text-white' : 'bg-slate-200 text-slate-700'}`}
            >
              {i.battingTeamName}{i.superOver ? ' (SO)' : ''} · inn {i.inningsNumber}
            </button>
          ))}
        </div>
      )}
      <InningsCommentary key={selected.id} innings={selected} matchId={matchId} />
    </>
  )
}
