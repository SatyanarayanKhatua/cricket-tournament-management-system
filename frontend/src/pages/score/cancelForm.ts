export interface CancelForm {
  reason: string
  adminUsername: string
  adminPassword: string
}

export const MIN_REASON = 3
export const MAX_REASON = 200

/** What is still missing before the match can be cancelled; empty when the form is complete. */
export function cancelFormProblems({ reason, adminUsername, adminPassword }: CancelForm): string[] {
  const problems: string[] = []
  const r = reason.trim()
  if (r.length < MIN_REASON) problems.push(`Write the reason (at least ${MIN_REASON} characters).`)
  if (r.length > MAX_REASON) problems.push(`The reason can be at most ${MAX_REASON} characters.`)
  if (!adminUsername.trim()) problems.push('Enter the administrator user ID.')
  if (!adminPassword) problems.push('Enter the administrator password.')
  return problems
}
