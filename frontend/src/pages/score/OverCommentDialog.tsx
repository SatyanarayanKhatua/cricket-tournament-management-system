import { useState } from 'react'
import Modal from '../../components/Modal'
import { Alert, Button, outline } from '../../components/ui'
import { autoCorrect } from './spelling'
import { usePostComment } from './usePostComment'

/** Offered when an over ends, before the next bowler is chosen. Cancel simply skips it. */
export default function OverCommentDialog({ matchId, over, onClose }: { matchId: number; over: number; onClose: () => void }) {
  const [text, setText] = useState('')
  const post = usePostComment(matchId, onClose)
  const send = () => {
    if (text.trim() && !post.isPending) post.mutate(text)
  }

  return (
    <Modal title={`End of over ${over}: add commentary?`} hideClose onClose={onClose}>
      {post.error && <Alert>{post.error.message}</Alert>}
      <label htmlFor="over-commentary" className="mb-1 block text-xs font-semibold text-slate-600">Commentary</label>
      <input id="over-commentary" autoFocus maxLength={255} spellCheck autoCorrect="on" autoCapitalize="sentences"
        className="mb-4 w-full rounded-lg border border-slate-300 px-3 py-2 text-base sm:text-sm"
        value={text} onChange={(e) => setText(e.target.value)} onBlur={() => setText((t) => autoCorrect(t))}
        onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); send() } }}
        placeholder="e.g. Brilliant over, only 3 runs off it" />
      <div className="flex justify-between">
        <Button type="button" className={outline} onClick={onClose}>Cancel</Button>
        <Button type="button" disabled={!text.trim() || post.isPending} onClick={send}>
          {post.isPending ? 'Sending…' : 'Send'}
        </Button>
      </div>
    </Modal>
  )
}
