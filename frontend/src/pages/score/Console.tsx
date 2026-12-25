import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { ApiError, api } from '../../api/client'
import { refreshAfterBall, useSave } from '../../api/hooks'
import type { Innings, Match, PlayingXi } from '../../api/types'
import { Alert, Button, Card, Check, outline } from '../../components/ui'
import { autoCorrect } from './spelling'
import { ballLabel, lastOver, noExtras, runFields, toggleExtra, wicketBody, type Extras } from './delivery'
import { AdditionalPlayerButton } from './AdditionalPlayer'
import CancelMatchButton from './CancelMatch'
import CommentBox from './CommentBox'
import OverCommentDialog from './OverCommentDialog'
import { useCommentaryEnabled } from './useCommentaryEnabled'
import { BowlerDialog, MoreActions, NextBatterDialog, WicketDialog } from './dialogs'
import { overs, useInningsDetail, type Side } from './useMatchData'

const EXTRA_LABELS: [keyof Extras, string][] = [
  ['wide', 'Wide'], ['noBall', 'No ball'], ['bye', 'Bye'], ['legBye', 'Leg bye'], ['penalty', '+5 penalty'],
]

export default function Console({ match, innings, sides, xi }: {
  match: Match; innings: Innings; sides: readonly [Side, Side]; xi: PlayingXi
}) {
  const { deliveries, batting, bowling } = useInningsDetail(innings.id)
  const [extras, setExtras] = useState<Extras>(noExtras)
  const [commentary, setCommentary] = useState('')
  const [dialog, setDialog] = useState<'wicket' | 'more' | 'bowler' | 'batter'>()
  const [dismissedBowler, setDismissedBowler] = useState(-1)
  // The batter popup opens by itself once per wicket; this remembers the wicket count it was closed at.
  const [dismissedBatter, setDismissedBatter] = useState(-1)
  // The batter just given out, so the next-batter list is right before the scorecard reloads.
  const [lastOut, setLastOut] = useState<number>()
  const [commentaryOn, setCommentaryOn] = useCommentaryEnabled()
  // The over-end commentary popup is offered once per over; this remembers the ball count it was handled at.
  const [overNoteDone, setOverNoteDone] = useState(-1)
  const queryClient = useQueryClient()
  const undo = useSave(() => { setExtras(noExtras); setLastOut(undefined) })

  const ball = useMutation({
    mutationFn: (body: object) => api(`/api/innings/${innings.id}/deliveries`, {
      method: 'POST',
      body: {
        strikerId: innings.strikerId, nonStrikerId: innings.nonStrikerId, bowlerId: innings.currentBowlerId,
        commentary: (commentaryOn && autoCorrect(commentary)) || undefined, ...body,
      },
    }),
    onSuccess: () => {
      setExtras(noExtras)
      setCommentary('')
      setDialog(undefined)
      setDismissedBowler(-1)
    },
    // Reload either way: after a lost connection the ball may or may not have been saved.
    onSettled: () => refreshAfterBall(queryClient, match.id),
  })

  const batSide = sides.find((s) => s.id === innings.battingTeamId)!
  const bowlSide = sides.find((s) => s.id === innings.bowlingTeamId)!
  const gone = new Set(batting.data?.filter((b) => b.out && b.dismissalType !== 'RETIRED_HURT').map((b) => b.batterId))
  if (lastOut != null) gone.add(lastOut)
  const nextBatters = batSide.players.filter((p) => p.id !== innings.strikerId && p.id !== innings.nonStrikerId && !gone.has(p.id))

  const loading = !deliveries.data || !batting.data || !bowling.data
  // Nothing may be entered until the screen shows the result of the last action.
  const busy = ball.isPending || undo.isPending || loading
  const needsBowler = innings.bowlerSelectionRequired || innings.currentBowlerId == null
  const needsBatter = innings.batterSelectionRequired
  const blocked = busy || needsBowler || needsBatter
  // The popup opens by itself once per over; closing it leaves a button to reopen it (e.g. to undo first).
  // With commentary on, an over's end first offers the commentary popup, then the bowler popup.
  const overNoteOpen = commentaryOn && needsBowler && !needsBatter && innings.legalBalls > 0 && innings.legalBalls % 6 === 0 && !dialog && !busy && overNoteDone !== innings.legalBalls
  const bowlerOpen = dialog === 'bowler' || (needsBowler && !needsBatter && !dialog && !busy && !overNoteOpen && dismissedBowler !== innings.legalBalls)
  // After a wicket the batter is chosen before anything else, including the bowler for the next over.
  const batterOpen = needsBatter && (dialog === 'batter' || (!dialog && !busy && dismissedBatter !== innings.wickets))

  const error = ball.error ?? undo.error ?? deliveries.error ?? batting.error ?? bowling.error
  const lost = ball.error instanceof ApiError && ball.error.status === 0

  const atCrease = [innings.strikerId, innings.nonStrikerId].map((id, i) => ({
    name: (i ? innings.nonStrikerName : innings.strikerName) ?? 'Waiting for the next batter',
    figures: batting.data?.find((b) => b.batterId === id),
  }))
  const bowler = bowling.data?.find((b) => b.bowlerId === innings.currentBowlerId)
  const thisOver = lastOver((deliveries.data ?? []).filter((d) => !d.dismissalType?.startsWith('RETIRED')), needsBowler)

  const extraRuns = extras.bye || extras.legBye
  const score = (runs: number) => ball.mutate(runFields(extras, runs))

  return (
    <>
      {error && <Alert>{error.message}{lost && ' Check the score before entering the ball again.'}</Alert>}
      <div className="grid grid-cols-1 items-start gap-3 lg:grid-cols-[1fr_1.15fr] lg:gap-4">
        <div className="flex flex-col gap-3">
          <Card>
            <div className="flex items-center justify-between gap-3">
              <p className=" text-3xl font-extrabold lg:text-4xl">
                {innings.totalRuns}/{innings.wickets} <small className="text-base text-muted">({innings.oversCompleted}{innings.oversLimit ? ` / ${innings.oversLimit}` : ''})</small>
              </p>
              <div className="text-right">
                {innings.target != null && <p className="font-bold">Target {innings.target}</p>}
                {innings.runsLeft != null && (
                  <p className="font-bold text-accent">
                    {innings.ballsRemaining != null ? `${innings.runsLeft} from ${innings.ballsRemaining}` : `${innings.runsLeft} to win`}
                  </p>
                )}
                {innings.freeHit && <p className="rounded-full bg-warn/15 px-2 text-xs font-bold text-amber-700">FREE HIT</p>}
              </div>
            </div>
            <div className="mt-2 border-t border-line pt-2">
              {atCrease.map((b, i) => (
                <div key={i} className="flex justify-between">
                  <span className={i ? '' : 'font-bold'}>{b.name}{i ? '' : ' *'}</span>
                  <span>{b.figures?.runs ?? 0} ({b.figures?.ballsFaced ?? 0})</span>
                </div>
              ))}
              <div className="mt-1 flex justify-between text-muted">
                <span>{needsBowler ? 'Waiting for a bowler' : innings.currentBowlerName}</span>
                {!needsBowler && <span>{overs(bowler?.legalBalls ?? 0)}-{bowler?.runsConceded ?? 0}-{bowler?.wickets ?? 0}</span>}
              </div>
            </div>
            <div className="mt-2 flex flex-wrap items-center gap-1.5" aria-label="This over">
              <span className="mr-1 text-muted">This over</span>
              {thisOver.map((d) => (
                <span key={d.id} className={`flex h-8 min-w-8 items-center justify-center rounded-full px-1.5 font-bold ${d.wicket ? 'bg-bad text-white' : d.batRuns >= 6 ? 'bg-warn text-[#2b1c00]' : d.batRuns >= 4 ? 'bg-good text-white' : 'bg-tint-strong'}`}>
                  {ballLabel(d)}
                </span>
              ))}
            </div>
          </Card>
        </div>

        <Card>
          {needsBatter && <Button className="mb-3 w-full" disabled={busy} onClick={() => setDialog('batter')}>Choose next batter</Button>}
          {needsBowler && !needsBatter && <Button className="mb-3 w-full" disabled={busy} onClick={() => setDialog('bowler')}>Choose bowler</Button>}
          <div className="mb-3 grid grid-cols-3 gap-2 sm:grid-cols-5">
            {EXTRA_LABELS.map(([key, label]) => (
              <button key={key} type="button" aria-pressed={extras[key]} disabled={blocked}
                onClick={() => setExtras(toggleExtra(extras, key))}
                className={`cursor-pointer rounded-lg border-2 py-2 font-semibold disabled:opacity-50 ${extras[key] ? 'border-amber-500 bg-warn/15' : 'border-line'}`}>
                {label}
              </button>
            ))}
          </div>
          <p className="mb-1 font-bold">
            {extras.wide ? 'Wide: runs also taken' : extraRuns ? 'Byes run' : extras.noBall ? 'No ball: runs off the bat' : 'Runs off the bat'}
          </p>
          <div className="grid grid-cols-4 gap-2">
            {[0, 1, 2, 3, 4, 5, 6].map((n) => (
              <button key={n} type="button" disabled={blocked || (extraRuns && n === 0)} onClick={() => score(n)}
                className={`cursor-pointer rounded-lg border-2 py-4 text-2xl font-bold transition hover:-translate-y-0.5 hover:border-accent hover: active:bg-accent/15 disabled:cursor-default disabled:opacity-40 disabled:hover:translate-y-0 disabled:hover:shadow-none lg:py-5 ${n === 4 ? 'border-good/60 text-good' : n === 6 ? 'border-warn/60 text-amber-700' : 'border-line'}`}>
                {n}
              </button>
            ))}
            <button type="button" disabled={blocked} onClick={() => setDialog('wicket')}
              className="cursor-pointer rounded-lg bg-bad text-lg font-extrabold tracking-wide text-white transition hover:brightness-110 disabled:opacity-40">
              WICKET
            </button>
          </div>
          <div className="mt-3">
            <Check label="Commentary" checked={commentaryOn}
              onChange={(e) => { setCommentaryOn(e.target.checked); if (!e.target.checked) setCommentary('') }} />
          </div>
          {commentaryOn && <CommentBox matchId={match.id} value={commentary} onChange={setCommentary} />}
          <div className="mt-3 grid grid-cols-2 gap-2">
            <Button type="button" className={outline} disabled={busy || !deliveries.data?.length}
              onClick={() => undo.mutate({ path: `/api/innings/${innings.id}/deliveries/last`, method: 'DELETE' })}>
              ↶ Undo last ball
            </Button>
            <Button type="button" className={outline} disabled={busy || needsBatter} onClick={() => setDialog('more')}>More actions</Button>
          </div>
          <div className="mt-3"><CancelMatchButton match={match} /></div>
        </Card>
      </div>

      {overNoteOpen && (
        <OverCommentDialog matchId={match.id} over={Math.floor(innings.legalBalls / 6)} onClose={() => setOverNoteDone(innings.legalBalls)} />
      )}
      {batterOpen && (
        <NextBatterDialog innings={innings} nextBatters={nextBatters}
          additional={(onAdded) => (
            <AdditionalPlayerButton match={match} side={batSide} xi={xi} onAdded={onAdded}
              unavailableIds={[innings.strikerId, innings.nonStrikerId, ...gone].filter((id): id is number => id != null)} />
          )}
          onClose={() => { setDialog(undefined); setDismissedBatter(innings.wickets) }} />
      )}
      {bowlerOpen && bowling.data && innings.bowlerSelectionRequired && (
        <BowlerDialog innings={innings} match={match} figures={bowling.data}
          additional={(onAdded) => (
            <AdditionalPlayerButton match={match} side={bowlSide} xi={xi} bowlersOnly onAdded={onAdded}
              unavailableIds={innings.currentBowlerId ? [innings.currentBowlerId] : []} />
          )}
          onClose={() => { setDialog(undefined); setDismissedBowler(innings.legalBalls) }} />
      )}
      {dialog === 'wicket' && (
        <WicketDialog innings={innings} extras={extras} fielders={bowlSide.players}
          substituteFielders={bowlSide.squad.filter((p) => !bowlSide.players.some((x) => x.id === p.id))} pending={ball.isPending} error={ball.error}
          onClose={() => { setDialog(undefined); ball.reset() }}
          onConfirm={(w) => { setLastOut(Number(w.fields.dismissedPlayerId)); ball.mutate(wicketBody(extras, w)) }} />
      )}
      {dialog === 'more' && (
        <MoreActions match={match} innings={innings} sides={sides} nextBatters={nextBatters} xiDefined={xi.defined} onClose={() => setDialog(undefined)} />
      )}
    </>
  )
}
