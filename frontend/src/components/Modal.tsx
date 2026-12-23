import { useEffect, useRef, type ReactNode } from 'react'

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
      className="m-auto max-h-[92dvh] w-[min(620px,94vw)] overflow-y-auto rounded-2xl p-5 text-slate-900 backdrop:bg-slate-900/55">
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="text-xl font-bold">{title}</h2>
        {!hideClose && <button type="button" className="cursor-pointer text-emerald-700 underline" onClick={onClose}>Close</button>}
      </div>
      {children}
    </dialog>
  )
}
