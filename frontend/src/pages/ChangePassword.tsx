import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Navigate } from 'react-router-dom'
import { z } from 'zod'
import { api } from '../api/client'
import type { Session } from '../api/types'
import { setSession } from '../auth/sessionStore'
import { useSession } from '../auth/useAuth'
import { Alert, Button, Field, FormCard } from '../components/ui'
import { mismatch, newPassword } from './passwordRules'

const schema = z
  .object({
    currentPassword: z.string().min(1, 'Current password is required'),
    newPassword,
    confirm: z.string(),
  })
  .refine((v) => v.newPassword === v.confirm, mismatch)

export default function ChangePassword() {
  const session = useSession()
  const [done, setDone] = useState(false)
  const { register, handleSubmit, setError, reset, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(schema),
    defaultValues: { currentPassword: '', newPassword: '', confirm: '' },
  })

  if (!session) return <Navigate to="/login" replace state={{ from: '/change-password' }} />

  const submit = handleSubmit(async ({ currentPassword, newPassword }) => {
    setDone(false)
    try {
      // The old tokens stop working, so store the new ones.
      setSession(await api<Session>('/api/auth/change-password', { method: 'POST', body: { currentPassword, newPassword } }))
      reset()
      setDone(true)
    } catch (e) {
      setError('root', { message: (e as Error).message })
    }
  })

  return (
    <FormCard title="Change password">
      <form onSubmit={submit} noValidate>
        {errors.root && <Alert>{errors.root.message}</Alert>}
        {done && <Alert tone="success">Password updated.</Alert>}
        <Field label="Current password" type="password" autoComplete="current-password" error={errors.currentPassword?.message} {...register('currentPassword')} />
        <Field label="New password" type="password" autoComplete="new-password" error={errors.newPassword?.message} {...register('newPassword')} />
        <Field label="Confirm new password" type="password" autoComplete="new-password" error={errors.confirm?.message} {...register('confirm')} />
        <Button className="w-full" disabled={isSubmitting}>{isSubmitting ? 'Updating…' : 'Update password'}</Button>
      </form>
    </FormCard>
  )
}
