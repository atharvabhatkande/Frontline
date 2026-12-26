import { useQuery, useQueries } from '@tanstack/react-query'
import { ArrowRight, CheckCircle2, Clock3, Inbox, UserRound, UserRoundPlus } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { DashboardSkeleton, EmptyState, ErrorState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { useSession } from '@/hooks/use-session'
import { useTicketSocket } from '@/hooks/use-ticket-socket'
import { portals } from '@/routes/portals'
import type { Priority, TicketCategory, TicketStatus } from '@/types/api'
import { categories, categoryLabel, priorityLabels, statusLabels } from '@/features/customer/ticket-model'
import { fieldClass, Pager, SectionHeading, TicketTable } from '@/features/customer/ticket-ui'
import { staffApi, staffKeys, type StaffFilters } from './staff-api'
import { mayManage } from './staff-permissions'

const queueKey = (managed: boolean, filters: StaffFilters) => [...staffKeys.tickets, managed, filters] as const
const fetchQueue = (managed: boolean, filters: StaffFilters, signal?: AbortSignal) =>
  managed ? staffApi.queue(filters, signal) : staffApi.assignments(filters, signal)

export function StaffDashboard() {
  const { session } = useSession()
  useTicketSocket()
  return session ? <Dashboard role={session.role} /> : null
}

function Dashboard({ role }: { role: keyof typeof portals }) {
  const managed = mayManage(role)
  const { base } = portals[role]
  const queuePath = base + (managed ? '/queue' : '/assignments')
  const stats = [
    { label: managed ? 'All tickets' : 'My assignments', icon: Inbox, filters: {} },
    { label: managed ? 'Unassigned' : 'Assigned', icon: UserRound, filters: managed ? { unassigned: true } : { status: 'ASSIGNED' as const } },
    { label: 'In progress', icon: Clock3, filters: { status: 'IN_PROGRESS' } },
    { label: 'Resolved', icon: CheckCircle2, filters: { status: 'RESOLVED' } },
  ] as const
  const counts = useQueries({ queries: stats.map(({ filters }) => {
    const params = { page: 0, size: 1, ...filters }
    return { queryKey: queueKey(managed, params), queryFn: ({ signal }: { signal: AbortSignal }) => fetchQueue(managed, params, signal) }
  }) })
  const params = { page: 0, size: 5, name: managed ? 'updatedAt' : 'ticket.updatedAt', sortDirection: 'desc' } as const
  const recent = useQuery({ queryKey: queueKey(managed, params), queryFn: ({ signal }) => fetchQueue(managed, params, signal) })
  return <>
    <SectionHeading title={role === 'SUPER_ADMIN' ? 'Administration' : managed ? 'Support desk' : 'Agent workspace'}
      description={managed ? 'Monitor the support queue and route tickets to your team.' : 'Track your assignments and continue customer conversations.'}
      action={<Button asChild><Link to={queuePath}>{managed ? 'Open ticket queue' : 'View assignments'} <ArrowRight /></Link></Button>} />
    <section aria-label="Ticket summary" className="mb-8 grid grid-cols-2 gap-3 xl:grid-cols-4">
      {stats.map(({ label, icon: Icon }, index) => {
        const result = counts[index]
        return <Card key={label} className="p-4 sm:p-5">
          <p className="flex items-center gap-2 text-sm text-muted-foreground"><Icon size={16} className="text-primary" />{label}</p>
          {result.isPending ? <div role="status" aria-label={'Loading ' + label} className="mt-2 h-8 w-12 rounded bg-muted" />
            : result.isError ? <button type="button" className="mt-3 text-sm text-danger underline" onClick={() => void result.refetch()}>Retry count</button>
              : <p className="mt-2 text-3xl font-semibold tracking-tight tabular-nums">{result.data.totalElements}</p>}
        </Card>
      })}
    </section>
    <section aria-labelledby="staff-recent-label">
      <header className="mb-3 flex flex-wrap justify-between gap-2">
        <div><h2 id="staff-recent-label" className="text-lg font-semibold">Recently updated</h2>
          <p className="text-sm text-muted-foreground">{managed ? 'Latest activity across the support desk.' : 'Latest activity on your currently assigned tickets.'}</p></div>
        {role === 'SUPER_ADMIN' && <Button asChild variant="outline"><Link to={base + '/invitations'}><UserRoundPlus /> Manage invitations</Link></Button>}
      </header>
      {recent.isPending ? <DashboardSkeleton /> : recent.isError
        ? <ErrorState description={recent.error.message} retry={() => void recent.refetch()} />
        : recent.data.data.length ? <TicketTable tickets={recent.data.data} href={(id) => queuePath + '/' + encodeURIComponent(id)} showAssignee={managed} />
          : <EmptyState title={managed ? 'The queue is empty' : 'No assignments yet'} description={managed ? 'New support requests will appear here.' : 'Your assignments will appear when a manager assigns a ticket to you.'} />}
    </section>
  </>
}

export function StaffQueue() {
  const { session } = useSession()
  useTicketSocket()
  return session ? <Queue role={session.role} /> : null
}

function Queue({ role }: { role: keyof typeof portals }) {
  const managed = mayManage(role)
  const [url, setUrl] = useSearchParams()
  const agentParam = Number(url.get('agentId'))
  const agentId = managed && Number.isSafeInteger(agentParam) && agentParam > 0 ? agentParam : undefined
  const [page, setPage] = useState(0)
  const [status, setStatus] = useState<TicketStatus | ''>('')
  const [priority, setPriority] = useState<Priority | ''>('')
  const [category, setCategory] = useState<TicketCategory | ''>('')
  const [assignment, setAssignment] = useState('')
  const [search, setSearch] = useState('')
  const [query, setQuery] = useState('')
  const [sort, setSort] = useState('updated')
  const params: StaffFilters = {
    page, size: 10, status: status || undefined,
    name: sort === 'newest' ? 'createdAt' : sort === 'number' ? (managed ? 'ticketNo' : 'ticket.ticketNo')
      : managed ? 'updatedAt' : 'ticket.updatedAt',
    sortDirection: sort === 'number' ? 'asc' : 'desc',
    ...(managed ? { q: query || undefined, priority: priority || undefined, category: category || undefined,
      unassigned: !agentId && assignment === 'unassigned' ? true : undefined,
      assigned: assignment === 'assigned' ? true : undefined, agentId } : {}),
  }
  const result = useQuery({ queryKey: queueKey(managed, params), queryFn: ({ signal }) => fetchQueue(managed, params, signal) })
  const filter = search.trim().toLowerCase()
  const visible = (result.data?.data ?? []).filter(({ subject, ticketNumber }) =>
    managed || !filter || subject?.toLowerCase().includes(filter) || ticketNumber.toLowerCase().includes(filter))
  const base = portals[role].base + (managed ? '/queue/' : '/assignments/')
  function searchQueue(event: FormEvent<HTMLFormElement>) { event.preventDefault(); setQuery(search.trim()); setPage(0) }

  return <>
    <SectionHeading title={managed ? 'Ticket queue' : 'My assignments'}
      description={managed ? 'Search, route, and follow up on tickets across the support desk.' : 'Tickets currently assigned to you.'} />
    <div className="mb-4 grid gap-3 md:grid-cols-2 xl:grid-cols-3">
      <form onSubmit={searchQueue}>
        <label htmlFor="staff-search" className="mb-1.5 block text-xs font-semibold text-muted-foreground">{managed ? 'Search subject or ticket' : 'Search this page'}</label>
        <div className="flex gap-2">
          <Input id="staff-search" maxLength={255} value={search} onChange={(e) => { setSearch(e.target.value); if (!e.target.value) setQuery('') }} />
          {managed && <Button type="submit" variant="outline" className="h-11">Search</Button>}
        </div>
      </form>
      <Select label="Status" value={status} onChange={(value) => { setStatus(value as TicketStatus | ''); setPage(0) }}
        entries={Object.entries(statusLabels)} />
      <Select label="Sort" value={sort} onChange={(value) => { setSort(value); setPage(0) }}
        entries={[['updated', 'Recently updated'], ['newest', managed ? 'Newest created' : 'Recently assigned'], ['number', 'Ticket number']]} all={false} />
      {managed && <>
        <Select label="Assignment" value={assignment} onChange={(value) => { setAssignment(value); setUrl({}); setPage(0) }}
          entries={[['assigned', 'Assigned'], ['unassigned', 'Unassigned']]} />
        <Select label="Priority" value={priority} onChange={(value) => { setPriority(value as Priority | ''); setPage(0) }} entries={Object.entries(priorityLabels)} />
        <Select label="Category" value={category} onChange={(value) => { setCategory(value as TicketCategory | ''); setPage(0) }}
          entries={categories.map((value) => [value, categoryLabel(value)])} />
      </>}
    </div>
    {agentId && <div className="mb-3"><Button variant="outline" onClick={() => { setUrl({}); setPage(0) }}>Clear agent #{agentId} filter</Button></div>}
    {result.isPending ? <DashboardSkeleton /> : result.isError
      ? <ErrorState description={result.error.message} retry={() => void result.refetch()} />
      : <>
        <p role="status" className="mb-2 text-sm text-muted-foreground">{result.data.totalElements} {result.data.totalElements === 1 ? 'ticket' : 'tickets'}</p>
        {visible.length ? <TicketTable tickets={visible} href={(id) => base + encodeURIComponent(id)} showAssignee={managed} />
          : <EmptyState title="No tickets match" description={filter && !managed ? 'No subject or ticket number on this page matches your search.' : 'Try another filter or check again after the queue changes.'} />}
        <Pager page={page} totalPages={result.data.totalPages} onPage={setPage} />
      </>}
  </>
}

function Select({ label, value, onChange, entries, all = true }:
  { label: string; value: string; onChange: (value: string) => void; entries: readonly (readonly [string, string])[]; all?: boolean }) {
  const id = 'staff-' + label.toLowerCase()
  return <div>
    <label htmlFor={id} className="mb-1.5 block text-xs font-semibold text-muted-foreground">{label}</label>
    <select id={id} className={fieldClass + ' h-11'} value={value} onChange={(e) => onChange(e.target.value)}>
      {all && <option value="">All</option>}
      {entries.map(([key, title]) => <option key={key} value={key}>{title}</option>)}
    </select>
  </div>
}
