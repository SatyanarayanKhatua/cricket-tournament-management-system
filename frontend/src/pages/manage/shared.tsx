import type { ReactNode } from 'react'
import { useSearchParams } from 'react-router-dom'
import type { Tournament } from '../../api/types'
import { Alert, Button, Card, Select, outline, small } from '../../components/ui'
import { useTournaments } from '../../api/hooks'

/** The tournament being managed is kept in the URL so it survives reloads and tab changes. */
export function TournamentPicker({ children }: { children: (tournament: Tournament) => ReactNode }) {
  const { data, error, isPending } = useTournaments()
  const [params, setParams] = useSearchParams()

  if (error) return <Alert>{error.message}</Alert>
  if (isPending) return <p className="text-slate-500">Loading…</p>
  if (!data.length) return <p className="text-slate-500">Create a tournament first.</p>
  const selected = data.find((t) => t.id === Number(params.get('tournament'))) ?? data[0]

  return (
    <>
      <div className="max-w-xs">
        <Select label="Tournament" value={selected.id} onChange={(e) => setParams({ tournament: e.target.value })}>
          {data.map((t) => <option key={t.id} value={t.id}>{t.name} ({t.format})</option>)}
        </Select>
      </div>
      {/* keyed so that half-filled forms never carry over to another tournament */}
      <div key={selected.id}>{children(selected)}</div>
    </>
  )
}

export function Table({ heads, empty, children, rows }: { heads: string[]; empty: string; rows: number; children: ReactNode }) {
  if (!rows) return <p className="text-slate-500">{empty}</p>
  return (
    <div className="overflow-x-auto">
      <table className="w-full text-left [&_td]:p-2 [&_tbody_tr]:border-t [&_tbody_tr]:border-slate-100">
        <thead className="text-xs uppercase text-slate-500">
          <tr>{heads.map((h, i) => <th key={i} className="p-2">{h}</th>)}</tr>
        </thead>
        <tbody>{children}</tbody>
      </table>
    </div>
  )
}

export function RowActions({ name, onEdit, onDelete }: { name: string; onEdit?: () => void; onDelete?: () => void }) {
  return (
    <div className="flex justify-end gap-2">
      {onEdit && <Button type="button" className={`${outline} ${small}`} aria-label={`Edit ${name}`} onClick={onEdit}>Edit</Button>}
      {onDelete && (
        <Button type="button" className={`${outline} ${small}`} aria-label={`Delete ${name}`}
          onClick={() => window.confirm(`Delete ${name}? This cannot be undone.`) && onDelete()}>
          Delete
        </Button>
      )}
    </div>
  )
}

export function Panel({ title, children, onCancel, cancelLabel = 'Cancel' }: { title: string; children: ReactNode; onCancel?: () => void; cancelLabel?: string }) {
  return (
    <Card>
      <div className="mb-3 flex items-center justify-between">
        <h2 className="text-base font-bold">{title}</h2>
        {onCancel && <button type="button" className="cursor-pointer text-emerald-700 underline" onClick={onCancel}>{cancelLabel}</button>}
      </div>
      {children}
    </Card>
  )
}
