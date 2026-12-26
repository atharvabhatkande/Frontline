import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { DashboardSkeleton, EmptyState, ErrorState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Busy, Pager, SectionHeading } from '@/features/customer/ticket-ui'
import { useSession } from '@/hooks/use-session'
import { portals, roleLabels } from '@/routes/portals'
import { staffApi, staffKeys } from './staff-api'

export function AgentDirectory() {
  const { session } = useSession()
  const base = session ? portals[session.role].base : ''
  const [page, setPage] = useState(0)
  const result = useQuery({ queryKey: [...staffKeys.agents, page, 12], queryFn: ({ signal }) => staffApi.agents(page, 12, signal) })
  return <>
    <SectionHeading title="Agents" description="Review active agents and their current assignments." />
    {result.isPending ? <DashboardSkeleton /> : result.isError
      ? <ErrorState description={result.error.message} retry={() => void result.refetch()} />
      : result.data.data.length ? <>
        <Card><ul className="divide-y divide-border">
          {result.data.data.map((agent) => <li key={agent.agentId} className="flex flex-wrap items-center justify-between gap-3 px-5 py-4">
            <div className="min-w-0"><p className="break-all text-sm font-semibold">{agent.agentUsername}</p>
              <p className="mt-1 text-xs text-muted-foreground">{agent.ticketsAssigned.length} current assignments</p></div>
            <Button asChild variant="outline"><Link to={base + '/queue?agentId=' + agent.agentId}>View assignments</Link></Button>
          </li>)}
        </ul></Card>
        <Pager page={page} totalPages={result.data.totalPages} onPage={setPage} />
      </> : <EmptyState title="No active agents" description="Invite an agent to add them to the directory." />}
  </>
}

export function StaffDirectory() {
  const [page, setPage] = useState(0)
  const result = useQuery({ queryKey: [...staffKeys.accounts, page], queryFn: ({ signal }) => staffApi.accounts(page, signal) })
  return <>
    <SectionHeading title="Staff accounts" description="Review existing roles and account status. New staff join through invitations." />
    {result.isPending ? <Busy label="Loading staff accounts" /> : result.isError
      ? <ErrorState description={result.error.message} retry={() => void result.refetch()} />
      : result.data.data.length ? <>
        <Card><ul className="divide-y divide-border">
          {result.data.data.map((account) => <li key={account.id} className="flex flex-wrap items-center gap-3 px-5 py-4">
            <p className="min-w-0 flex-1 break-all text-sm font-semibold">{account.username}</p>
            <span className="ticket-badge badge-purple">{roleLabels[account.role]}</span>
            <span className={'ticket-badge ' + (account.enabled ? 'badge-green' : 'badge-neutral')}>{account.enabled ? 'Enabled' : 'Disabled'}</span>
          </li>)}
        </ul></Card>
        <Pager page={page} totalPages={result.data.totalPages} onPage={setPage} />
      </> : <EmptyState title="No staff accounts" description="Redeemed staff invitations appear here." />}
  </>
}
