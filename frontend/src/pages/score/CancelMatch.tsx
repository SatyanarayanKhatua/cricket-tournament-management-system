import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../../api/client'
import type { Match } from '../../api/types'
import Modal from '../../components/Modal'
import { Alert, Button, Field, outline } from '../../components/ui'
import { MAX_REASON, cancelFormProblems } from './cancelForm'

/**
 * A red CANCEL MATCH button for a match that cannot be finished (rain, a forfeit ...). A scorer can
 * start it, but it only goes through with a reason and an administrator's user ID and password.
 */
export default function CancelMatchButton({ match }: { match: Match }) {
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const [adminUsername, setAdminUsername] = useState('')
  const [adminPassword, setAdminPassword] = useState('')
  const queryClient = useQueryClient()

  const cancel = useMutation({
    mutationFn: () =>
      api(`/api/matches/${match.id}/cancel`, {
        method: 'POST',
        body: { reason: reason.trim(), adminUsername: adminUsername.trim(), adminPassword },
      }),
    onSuccess: async () => {
      setOpen(false)
      await queryClient.invalidateQueries()
    },
    // a wrong password must be typed again, never left in the box
    onError: () => setAdminPassword(''),
  })

  // only a match that has not finished can be abandoned
  if (match.status !== 'SCHEDULED' && match.status !== 'LIVE') return null

  const problems = cancelFormProblems({ reason, adminUsername, adminPassword })
  const close = () => {
    if (cancel.isPending) return
    setOpen(false)
    setAdminPassword('')
    cancel.reset()
  }

  return (
    <>
      <button
        type="button"
        onClick={() => setOpen(true)}
        className="w-full cursor-pointer rounded-lg bg-bad px-4 py-2.5 font-extrabold tracking-wide text-white shadow-sm transition hover:brightness-110"
      >
        CANCEL MATCH
      </button>

      {open && (
        <Modal title="Cancel this match?" hideClose onClose={close}>
          <p className="mb-3 rounded-lg border border-bad/30 bg-red-50 px-3 py-2 text-bad">
            <b>Warning:</b> this abandons {match.team1Name} v {match.team2Name} for everyone. The reason you write is shown to
            all viewers, and a match that has started is recorded as no result. It cannot be undone.
            An administrator must approve it.
          </p>
          {cancel.error && <Alert>{cancel.error.message}</Alert>}
          <form
            onSubmit={(e) => {
              e.preventDefault()
              if (!problems.length && !cancel.isPending) cancel.mutate()
            }}
            autoComplete="off"
          >
            <Field label={`Reason for cancelling (shown to viewers, up to ${MAX_REASON} characters)`} maxLength={MAX_REASON}
              placeholder="e.g. Heavy rain, ground unfit for play" value={reason} onChange={(e) => setReason(e.target.value)} />
            <div className="grid gap-x-3 sm:grid-cols-2">
              <Field label="Administrator user ID" autoComplete="off" value={adminUsername} onChange={(e) => setAdminUsername(e.target.value)} />
              <Field label="Administrator password" type="password" autoComplete="new-password" value={adminPassword}
                onChange={(e) => setAdminPassword(e.target.value)} />
            </div>
            <div className="mt-2 flex justify-between gap-2">
              <Button type="button" className={outline} onClick={close} disabled={cancel.isPending}>Keep the match</Button>
              <button
                type="submit"
                disabled={problems.length > 0 || cancel.isPending}
                title={problems[0]}
                className="cursor-pointer rounded-lg bg-bad px-4 py-2 font-extrabold text-white shadow-sm transition hover:brightness-110 disabled:cursor-default disabled:opacity-50"
              >
                {cancel.isPending ? 'Checking…' : 'Cancel the match'}
              </button>
            </div>
          </form>
        </Modal>
      )}
    </>
  )
}
