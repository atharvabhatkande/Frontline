import { useQuery } from '@tanstack/react-query'
import { Plus, Search } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { DashboardSkeleton, EmptyState, ErrorState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import type { TicketStatus } from '@/types/api'
import { customerKeys, ticketsApi, type TicketListParams } from './ticket-api'
import { filterTicketPage, statusLabels } from './ticket-model'
import { fieldClass, Pager, SectionHeading, TicketTable } from './ticket-ui'
import { useTicketSocket } from '@/hooks/use-ticket-socket'

const sorts = {
  updated: ['updatedAt', 'desc'], newest: ['createdAt', 'desc'],
  oldest: ['createdAt', 'asc'], subject: ['subject', 'asc'],
} as const

export function MyTickets() {
  const [filters, setFilters] = useState({ status: '' as TicketStatus | '', sort: 'updated' as keyof typeof sorts, page: 0 })
  const [search, setSearch] = useState('')
  const [name, sortDirection] = sorts[filters.sort]
  const params: TicketListParams = { status: filters.status || undefined, name, sortDirection, page: filters.page, size: 10 }
  const result = useQuery({ queryKey: customerKeys.list(params), queryFn: ({ signal }) => ticketsApi.list(params, signal) })
  useTicketSocket()
  const visible = filterTicketPage(result.data?.data ?? [], search)
  return <>
    <SectionHeading title="My tickets" description="Review and track your support requests."
      action={<Button asChild><Link to="/customer/tickets/new"><Plus /> New ticket</Link></Button>} />
    <div className="mb-4 grid gap-3 sm:grid-cols-[minmax(0,1fr)_10rem_11rem]">
      <div>
        <label htmlFor="ticket-search" className="mb-1.5 block text-xs font-semibold text-muted-foreground">Search this page</label>
        <div className="relative">
          <Search size={16} className="pointer-events-none absolute left-3 top-3.5 text-muted-foreground" aria-hidden="true" />
          <Input id="ticket-search" placeholder="Subject or ticket ID" className="pl-9" value={search} onChange={(e) => setSearch(e.target.value)} />
        </div>
      </div>
      <div><label htmlFor="ticket-status-filter" className="mb-1.5 block text-xs font-semibold text-muted-foreground">Status</label>
        <select id="ticket-status-filter" className={fieldClass + ' h-11'} value={filters.status}
          onChange={(e) => setFilters({ ...filters, status: e.target.value as TicketStatus | '', page: 0 })}>
          <option value="">All statuses</option>
          {Object.entries(statusLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select></div>
      <div><label htmlFor="ticket-sort" className="mb-1.5 block text-xs font-semibold text-muted-foreground">Sort by</label>
        <select id="ticket-sort" className={fieldClass + ' h-11'} value={filters.sort}
          onChange={(e) => setFilters({ ...filters, sort: e.target.value as keyof typeof sorts, page: 0 })}>
          <option value="updated">Recently updated</option><option value="newest">Newest created</option>
          <option value="oldest">Oldest created</option><option value="subject">Subject A–Z</option>
        </select></div>
    </div>
    {result.isPending ? <DashboardSkeleton />
      : result.isError ? <ErrorState description={result.error.message} retry={() => void result.refetch()} />
        : <>
          <p role="status" className="mb-2 text-sm text-muted-foreground">
            {search.trim() ? visible.length + ' on this page · ' : ''}{result.data.totalElements} {result.data.totalElements === 1 ? 'ticket' : 'tickets'}
          </p>
          {visible.length ? <TicketTable tickets={visible} /> : <EmptyState title="No tickets to show"
            description={search.trim() ? 'No subject or ticket ID on this page matches your search.' : 'No tickets match the selected status.'}
            action={search || filters.status ? <Button variant="outline" onClick={() => {
              setSearch(''); setFilters({ ...filters, status: '', page: 0 })
            }}>Clear filters</Button> : filters.page > 0 ? undefined
              : <Button asChild variant="outline"><Link to="/customer/tickets/new">Create a ticket</Link></Button>} />}
          <Pager page={filters.page} totalPages={result.data.totalPages}
            onPage={(page) => setFilters({ ...filters, page })} />
        </>}
  </>
}
