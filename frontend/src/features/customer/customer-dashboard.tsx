import { useQueries, useQuery } from '@tanstack/react-query'
import { ArrowRight, CheckCircle2, CircleDot, Inbox, LockKeyhole, Plus } from 'lucide-react'
import { Link } from 'react-router-dom'
import { DashboardSkeleton, EmptyState, ErrorState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { customerKeys, ticketsApi, type TicketListParams } from './ticket-api'
import { SectionHeading, TicketTable } from './ticket-ui'
import { useTicketSocket } from '@/hooks/use-ticket-socket'

const summaries = [
  { label: 'All tickets', icon: Inbox, status: undefined },
  { label: 'Open', icon: CircleDot, status: 'OPEN' },
  { label: 'Resolved', icon: CheckCircle2, status: 'RESOLVED' },
  { label: 'Closed', icon: LockKeyhole, status: 'CLOSED' },
] as const

export function CustomerDashboard() {
  useTicketSocket()
  const counts = useQueries({ queries: summaries.map(({ status }) => {
    const params: TicketListParams = { status, page: 0, size: 1, name: 'id', sortDirection: 'desc' }
    return { queryKey: customerKeys.list(params), queryFn: ({ signal }: { signal: AbortSignal }) => ticketsApi.list(params, signal) }
  }) })
  const recentParams = { page: 0, size: 5, name: 'updatedAt', sortDirection: 'desc' } as const
  const recent = useQuery({ queryKey: customerKeys.list(recentParams), queryFn: ({ signal }) => ticketsApi.list(recentParams, signal) })

  return <>
    <SectionHeading title="Your support workspace" description="Track your requests and follow up with the support team."
      action={<Button asChild><Link to="/customer/tickets/new"><Plus /> New ticket</Link></Button>} />
    <section aria-label="Ticket summary" className="mb-8 grid grid-cols-2 gap-3 xl:grid-cols-4">
      {summaries.map(({ label, icon: Icon }, index) => {
        const query = counts[index]
        return <Card key={label} className="min-w-0 p-4 sm:p-5">
          <div className="flex items-center gap-2.5 text-sm font-medium text-muted-foreground">
            <Icon size={18} className="shrink-0 text-primary" aria-hidden="true" />{label}
          </div>
          {query.isPending ? <div role="status" aria-label={'Loading ' + label.toLowerCase()} className="mt-3 h-8 w-12 rounded bg-muted motion-safe:animate-pulse" />
            : query.isError ? <button type="button" className="mt-3 text-sm text-danger underline" onClick={() => void query.refetch()}>Retry count</button>
              : <p className="mt-2 text-3xl font-semibold tracking-tight tabular-nums">{query.data.totalElements}</p>}
        </Card>
      })}
    </section>
    <section aria-labelledby="recent-tickets">
      <header className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div><h2 id="recent-tickets" className="text-lg font-semibold">Recent tickets</h2>
          <p className="text-sm text-muted-foreground">Your most recently updated requests.</p></div>
        <Button asChild variant="ghost"><Link to="/customer/tickets">View all tickets <ArrowRight /></Link></Button>
      </header>
      {recent.isPending ? <DashboardSkeleton />
        : recent.isError ? <ErrorState description={recent.error.message} retry={() => void recent.refetch()} />
          : recent.data.data.length ? <TicketTable tickets={recent.data.data} />
            : <EmptyState title="No tickets yet" description="Open a request to start a conversation with support."
                action={<Button asChild variant="outline"><Link to="/customer/tickets/new">Create a ticket</Link></Button>} />}
    </section>
  </>
}
