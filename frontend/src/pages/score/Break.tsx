import { useState } from 'react'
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
  const base = `/api/matches/${match.id}`

  return (
    <div className="mx-auto max-w-xl">
      {save.error && <Alert>{save.error.message}</Alert>}
      <Card className="mb-3">
        <h2 className="mb-2 text-base font-bold">{finished ? match.resultSummary ?? 'Match over' : 'Innings break'}</h2>
        {innings.map((i) => (
          <p key={i.id} className="flex justify-between">
            <span>{i.battingTeamName}{i.superOver ? ' (super over)' : ''}</span>
            <b>{i.totalRuns}/{i.wickets} ({i.oversCompleted})</b>
          </p>
        ))}
        <div className="mt-3 flex flex-wrap gap-2">
          {last && match.status !== 'CANCELLED' && (
            <Button type="button" className={outline} disabled={save.isPending}
              onClick={() => window.confirm('Undo the last ball? This reopens the innings.')
                && save.mutate({ path: `/api/innings/${last.id}/deliveries/last`, method: 'DELETE' })}>
              ↶ Undo last ball
            </Button>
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
      </Card>

      {match.status === 'LIVE' && (
        <div className="mb-3"><CancelMatchButton match={match} /></div>
      )}

      {match.status === 'LIVE' && (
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
          <Button disabled={!player || save.isPending}
            onClick={() => save.mutate({ path: `${base}/player-of-the-match`, method: 'PUT', body: { playerId: Number(player) } })}>
            Save
          </Button>
          {save.isSuccess && <span className="ml-3 text-accent">Saved</span>}
        </Card>
      )}

      {!finished && last && (
        <Openers key={last.id} match={match} sides={sides} xi={xi} inningsNumber={last.inningsNumber + 1} batting={nextBatting(match, last)} />
      )}
    </div>
  )
}
