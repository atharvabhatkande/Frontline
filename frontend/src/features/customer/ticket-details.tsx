import * as Dialog from '@radix-ui/react-dialog'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, Clock3, RotateCcw } from 'lucide-react'
import { useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { ApiError, asApiError } from '@/api/errors'
import { DashboardSkeleton, ErrorState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { useSession } from '@/hooks/use-session'
import { useTicketSocket } from '@/hooks/use-ticket-socket'
import { portals } from '@/routes/portals'
import { CopilotPanel } from '@/features/staff/copilot-panel'
import { mayManage, permittedStaffTransitions } from '@/features/staff/staff-permissions'
import { staffKeys } from '@/features/staff/staff-api'
import { TicketManagement } from '@/features/staff/ticket-management'
import type { TicketStatus } from '@/types/api'
import { Attachments } from './attachments'
import { Conversation } from './conversation'
import { TicketFeedback } from './feedback'
import { customerKeys, ticketsApi } from './ticket-api'
import { allowedActions, categoryLabel, dateLabel, isFinished, statusLabels, type TicketDetail } from './ticket-model'
import { Busy, Field, FormTextarea, InlineError, Pager, PriorityBadge, SectionHeading, StatusBadge } from './ticket-ui'
import { useConversation } from './use-conversation'

export function TicketDetails() {
  const { ticketNo = '' } = useParams()
  return <TicketDetailQuery key={ticketNo} ticketNo={ticketNo} />
}

function TicketDetailQuery({ ticketNo }: { ticketNo: string }) {
  const { session } = useSession()
  const role = session?.role ?? 'CUSTOMER'
  const [revoked, setRevoked] = useState(false)
  const list = role === 'CUSTOMER' ? { path: '/customer/tickets', title: 'My tickets' }
    : { path: portals[role].base + (mayManage(role) ? '/queue' : '/assignments'),
      title: mayManage(role) ? 'Ticket queue' : 'My assignments' }
  const ticket = useQuery({ enabled: !revoked, queryKey: customerKeys.detail(ticketNo), queryFn: ({ signal }) => ticketsApi.detail(ticketNo, signal) })
  const hidden = revoked || (ticket.error instanceof ApiError && (ticket.error.status === 404 || ticket.error.status === 403))
  if (!hidden && ticket.isPending) return <DashboardSkeleton />
  if (hidden || ticket.isError || !ticket.data) return <ErrorState title={hidden ? 'Ticket unavailable' : 'Could not load this ticket'}
    description={hidden ? 'This ticket is outside your current access or no longer exists.' : ticket.error?.message ?? 'Try loading the ticket again.'}
    retry={hidden ? undefined : () => void ticket.refetch()}
    action={hidden ? <Button asChild variant="outline"><Link to={list.path}>Back to {list.title}</Link></Button> : undefined} />
  return <TicketWorkspace ticket={ticket.data} role={role} list={list} onRemoved={() => setRevoked(true)} />
}

const actionLabel: Partial<Record<TicketStatus, string>> = {
  CLOSED: 'Close ticket', RE_OPENED: 'Reopen ticket', IN_PROGRESS: 'Start work', RESOLVED: 'Resolve ticket',
}

function TicketWorkspace({ ticket, role, list, onRemoved }: {
  ticket: TicketDetail; role: keyof typeof portals; list: { path: string; title: string }; onRemoved: () => void
}) {
  const queries = useQueryClient()
  const ticketNo = ticket.ticketNumber
  const timeline = useConversation(ticketNo)
  const connection = useTicketSocket({ ticketNo, onMessage: timeline.receive, onConnect: timeline.onConnect, onRemoved })
  const [messageId, setMessageId] = useState<number>()
  const [draft, setDraft] = useState('')
  const [comment, setComment] = useState('')
  const [action, setAction] = useState<{ target: TicketStatus; expected: TicketStatus } | null>(null)
  const [saving, setSaving] = useState(false)
  const busy = useRef(false)
  const actionTrigger = useRef<HTMLButtonElement | null>(null)
  const customer = role === 'CUSTOMER'
  const targets = customer ? allowedActions(ticket.ticketStatus)
    : permittedStaffTransitions(role, ticket.ticketStatus, ticket.assignedAgentId != null)

  async function changeStatus() {
    if (!action || busy.current || (action.target === 'RESOLVED' && !comment.trim())) return
    busy.current = true
    setSaving(true)
    try {
      const updated = await ticketsApi.changeStatus(ticketNo, action.expected, action.target,
        action.target === 'RESOLVED' ? comment.trim() : undefined)
      queries.setQueryData(customerKeys.detail(ticketNo), updated)
      toast.success('Ticket status updated to ' + statusLabels[action.target].toLowerCase())
    } catch (error) {
      const failure = asApiError(error)
      toast.error(failure.status === 409 ? 'The ticket changed. Review its current status and try again.' : failure.message)
    } finally {
      busy.current = false
      setAction(null)
      setSaving(false)
      void queries.invalidateQueries({ queryKey: customerKeys.detail(ticketNo) })
      void queries.invalidateQueries({ queryKey: customerKeys.history(ticketNo) })
      void queries.invalidateQueries({ queryKey: customerKeys.lists })
      void queries.invalidateQueries({ queryKey: staffKeys.tickets })
    }
  }

  return <>
    <Button asChild variant="ghost" className="-ml-3 mb-2"><Link to={list.path}><ArrowLeft /> {list.title}</Link></Button>
    <p className="mb-1 break-all font-mono text-xs text-muted-foreground">{ticketNo}</p>
    <SectionHeading title={ticket.subject || 'Ticket details'} action={
      <div className="flex flex-wrap gap-2">
        {targets.map((target) => <Button variant="outline" key={target}
          onClick={(event) => {
            actionTrigger.current = event.currentTarget
            setComment('')
            setAction({ target, expected: ticket.ticketStatus })
          }}>
          {target === 'RE_OPENED' && <RotateCcw />}{actionLabel[target]}
        </Button>)}
      </div>
    } />
    <div className="grid min-w-0 items-start gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(17rem,21rem)]">
      <div className="min-w-0 space-y-5">
        <Card aria-labelledby="request-heading" className="px-5 py-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 id="request-heading" className="font-semibold">Request details</h2>
            <div className="flex flex-wrap gap-2"><StatusBadge status={ticket.ticketStatus} /><PriorityBadge priority={ticket.priority} /></div>
          </div>
          <p className="mt-3 whitespace-pre-wrap break-words text-sm leading-6">{ticket.description || 'No description.'}</p>
          {ticket.resolutionComment && <div className="mt-4 rounded-lg border border-border bg-background px-4 py-3">
            <h3 className="text-sm font-semibold">Resolution</h3>
            <p className="mt-1 whitespace-pre-wrap break-words text-sm leading-6 text-muted-foreground">{ticket.resolutionComment}</p>
          </div>}
        </Card>
        <Conversation ticket={ticket} timeline={timeline} connection={connection} draft={draft} setDraft={setDraft} onAttach={(id) => {
          setMessageId(id)
          document.getElementById('customer-attachment-file')?.focus()
        }} />
        <Attachments ticket={ticket} messageId={messageId} clearMessage={() => setMessageId(undefined)} />
      </div>
      <aside className="min-w-0 space-y-5">
        <Card aria-labelledby="ticket-information" className="px-5 py-4">
          <h2 id="ticket-information" className="font-semibold">Ticket information</h2>
          <dl className="mt-3 space-y-3.5 text-sm">
            <Detail label="Category" value={categoryLabel(ticket.category)} />
            <Detail label="Assigned agent" value={ticket.assignedAgentEmail || 'Unassigned'} />
            {ticket.requester && <>
              <Detail label="Requester" value={[ticket.requester.firstName, ticket.requester.lastName].filter(Boolean).join(' ') || 'Customer'} />
              <Detail label="Requester email" value={ticket.requester.email} />
            </>}
            <Detail label="Created" value={dateLabel(ticket.createdAt)} />
            <Detail label="Last updated" value={dateLabel(ticket.updatedAt)} />
            {ticket.assignedAt && <Detail label="Assigned" value={dateLabel(ticket.assignedAt)} />}
            {ticket.resolvedAt && <Detail label="Resolved" value={dateLabel(ticket.resolvedAt)} />}
            {ticket.closedAt && <Detail label="Closed" value={dateLabel(ticket.closedAt)} />}
          </dl>
        </Card>
        {mayManage(role) && <TicketManagement key={ticket.assignedAgentId + ':' + ticket.priority} ticket={ticket} />}
        {!customer && <CopilotPanel ticketNo={ticketNo} onUseDraft={isFinished(ticket.ticketStatus) ? undefined : (value) => {
          setDraft(value)
          document.getElementById('customer-message')?.focus()
        }} />}
        {(customer || mayManage(role)) && <TicketFeedback ticket={ticket} canSubmit={customer} />}
        <Activity ticketNo={ticketNo} />
      </aside>
    </div>
    <Dialog.Root open={action !== null} onOpenChange={(open) => { if (!open && !saving) setAction(null) }}>
      <Dialog.Portal>
        <Dialog.Overlay className="fixed inset-0 z-40 bg-black/45" />
        <Dialog.Content className="fixed top-1/2 left-1/2 z-50 w-[min(28rem,calc(100%-2rem))] -translate-1/2 rounded-xl border border-border bg-card p-6 outline-none"
          onCloseAutoFocus={(event) => {
            event.preventDefault()
            const target = actionTrigger.current?.isConnected ? actionTrigger.current : document.getElementById('main')
            target?.focus()
          }}>
          <Dialog.Title className="text-lg font-semibold">{action ? actionLabel[action.target] : 'Update ticket'}</Dialog.Title>
          <Dialog.Description className="mt-2 text-sm leading-6 text-muted-foreground">
            {action?.target === 'CLOSED' ? 'Close this request if the resolution worked. Its conversation and files stay available.'
              : action?.target === 'RE_OPENED' ? 'Reopen the request to continue the conversation or upload another file.'
              : action?.target === 'RESOLVED' ? 'Add a resolution summary the customer can read.'
              : 'Mark this ticket in progress so the customer can see that work has started.'}
          </Dialog.Description>
          {action?.target === 'RESOLVED' && <div className="mt-4"><Field id="resolution-summary" label="Resolution summary">
            <FormTextarea id="resolution-summary" required maxLength={1000} value={comment}
              onChange={(event) => setComment(event.target.value)} />
          </Field></div>}
          <div className="mt-5 flex flex-wrap justify-end gap-2">
            <Dialog.Close asChild><Button variant="outline" disabled={saving}>Cancel</Button></Dialog.Close>
            <Button disabled={saving || (action?.target === 'RESOLVED' && !comment.trim())} onClick={() => void changeStatus()}>
              {saving ? 'Updating…' : action?.target === 'CLOSED' ? 'Confirm close' : action?.target === 'RE_OPENED' ? 'Confirm reopen'
                : action?.target === 'RESOLVED' ? 'Confirm resolution' : 'Confirm start'}
            </Button>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  </>
}

function Detail({ label, value }: { label: string; value: string }) {
  return <div><dt className="text-xs text-muted-foreground">{label}</dt><dd className="mt-0.5 break-words font-medium">{value}</dd></div>
}

function Activity({ ticketNo }: { ticketNo: string }) {
  const [page, setPage] = useState(0)
  const query = useQuery({
    queryKey: [...customerKeys.history(ticketNo), page],
    queryFn: ({ signal }) => ticketsApi.history(ticketNo, page, signal),
  })
  return <Card aria-labelledby="activity-title" className="px-5 py-4">
    <h2 id="activity-title" className="font-semibold">Status history</h2>
    {query.isPending ? <Busy label="Loading status history" />
      : query.isError ? <div className="mt-3"><InlineError message={query.error.message} retry={() => void query.refetch()} /></div>
        : query.data.data.length ? <>
          <ol className="mt-3 space-y-3">{query.data.data.map((change, index) => <li key={index} className="flex gap-2.5 text-sm">
            <Clock3 size={15} className="mt-0.5 shrink-0 text-primary" aria-hidden="true" />
            <div className="min-w-0"><p className="font-medium">{statusLabels[change.status]}</p>
              <p className="text-xs text-muted-foreground">{dateLabel(change.createdAt)}</p>
              {change.resolutionComment && <p className="mt-1 whitespace-pre-wrap break-words text-xs leading-5 text-muted-foreground">{change.resolutionComment}</p>}
            </div>
          </li>)}</ol>
          <Pager page={page} totalPages={query.data.totalPages} onPage={setPage} />
        </> : <p className="mt-2 text-sm text-muted-foreground">No recorded status changes.</p>}
  </Card>
}
