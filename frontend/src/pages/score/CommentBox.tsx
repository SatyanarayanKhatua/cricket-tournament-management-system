import { Alert, Button } from '../../components/ui'
import { autoCorrect } from './spelling'
import { usePostComment } from './usePostComment'

/**
 * The scorer's commentary box. Send posts the text to viewers straight away (a break, rain, a milestone).
 * Text that is still in the box when the next ball is scored is saved with that ball instead.
 */
export default function CommentBox({ matchId, value, onChange, attachNote = true }: {
  matchId: number
  value: string
  onChange: (text: string) => void
  /** False where no ball can be scored (between innings), so the note is only ever sent. */
  attachNote?: boolean
}) {
  const post = usePostComment(matchId, () => onChange(''))
  const send = () => {
    if (value.trim() && !post.isPending) post.mutate(value)
  }

  return (
    <div className="mt-3">
      <label htmlFor="commentary" className="mb-1 block text-xs font-semibold text-slate-600">Commentary (optional)</label>
      <div className="flex gap-2">
        <input id="commentary" className="min-w-0 flex-1 rounded-lg border border-slate-300 px-3 py-2 text-base sm:text-sm" maxLength={255}
          spellCheck autoCorrect="on" autoCapitalize="sentences"
          value={value} onChange={(e) => onChange(e.target.value)}
          onBlur={() => onChange(autoCorrect(value))}
          onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); send() } }}
          placeholder="e.g. Drinks break, or a note on the ball" />
        <Button type="button" className="shrink-0" disabled={!value.trim() || post.isPending} onClick={send}>
          {post.isPending ? 'Sending…' : 'Send'}
        </Button>
      </div>
      {post.error && <Alert>{post.error.message}</Alert>}
      <span className="mt-1 block text-xs text-slate-500">
        {attachNote
          ? 'Send shows it to viewers right now. Text left in the box is saved with the next ball you score.'
          : 'Send shows it to viewers right now.'}
      </span>
    </div>
  )
}
