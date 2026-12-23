import { useQueries, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../../api/client'
import { useSave } from '../../api/hooks'
import type { Delivery, Innings, Match, Player, PlayingXi } from '../../api/types'
import Modal from '../../components/Modal'
import { Alert, Button, Select, outline, small } from '../../components/ui'
import type { Side } from './useMatchData'
import { additionalCandidates, playedIds, swapInXi } from './xiSwap'

/**
 * For emergencies: a squad player who is not in the playing XI replaces someone who is.
 * The XI stays at 11 and updates by itself, so the new player appears in every list at once.
 * Before the match starts the XI is simply re-saved; once it is live the backend substitution is used.
 */
export function AdditionalPlayerButton({ match, side, xi, unavailableIds, bowlersOnly = false, onAdded }: {
  match: Match
  side: Side
  xi: PlayingXi
  /** Players who cannot be replaced right now (at the crease, bowling, already out, or picked on screen). */
  unavailableIds: number[]
  bowlersOnly?: boolean
  onAdded: (playerId: number) => void
}) {
  const [open, setOpen] = useState(false)
  // Without a named XI every squad player is already selectable.
  if (!xi.defined) return null
  return (
    <>
      <Button type="button" className={`${outline} ${small}`} onClick={() => setOpen(true)}>+ Additional players</Button>
      {open && (
        <AdditionalPlayerDialog match={match} side={side} xi={xi} unavailableIds={unavailableIds} bowlersOnly={bowlersOnly}
          onClose={() => setOpen(false)} onAdded={(id) => { setOpen(false); onAdded(id) }} />
      )}
    </>
  )
}

function AdditionalPlayerDialog({ match, side, xi, unavailableIds, bowlersOnly, onClose, onAdded }: {
  match: Match; side: Side; xi: PlayingXi; unavailableIds: number[]; bowlersOnly: boolean
  onClose: () => void; onAdded: (playerId: number) => void
}) {
  const live = match.status === 'LIVE'
  const entries = match.team1Id === side.id ? xi.team1 : xi.team2
  const incoming: Player[] = additionalCandidates(side.squad, entries, live, bowlersOnly)
  // Once live, anyone who has batted or bowled is off limits (the server enforces this too).
  const innings = useQuery({
    queryKey: ['innings', match.id],
    queryFn: () => api<Innings[]>(`/api/matches/${match.id}/innings`),
    enabled: live,
  })
  const deliveries = useQueries({
    queries: (innings.data ?? []).map((i) => ({
      queryKey: ['deliveries', i.id],
      queryFn: () => api<Delivery[]>(`/api/innings/${i.id}/deliveries`),
    })),
  })
  const loadingPlayed = live && (innings.isPending || deliveries.some((d) => d.isPending))
  const played = live ? playedIds(innings.data ?? [], deliveries.map((d) => d.data ?? [])) : new Set<number>()
  const outgoing: Player[] = side.players.filter((p) => !unavailableIds.includes(p.id) && !played.has(p.id))

  const [inId, setInId] = useState('')
  const [outId, setOutId] = useState('')
  const [reason, setReason] = useState('INJURY')

  const save = useSave(() => onAdded(Number(inId)))

  const submit = () => {
    if (live) {
      save.mutate({
        path: `/api/matches/${match.id}/substitutions`,
        body: { teamId: side.id, outPlayerId: Number(outId), inPlayerId: Number(inId), reason },
      })
      return
    }
    // Before the match starts the XI can simply be re-saved with the two players swapped.
    save.mutate({
      path: `/api/matches/${match.id}/playing-xi`,
      method: 'PUT',
      body: swapInXi(xi, match, side.id, Number(outId), Number(inId)),
    })
  }

  return (
    <Modal title={`Additional player for ${side.name}`} hideClose onClose={onClose}>
      <p className="mb-3 text-slate-600">
        Use this in an emergency when someone in the playing XI cannot continue. The new player replaces them, so the XI stays at 11
        {live ? ' and the replaced player cannot return in this match.' : '.'}
        {live && ' Players who have already batted or bowled cannot be replaced.'}
      </p>
      {save.error && <Alert>{save.error.message}</Alert>}
      {!loadingPlayed && live && outgoing.length === 0 && (
        <Alert>Everyone in the XI has already batted or bowled, or is busy right now, so nobody can be replaced.</Alert>
      )}
      {incoming.length === 0 ? (
        <Alert>
          {bowlersOnly ? 'No other squad player who can bowl is available.' : 'Every squad player is already in the XI or has played in this match.'}
        </Alert>
      ) : (
        <>
          <Select label="Additional player (from the squad)" value={inId} onChange={(e) => setInId(e.target.value)}>
            <option value="">Choose a player</option>
            {incoming.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </Select>
          <Select label="Replaces (playing XI)" value={outId} onChange={(e) => setOutId(e.target.value)}>
            <option value="">Choose a player</option>
            {outgoing.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </Select>
          {live && (
            <Select label="Reason" value={reason} onChange={(e) => setReason(e.target.value)}>
              <option value="INJURY">Injury</option>
              <option value="CONCUSSION">Concussion</option>
              <option value="OTHER">Other</option>
            </Select>
          )}
        </>
      )}
      <div className="mt-3 flex justify-between">
        <Button type="button" className={outline} onClick={onClose}>Cancel</Button>
        <Button type="button" disabled={!inId || !outId || save.isPending || loadingPlayed} onClick={submit}>Add to playing XI</Button>
      </div>
    </Modal>
  )
}
