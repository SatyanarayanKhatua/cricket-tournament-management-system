import type { ComponentProps, ReactNode } from 'react'

export function Card({ className = '', ...props }: ComponentProps<'div'>) {
  return <div className={`rounded-xl border border-slate-200 bg-white p-4 ${className}`} {...props} />
}

export function Button({ className = '', ...props }: ComponentProps<'button'>) {
  return (
    <button
      className={`cursor-pointer rounded-lg bg-emerald-700 px-4 py-2 font-semibold text-white hover:bg-emerald-800 disabled:cursor-default disabled:opacity-60 ${className}`}
      {...props}
    />
  )
}

export function Field({ label, error, ...props }: ComponentProps<'input'> & { label: string; error?: string }) {
  return (
    <label className="mb-3 block">
      <span className="mb-1 block text-xs font-semibold text-slate-600">{label}</span>
      <input
        className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-base sm:text-sm"
        aria-invalid={!!error}
        {...props}
      />
      {error && <span className="mt-1 block text-xs text-red-600">{error}</span>}
    </label>
  )
}

export function Alert({ children, tone = 'error' }: { children: ReactNode; tone?: 'error' | 'success' }) {
  const colors = tone === 'error' ? 'bg-red-50 text-red-700' : 'bg-emerald-50 text-emerald-800'
  return (
    <p role="alert" className={`mb-3 rounded-lg px-3 py-2 ${colors}`}>
      {children}
    </p>
  )
}

export function FormCard({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Card className="mx-auto mt-6 max-w-sm p-6 sm:mt-14">
      <h1 className="mb-4 text-2xl font-bold">{title}</h1>
      {children}
    </Card>
  )
}
