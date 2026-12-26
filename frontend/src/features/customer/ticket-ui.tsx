import type { ComponentProps, ReactNode } from 'react'
import { ArrowLeft, ArrowRight, ChevronRight, CircleAlert, LoaderCircle } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { cn } from '@/lib/utils'
import { dateLabel, priorityLabels, statusLabels, ticketHref } from './ticket-model'
import type { CustomerTicketSummary, Priority, TicketStatus } from '@/types/api'

const tone: Record<TicketStatus | Priority, string> = {
  OPEN: 'badge-blue', ASSIGNED: 'badge-purple', IN_PROGRESS: 'badge-amber',
  RESOLVED: 'badge-green', CLOSED: 'badge-neutral', RE_OPENED: 'badge-blue',
  LOW: 'badge-neutral', MEDIUM: 'badge-amber', HIGH: 'badge-red',
}

export function StatusBadge({ status }: { status: TicketStatus }) {
  return <span className={cn('ticket-badge', tone[status])}><span aria-hidden="true" className="size-1.5 rounded-full bg-current" />{statusLabels[status]}</span>
}
export function PriorityBadge({ priority }: { priority: Priority }) {
  return <span className={cn('ticket-badge', tone[priority])}>{priorityLabels[priority]}</span>
}

export function SectionHeading({ title, description, action }: { title: string; description?: string; action?: ReactNode }) {
  return <header className="mb-6 flex flex-wrap items-start justify-between gap-4">
    <div><h1 className="text-3xl font-semibold tracking-[-0.045em] sm:text-4xl">{title}</h1>
      {description && <p className="mt-2 text-sm leading-6 text-muted-foreground sm:text-base">{description}</p>}</div>
    {action}
  </header>
}

export function InlineError({ message, retry }: { message: string; retry?: () => void }) {
  return <div role="alert" className="flex flex-wrap items-center gap-2 rounded-lg border border-danger/20 bg-danger/5 px-3 py-2.5 text-sm text-danger">
    <CircleAlert size={16} aria-hidden="true" /> <p className="flex-1">{message}</p>
    {retry && <Button variant="outline" onClick={retry}>Try again</Button>}
  </div>
}

export function Busy({ label = 'Loading' }: { label?: string }) {
  return <p role="status" className="flex items-center gap-2 py-3 text-sm text-muted-foreground">
    <LoaderCircle size={16} className="motion-safe:animate-spin" aria-hidden="true" />{label}
  </p>
}

export function Field({ id, label, error, children }: { id: string; label: string; error?: string; children: ReactNode }) {
  return <div className="space-y-1.5">
    <label htmlFor={id} className="block text-sm font-semibold">{label}</label>
    {children}
    {error && <p id={id + '-error'} className="text-sm text-danger">{error}</p>}
  </div>
}

export const fieldClass = 'w-full rounded-lg border border-border bg-card px-3 py-2 text-sm text-foreground outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/25 aria-invalid:border-danger'

type TableTicket = Pick<CustomerTicketSummary, 'ticketNumber' | 'subject' | 'ticketStatus' | 'priority' | 'updatedAt'>
  & { assignedAgentEmail?: string | null }

export function TicketTable({ tickets, href = ticketHref, showAssignee = false }: {
  tickets: TableTicket[]; href?: (ticketNumber: string) => string; showAssignee?: boolean
}) {
  return <Card className="overflow-hidden">
    <div className="hidden grid-cols-[minmax(0,1fr)_8rem_6rem_11rem_1rem] gap-4 border-b border-border bg-background/45 px-5 py-3 text-xs font-semibold text-muted-foreground md:grid"
      aria-hidden="true"><span>Ticket</span><span>Status</span><span>Priority</span><span>Last updated</span></div>
    <ul className="divide-y divide-border">
      {tickets.map((ticket) => <li key={ticket.ticketNumber}>
        <Link to={href(ticket.ticketNumber)}
          className="grid grid-cols-[1fr_auto] items-center gap-x-4 gap-y-2.5 px-4 py-4 outline-none hover:bg-muted/50 focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring sm:px-5 md:grid-cols-[minmax(0,1fr)_8rem_6rem_11rem_1rem]">
          <div className="col-start-1 row-start-1 min-w-0">
            <div className="truncate text-sm font-semibold">{ticket.subject || 'Untitled ticket'}</div>
            <div className="mt-1 break-all font-mono text-[11px] text-muted-foreground">{ticket.ticketNumber}</div>
            {showAssignee && <p className="mt-1 truncate text-xs text-muted-foreground">
              {ticket.assignedAgentEmail ?? 'Unassigned'}
            </p>}
          </div>
          <div className="col-start-1 row-start-2 flex flex-wrap items-center gap-2 md:contents">
            <span className="md:col-start-2 md:row-start-1"><StatusBadge status={ticket.ticketStatus} /></span>
            <span className="md:col-start-3 md:row-start-1"><PriorityBadge priority={ticket.priority} /></span>
            <time dateTime={ticket.updatedAt ?? undefined} className="text-xs text-muted-foreground md:col-start-4 md:row-start-1">{dateLabel(ticket.updatedAt)}</time>
          </div>
          <ChevronRight size={16} className="col-start-2 row-start-1 text-muted-foreground md:col-start-5" aria-hidden="true" />
        </Link>
      </li>)}
    </ul>
  </Card>
}

export function Pager({ page, totalPages, onPage, disabled }: { page: number; totalPages: number; onPage: (page: number) => void; disabled?: boolean }) {
  if (totalPages <= 1 && page === 0) return null
  return <nav aria-label="Pagination" className="mt-4 flex flex-wrap items-center justify-between gap-3">
    <span className="text-sm text-muted-foreground">Page {page + 1} of {Math.max(totalPages, 1)}</span>
    <div className="flex gap-2">
      <Button variant="outline" disabled={disabled || page === 0} onClick={() => onPage(page - 1)}><ArrowLeft /> Previous</Button>
      <Button variant="outline" disabled={disabled || page + 1 >= totalPages} onClick={() => onPage(page + 1)}>Next <ArrowRight /></Button>
    </div>
  </nav>
}

export function FormTextarea(props: ComponentProps<'textarea'>) {
  return <textarea {...props} className={cn(fieldClass, 'min-h-24 resize-y', props.className)} />
}
