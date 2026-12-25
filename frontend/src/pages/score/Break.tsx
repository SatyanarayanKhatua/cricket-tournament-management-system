import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useSave } from '../../api/hooks'
import type { Innings, Match, PlayingXi } from '../../api/types'
import { Alert, Button, Card, Check, Select, outline } from '../../components/ui'
import CancelMatchButton from './CancelMatch'
import CommentBox from './CommentBox'
import { useCommentaryEnabled } from './useCommentaryEnabled'
import { Openers } from './Setup'
import type { Side } from './useMatchData'

/** Who bats next; mirrors the order the backend enforces. */
function nextBatting(match: Match, last: Innings) {
  const sameAgain = last.inningsNumber === 2 && (match.format !== 'TEST' || match.followOnEnforced)
  return sameAgain ? last.battingTeamId : last.bowlingTeamId
}

/** Between innings, and after the match has finished. */
export default function Break({ match, innings, sides, xi }: { match: Match; innings: Innings[]; sides: readonly [Side, Side]; xi: PlayingXi }) {
  const last = innings[innings.length - 1]
  const test = match.format === 'TEST'
  const finished = match.status === 'COMPLETED' || match.status === 'CANCELLED'
  const [player, setPlayer] = useState(String(match.playerOfTheMatchId ?? ''))
  const [note, setNote] = useState('')
  const [commentaryOn, setCommentaryOn] = useCommentaryEnabled()
  const save = useSave()
  const navigate = useNavigate()
  // Closing the match, or saving its player of the match, locks the result and returns to the home page.
  const finish = useSave(() => navigate('/'))
  const base = `/api/matches/${match.id}`
  const busy = save.isPending || finish.isPending

  const closeMatch = () => {
    const noPlayer = !match.playerOfTheMatchId && !player
    const ok = window.confirm(
      `Close this match? Once it is closed, the last ball can no longer be undone.${noPlayer ? '\n\nNo player of the match has been chosen.' : ''}`,
    )
    if (ok) finish.mutate({ path: `${base}/finalise` })
  }

  return (
    <div className="mx-auto max-w-xl">
      {(save.error ?? finish.error) && <Alert>{(save.error ?? finish.error)!.message}</Alert>}
      <Card className="mb-3">
        <h2 className="mb-2 text-base font-bold">{finished ? match.resultSummary ?? 'Match over' : 'Innings break'}</h2>
        {innings.map((i) => (
          <p key={i.id} className="flex justify-between">
            <span>{i.battingTeamName}{i.superOver ? ' (super over)' : ''}</span>
            <b>{i.totalRuns}/{i.wickets} ({i.oversCompleted})</b>
          </p>
        ))}
        <div className="mt-3 flex flex-wrap gap-2">
          {last && match.status !== 'CANCELLED' && !match.resultLocked && (
            <Button type="button" className={outline} disabled={busy}
              onClick={() => window.confirm('Undo the last ball? This reopens the innings.')
                && save.mutate({ path: `/api/innings/${last.id}/deliveries/last`, method: 'DELETE' })}>
              ↶ Undo last ball
            </Button>
          )}
          {match.status === 'COMPLETED' && (
            <Link to={`/score/${match.id}/report`} className="inline-block rounded-lg border-2 border-accent px-4 py-2 font-bold text-accent transition hover:bg-tint">
              Download scorecard
            </Link>
          )}
          {match.status === 'COMPLETED' && !match.resultLocked && (
            <Button type="button" disabled={busy} onClick={closeMatch}>Close</Button>
          )}
          {(match.resultLocked || match.status === 'CANCELLED') && (
            <Link to="/" className="inline-block rounded-lg bg-accent px-4 py-2 font-bold text-white shadow-sm transition hover:brightness-110">Close</Link>
          )}
          {!finished && test && innings.length === 2 && !match.followOnEnforced && (
            <Button type="button" className={outline} disabled={save.isPending} onClick={() => save.mutate({ path: `${base}/follow-on` })}>
              Enforce follow-on
            </Button>
          )}
          {!finished && test && (
            <Button type="button" className={outline} disabled={save.isPending}
              onClick={() => window.confirm('End the match as a draw?') && save.mutate({ path: `${base}/draw` })}>
              Declare draw
            </Button>
          )}
        </div>
        {match.resultLocked && <p className="mt-3 text-sm text-muted">This match is closed, so its last ball can no longer be undone.</p>}
      </Card>

      {(match.status === 'LIVE' || (match.status === 'COMPLETED' && !match.resultLocked)) && (
        <Card className="mb-3">
          <Check label="Commentary" checked={commentaryOn} onChange={(e) => setCommentaryOn(e.target.checked)} />
          {commentaryOn && <CommentBox matchId={match.id} value={note} onChange={setNote} attachNote={false} />}
        </Card>
      )}

      {match.status === 'COMPLETED' && (
        <Card>
          <Select label="Player of the match" value={player} onChange={(e) => setPlayer(e.target.value)}>
            <option value="">Choose a player</option>
            {sides.flatMap((s) => s.players).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </Select>
          <Button disabled={!player || busy}
            onClick={() => finish.mutate({ path: `${base}/player-of-the-match`, method: 'PUT', body: { playerId: Number(player) } })}>
            {finish.isPending ? 'Saving…' : 'Save and close'}
          </Button>
          <p className="mt-2 text-xs text-muted">Saving closes the match: the last ball can no longer be undone and you return to the home page.</p>
        </Card>
      )}

      {!finished && last && (
        <Openers key={last.id} match={match} sides={sides} xi={xi} inningsNumber={last.inningsNumber + 1} batting={nextBatting(match, last)} />
      )}

      {match.status === 'LIVE' && (
        <div className="mt-3"><CancelMatchButton match={match} /></div>
      )}
    </div>
  )
}
