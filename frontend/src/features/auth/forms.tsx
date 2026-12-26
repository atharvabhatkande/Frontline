import { useState, type ComponentProps } from 'react'
import { ArrowRight, CircleAlert, Eye, EyeOff, LoaderCircle } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import { useForm, type UseFormSetError } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { toast } from 'sonner'
import { authApi } from '@/api/auth'
import { asApiError } from '@/api/errors'
import { sessionStore } from '@/auth/session'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { useSession } from '@/hooks/use-session'
import type { AccountKind } from '@/types/api'

const loginSchema = z.object({
  username: z.email('Enter a valid email address.'),
  password: z.string().min(1, 'Enter your password.'),
})

const registrationSchema = loginSchema.extend({
  password: z.string().min(6, 'Use at least 6 characters.'),
  code: z.string().trim().min(1, 'Enter your invitation code.'),
  firstName: z.string().trim(),
  lastName: z.string().trim(),
  phoneNumber: z.string().trim(),
})

type LoginValues = z.infer<typeof loginSchema>
type RegistrationValues = z.infer<typeof registrationSchema>

function Field({ label, error, hint, ...props }: ComponentProps<typeof Input> &
  { label: string; id: string; error?: string; hint?: string }) {
  const describedBy = error ? props.id + '-error' : hint ? props.id + '-hint' : undefined
  return <div className="min-w-0 space-y-1.5">
    <label htmlFor={props.id} className="block text-sm font-semibold">{label}</label>
    <Input {...props} aria-invalid={!!error} aria-describedby={describedBy} />
    {error ? <p id={describedBy} className="text-xs text-danger">{error}</p>
      : hint ? <p id={describedBy} className="text-xs text-muted-foreground">{hint}</p> : null}
  </div>
}

function PasswordField({ error, ...props }: ComponentProps<typeof Input> & { error?: string }) {
  const [visible, setVisible] = useState(false)
  const Icon = visible ? EyeOff : Eye
  return <div className="relative">
    <Field {...props} label="Password" id="password" placeholder="Enter your password"
      error={error} type={visible ? 'text' : 'password'} className="pr-12" />
    <Button type="button" size="icon" variant="ghost" className="absolute right-0.5 top-7"
      onClick={() => setVisible(!visible)} aria-pressed={visible} aria-label={visible ? 'Hide password' : 'Show password'}>
      <Icon />
    </Button>
  </div>
}

function Notice({ message }: { message?: string | null }) {
  return message ? <p role="alert" className="flex gap-2 rounded-lg border border-danger/20 bg-danger/5 px-3 py-2.5 text-sm text-danger">
    <CircleAlert size={16} className="mt-0.5 shrink-0" />{message}
  </p> : null
}

function Submit({ busy, children }: { busy: boolean; children: string }) {
  return <Button type="submit" size="lg" disabled={busy} className="w-full justify-between">
    <span>{busy ? 'Please wait…' : children}</span>
    {busy ? <LoaderCircle className="motion-safe:animate-spin" /> : <ArrowRight />}
  </Button>
}

function applyFailure<T extends LoginValues>(
  error: unknown, setError: UseFormSetError<T>, fields: readonly (keyof T)[],
) {
  const failure = asApiError(error)
  for (const issue of failure.issues) {
    if (issue.field && fields.includes(issue.field as keyof T)) {
      setError(issue.field as Parameters<typeof setError>[0], { message: issue.message })
    }
  }
  if (!failure.issues.length || failure.issues.some((issue) => !issue.field || !fields.includes(issue.field as keyof T))) {
    setError('root', { message: failure.message })
  }
}

export function LoginForm({ kind }: { kind: AccountKind }) {
  const { reason } = useSession()
  const { register, handleSubmit, setError, formState: { errors, isSubmitting } } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema), defaultValues: { username: '', password: '' },
  })

  const submit = handleSubmit(async ({ username, password }) => {
    try {
      await sessionStore.login(kind, { username, password })
      toast.success('Signed in to Frontline')
    } catch (error) {
      applyFailure(error, setError, ['username', 'password'])
    }
  })

  return <form className="space-y-4" onSubmit={submit} noValidate>
    <Notice message={errors.root?.message ?? reason} />
    <Field {...register('username', { setValueAs: (value: string) => value.trim() })}
      id="username" label="Email address" type="email" autoComplete="username"
      placeholder="you@frontline.com" error={errors.username?.message} />
    <PasswordField {...register('password')} autoComplete="current-password" error={errors.password?.message} />
    <Submit busy={isSubmitting}>Sign in</Submit>
  </form>
}

export function RegistrationForm({ kind }: { kind: AccountKind }) {
  const navigate = useNavigate()
  const customer = kind === 'customer'
  const schema = registrationSchema.superRefine((data, context) => {
    if (!customer) return
    for (const [field, message] of [
      ['firstName', 'Enter your first name.'], ['lastName', 'Enter your last name.'],
      ['phoneNumber', 'Enter your phone number.'],
    ] as const) {
      if (!data[field]) context.addIssue({ code: 'custom', path: [field], message })
    }
    if (data.phoneNumber.length > 10) {
      context.addIssue({ code: 'custom', path: ['phoneNumber'], message: 'Use at most 10 characters.' })
    }
  })
  const { register, handleSubmit, setError, formState: { errors, isSubmitting } } = useForm<RegistrationValues>({
    resolver: zodResolver(schema),
    defaultValues: { username: '', password: '', code: '', firstName: '', lastName: '', phoneNumber: '' },
  })

  const submit = handleSubmit(async ({ firstName, lastName, phoneNumber, ...base }) => {
    try {
      await authApi.register(kind, customer ? { ...base, firstName, lastName, phoneNumber } : base)
      toast.success('Invitation redeemed. Sign in to continue.')
      navigate('/auth/' + kind + '/login', { replace: true })
    } catch (error) {
      applyFailure(error, setError, customer
        ? ['username', 'password', 'code', 'firstName', 'lastName', 'phoneNumber']
        : ['username', 'password', 'code'])
    }
  })

  return <form onSubmit={submit} noValidate className="space-y-4">
    <Notice message={errors.root?.message} />
    {customer && <div className="grid gap-3 sm:grid-cols-2">
      <Field {...register('firstName')} id="firstName" label="First name" autoComplete="given-name" error={errors.firstName?.message} />
      <Field {...register('lastName')} id="lastName" label="Last name" autoComplete="family-name" error={errors.lastName?.message} />
    </div>}
    <Field {...register('username', { setValueAs: (value: string) => value.trim() })} id="username"
      label="Email address" type="email" placeholder="you@frontline.com" autoComplete="username" error={errors.username?.message} />
    {customer && <Field {...register('phoneNumber')} id="phoneNumber" label="Phone number" type="tel"
      autoComplete="tel-national" maxLength={10} error={errors.phoneNumber?.message} />}
    <Field {...register('code')} id="code" label="Invitation code" autoComplete="off" error={errors.code?.message} />
    <PasswordField {...register('password')} autoComplete="new-password" error={errors.password?.message} />
    <Submit busy={isSubmitting}>Redeem invitation</Submit>
  </form>
}

export function AuthLink({ to, children }: { to: string; children: string }) {
  return <Link to={to} className="rounded font-semibold text-primary underline-offset-4 hover:underline focus-visible:outline-2 focus-visible:outline-ring">{children}</Link>
}
