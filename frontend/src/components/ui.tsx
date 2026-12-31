import type { ComponentProps, ReactNode } from 'react'

export function Card({ className = '', ...props }: ComponentProps<'div'>) {
  return (
    <div
      className={`rounded-2xl border border-line bg-surface p-4 shadow-[0_8px_24px_rgb(20_83_45_/_0.07)] ${className}`}
      {...props}
    />
  )
}

export function Button({ className = '', ...props }: ComponentProps<'button'>) {
  return (
    <button
      className={`cursor-pointer rounded-lg bg-accent px-4 py-2 font-bold text-white shadow-sm transition hover:brightness-110 disabled:cursor-default disabled:opacity-50 ${className}`}
      {...props}
    />
  )
}

/** A short explanation shown under a field, so people know what to enter. */
function HintText({ children }: { children?: ReactNode }) {
  return children ? <span className="mt-1 block text-xs leading-5 text-soft">{children}</span> : null
}

export function Field({ label, error, hint, ...props }: ComponentProps<'input'> & { label: string; error?: string; hint?: ReactNode }) {
  return (
    <label className="mb-3 block min-w-0">
      <span className="mb-1 block text-xs font-semibold text-muted">{label}</span>
      <input
        className="w-full rounded-lg border border-line-strong bg-surface px-3 py-2 text-base text-ink focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30 sm:text-sm"
        aria-invalid={!!error}
        {...props}
      />
      <HintText>{hint}</HintText>
      {error && <span className="mt-1 block text-xs text-bad">{error}</span>}
    </label>
  )
}

export function Alert({ children, tone = 'error' }: { children: ReactNode; tone?: 'error' | 'success' }) {
  const colors = tone === 'error' ? 'border-bad/25 bg-red-50 text-bad' : 'border-good/30 bg-tint text-deep'
  return (
    <p role="alert" className={`mb-3 rounded-lg border px-3 py-2 ${colors}`}>
      {children}
    </p>
  )
}

export function FormCard({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Card className="rise-in mx-auto mt-6 max-w-sm p-6 sm:mt-14">
      <h1 className="mb-4 text-2xl font-bold text-deep">{title}</h1>
      {children}
    </Card>
  )
}

export function Select({ label, error, hint, children, ...props }: ComponentProps<'select'> & { label: string; error?: string; hint?: ReactNode }) {
  return (
    <label className="mb-3 block min-w-0">
      <span className="mb-1 block text-xs font-semibold text-muted">{label}</span>
      <select
        className="w-full rounded-lg border border-line-strong bg-surface px-3 py-2 text-base text-ink focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30 sm:text-sm"
        aria-invalid={!!error}
        {...props}
      >
        {children}
      </select>
      <HintText>{hint}</HintText>
      {error && <span className="mt-1 block text-xs text-bad">{error}</span>}
    </label>
  )
}

export function Check({ label, hint, ...props }: ComponentProps<'input'> & { label: string; hint?: ReactNode }) {
  return (
    <label className="mb-2 block rounded-lg border border-line px-3 py-2">
      <span className="flex items-center gap-2">
        <input type="checkbox" className="size-4 accent-green-700" {...props} />
        {label}
      </span>
      <HintText>{hint}</HintText>
    </label>
  )
}

export const outline = 'border border-line-strong !bg-surface !text-ink !shadow-none hover:!bg-tint'
export const small = '!px-3 !py-1 text-xs'

/** For a <Link> that does something (open a page): shaped like a button so it does not read as plain text. */
const linkBase = 'inline-block cursor-pointer rounded-lg px-4 py-2 text-center font-bold transition'
export const linkButton = `${linkBase} bg-accent text-white shadow-sm hover:brightness-110`
export const linkButtonOutline = `${linkBase} border border-line-strong bg-surface text-ink hover:bg-tint`
/** A smaller outlined button for "Back", "Close" and "Cancel". */
export const smallButton = 'inline-block cursor-pointer rounded-lg border border-line-strong bg-surface px-3 py-1 text-sm font-bold text-ink transition hover:bg-tint'
