import { Building2, UserRound } from 'lucide-react'
import { Link, Navigate, useParams } from 'react-router-dom'
import { AuthLink, LoginForm, RegistrationForm } from '@/features/auth/forms'
import { useSession } from '@/hooks/use-session'
import { cn } from '@/lib/utils'
import { portals } from '@/routes/portals'

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const { kind } = useParams()
  const { session } = useSession()
  if (session) return <Navigate to={portals[session.role].base} replace />
  if (kind !== 'customer' && kind !== 'staff') return <Navigate to={'/auth/customer/' + mode} replace />
  const registering = mode === 'register'
  return <section className="w-full max-w-[400px]">
    <h1 className="text-[36px] font-semibold leading-tight tracking-[-0.055em] sm:text-[42px]">
      {registering ? 'Redeem invitation' : 'Sign in to Frontline'}
    </h1>
    <p className="mt-2.5 text-[15px] leading-6 text-muted-foreground">
      {registering ? 'Use the email address and code from your invitation.'
        : 'Choose your account type to access your workspace.'}
    </p>
    <nav aria-label="Account type" className="my-7 grid grid-cols-2 gap-1 rounded-[10px] border border-border bg-muted p-1">
      {([{ id: 'customer', label: 'Customer', Icon: UserRound }, { id: 'staff', label: 'Staff', Icon: Building2 }] as const)
        .map(({ id, label, Icon }) => <Link key={id} to={'/auth/' + id + '/' + mode}
          aria-current={kind === id ? 'page' : undefined}
          className={cn('flex h-9 items-center justify-center gap-2 rounded-[7px] px-2 text-sm font-medium outline-none focus-visible:ring-2 focus-visible:ring-ring',
            kind === id ? 'bg-card text-foreground shadow-sm' : 'text-muted-foreground hover:text-foreground')}>
          <Icon size={16} /> {label}
        </Link>)}
    </nav>
    {registering ? <RegistrationForm key={kind} kind={kind} /> : <LoginForm key={kind} kind={kind} />}
    <p className="mt-6 border-t border-border pt-5 text-sm text-muted-foreground">
      {registering ? 'Already registered? ' : 'Have an invitation? '}
      <AuthLink to={'/auth/' + kind + '/' + (registering ? 'login' : 'register')}>
        {registering ? 'Sign in' : 'Redeem your invitation'}
      </AuthLink>
    </p>
  </section>
}
