import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router-dom'
import { z } from 'zod'
import { api } from '../api/client'
import { Alert, Button, Field, FormCard } from '../components/ui'
import { mismatch, newPassword } from './passwordRules'

const schema = z
  .object({
    username: z.string().trim().min(3, 'Username must be 3 to 50 characters').max(50, 'Username must be 3 to 50 characters'),
    password: newPassword,
    confirm: z.string(),
  })
  .refine((v) => v.password === v.confirm, mismatch)

export default function Register() {
  const [done, setDone] = useState('')
  const { register, handleSubmit, setError, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(schema),
    defaultValues: { username: '', password: '', confirm: '' },
  })

  const submit = handleSubmit(async ({ username, password }) => {
    try {
      const res = await api<{ message: string }>('/api/auth/register', { method: 'POST', body: { username, password } })
      setDone(res.message)
    } catch (e) {
      setError('root', { message: (e as Error).message })
    }
  })

  if (done) {
    return (
      <FormCard title="Waiting for approval">
        <Alert tone="success">{done}</Alert>
        <Link to="/" className="text-emerald-700 underline">Back to home</Link>
      </FormCard>
    )
  }

  return (
    <FormCard title="Register as scorer">
      <form onSubmit={submit} noValidate>
        {errors.root && <Alert>{errors.root.message}</Alert>}
        <Field label="Username" autoComplete="username" error={errors.username?.message} {...register('username')} />
        <Field label="Password" type="password" autoComplete="new-password" error={errors.password?.message} {...register('password')} />
        <Field label="Confirm password" type="password" autoComplete="new-password" error={errors.confirm?.message} {...register('confirm')} />
        <Button className="w-full" disabled={isSubmitting}>{isSubmitting ? 'Creating…' : 'Create account'}</Button>
      </form>
      <p className="mt-4 text-amber-700">An admin must approve your account before you can log in.</p>
    </FormCard>
  )
}
