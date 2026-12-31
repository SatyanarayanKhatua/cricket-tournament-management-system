import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { login } from '../auth/useAuth'
import { Alert, Button, Field, FormCard, smallButton } from '../components/ui'

const schema = z.object({
  username: z.string().trim().min(1, 'Username is required'),
  password: z.string().min(1, 'Password is required'),
})

export default function Login() {
  const navigate = useNavigate()
  const from = (useLocation().state as { from?: string } | null)?.from ?? '/'
  const { register, handleSubmit, setError, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(schema),
    defaultValues: { username: '', password: '' },
  })

  const submit = handleSubmit(async ({ username, password }) => {
    try {
      await login(username, password)
      navigate(from, { replace: true })
    } catch (e) {
      setError('root', { message: (e as Error).message })
    }
  })

  return (
    <FormCard title="Log in">
      <form onSubmit={submit} noValidate>
        {errors.root && <Alert>{errors.root.message}</Alert>}
        <Field label="Username" autoComplete="username" error={errors.username?.message} {...register('username')} />
        <Field label="Password" type="password" autoComplete="current-password" error={errors.password?.message} {...register('password')} />
        <Button className="w-full" disabled={isSubmitting}>{isSubmitting ? 'Logging in…' : 'Log in'}</Button>
      </form>
      <p className="mt-4 flex items-center gap-2 text-muted">New scorer? <Link to="/register" className={smallButton}>Register</Link></p>
    </FormCard>
  )
}
