import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { zodResolver } from '@hookform/resolvers/zod'
import { Send } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { asApiError } from '@/api/errors'
import { ConfirmDialog } from '@/components/confirm-dialog'
import { EmptyState, ErrorState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { dateLabel } from '@/features/customer/ticket-model'
import { Busy, Field, fieldClass, InlineError, Pager, SectionHeading } from '@/features/customer/ticket-ui'
import { useSession } from '@/hooks/use-session'
import { roleLabels } from '@/routes/portals'
import { staffApi, staffKeys } from './staff-api'
import { invitationRoles } from './staff-permissions'

const schema = z.object({ email: z.email('Enter a valid email address.'), role: z.enum(['CUSTOMER', 'AGENT', 'MANAGER']) })

export function Invitations() {
  const { session } = useSession()
  const roles = session ? invitationRoles(session.role) : []
  const queries = useQueryClient()
  const [page, setPage] = useState(0)
  const [error, setError] = useState<string | null>(null)
  const [revoking, setRevoking] = useState<number | null>(null)
  const result = useQuery({ queryKey: [...staffKeys.invitations, page], queryFn: ({ signal }) => staffApi.invitations(page, signal) })
  const { register, handleSubmit, reset, formState: { errors, isSubmitting } } = useForm<z.infer<typeof schema>>({
    resolver: zodResolver(schema), defaultValues: { email: '', role: 'CUSTOMER' },
  })
  const submit = handleSubmit(async ({ email, role }) => {
    if (!roles.includes(role)) return
    setError(null)
    try {
      await staffApi.invite(email, role)
      reset()
      setPage(0)
      void queries.invalidateQueries({ queryKey: staffKeys.invitations })
      toast.success('Invitation sent')
    } catch (failure) { setError(asApiError(failure).message) }
  })
  async function revoke(id: number) {
    setRevoking(id)
    try {
      await staffApi.revoke(id)
      toast.success('Invitation revoked')
      if (result.data?.data.length === 1 && page > 0) setPage(page - 1)
    } catch (failure) {
      toast.error(asApiError(failure).message)
    } finally {
      void queries.invalidateQueries({ queryKey: staffKeys.invitations })
      setRevoking(null)
    }
  }

  return <>
    <SectionHeading title="Invitations" description="Invite new users and manage outstanding invitations." />
    <div className="grid items-start gap-5 xl:grid-cols-[minmax(16rem,21rem)_minmax(0,1fr)]">
      <Card className="p-5">
        <h2 className="font-semibold">Create invitation</h2>
        <p className="mt-1 text-sm text-muted-foreground">The recipient receives a single-use code valid for 50 minutes.</p>
        <form onSubmit={submit} noValidate className="mt-4 space-y-3">
          {error && <InlineError message={error} />}
          <Field id="invite-email" label="Email address" error={errors.email?.message}>
            <Input id="invite-email" type="email" maxLength={255} {...register('email', { setValueAs: (value: string) => value.trim() })}
              aria-invalid={!!errors.email} aria-describedby={errors.email ? 'invite-email-error' : undefined} />
          </Field>
          <Field id="invite-role" label="Role">
            <select id="invite-role" className={fieldClass} {...register('role')}>
              {roles.map((role) => <option key={role} value={role}>{roleLabels[role]}</option>)}
            </select>
          </Field>
          <Button type="submit" disabled={isSubmitting}><Send /> {isSubmitting ? 'Sending…' : 'Send invitation'}</Button>
        </form>
      </Card>
      <section aria-labelledby="pending-invitations">
        <header className="mb-3"><h2 id="pending-invitations" className="font-semibold">Pending invitations</h2>
          <p className="text-sm text-muted-foreground">{session?.role === 'SUPER_ADMIN' ? 'Outstanding invitations across the desk.' : 'Outstanding invitations you created.'}</p></header>
        {result.isPending ? <Busy label="Loading invitations" /> : result.isError
          ? <ErrorState description={result.error.message} retry={() => void result.refetch()} />
          : result.data.data.length ? <>
            <Card><ul className="divide-y divide-border">
              {result.data.data.map((invite) => <li key={invite.id} className="flex flex-wrap items-center justify-between gap-3 px-5 py-4">
                <div className="min-w-0"><p className="break-all text-sm font-semibold">{invite.email}</p>
                  <p className="mt-1 text-xs text-muted-foreground">{roleLabels[invite.role]} · Expires {dateLabel(invite.expiresAt)}</p></div>
                <ConfirmDialog title="Revoke invitation?" description={'The code sent to ' + invite.email + ' will stop working.'}
                  trigger={<Button variant="outline" disabled={revoking !== null} aria-label={'Revoke invitation for ' + invite.email}>Revoke</Button>}
                  confirm="Revoke invitation" onConfirm={() => void revoke(invite.id)} />
              </li>)}
            </ul></Card>
            <Pager page={page} totalPages={result.data.totalPages} onPage={setPage} />
          </> : <EmptyState title="No pending invitations" description="Redeemed, revoked, and expired invitations are removed from this list." />}
      </section>
    </div>
  </>
}
