import { useEffect, useRef, type ReactNode } from 'react'
import { smallButton } from './ui'

/** A native dialog, which gives focus trapping and Escape to close. */
/** `hideClose` removes the corner Close link for dialogs that have their own buttons; Escape still closes. */
export default function Modal({ title, onClose, hideClose = false, children }: {
  title: string; onClose: () => void; hideClose?: boolean; children: ReactNode
}) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const dialog = ref.current
    dialog?.showModal()
    return () => dialog?.close()
  }, [])

  return (
    <dialog ref={ref} aria-label={title} onCancel={(e) => { e.preventDefault(); onClose() }}
      className="m-auto max-h-[92dvh] w-[min(620px,94vw)] overflow-y-auto rounded-2xl border border-line-strong bg-panel p-5 text-ink backdrop:bg-black/65 backdrop:backdrop-blur-sm">
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="text-xl font-bold">{title}</h2>
        {!hideClose && <button type="button" className={smallButton} onClick={onClose}>Close</button>}
      </div>
      {children}
    </dialog>
  )
}
