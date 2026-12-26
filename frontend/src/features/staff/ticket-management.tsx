import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { asApiError } from '@/api/errors'
import { ConfirmDialog } from '@/components/confirm-dialog'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { customerKeys } from '@/features/customer/ticket-api'
import { isFinished, priorityLabels, type TicketDetail } from '@/features/customer/ticket-model'
import { Busy, fieldClass, InlineError, Pager } from '@/features/customer/ticket-ui'
import type { Priority } from '@/types/api'
import { staffApi, staffKeys } from './staff-api'

export function TicketManagement({ ticket }: { ticket: TicketDetail }) {
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState('')
  const [priority, setPriority] = useState(ticket.priority)
  const [pending, setPending] = useState(false)
  const queries = useQueryClient()
  const finished = isFinished(ticket.ticketStatus)
  const agents = useQuery({ queryKey: [...staffKeys.agents, page, 20], enabled: !finished,
    queryFn: ({ signal }) => staffApi.agents(page, 20, signal) })

  async function update(action: 'assignment' | 'priority') {
    if (pending) return
    setPending(true)
    try {
      if (action === 'assignment') {
        await staffApi.assign(ticket.ticketNumber, Number(selected), ticket.assignedAgentId ?? undefined)
        toast.success(ticket.assignedAgentId ? 'Ticket reassigned' : 'Ticket assigned')
        setSelected('')
      } else {
        await staffApi.setPriority(ticket.ticketNumber, priority)
        toast.success('Priority updated')
      }
    } catch (failure) {
      const error = asApiError(failure)
      toast.error(error.status === 409 ? 'The ticket changed. Review the current assignment and try again.' : error.message)
    } finally {
      setPending(false)
      void queries.invalidateQueries({ queryKey: staffKeys.tickets })
      void queries.invalidateQueries({ queryKey: staffKeys.agents })
      void queries.invalidateQueries({ queryKey: customerKeys.detail(ticket.ticketNumber) })
      void queries.invalidateQueries({ queryKey: customerKeys.history(ticket.ticketNumber) })
    }
  }

  return <Card className="space-y-4 px-5 py-4">
    <h2 className="font-semibold">Manage ticket</h2>
    {finished ? <p className="text-sm text-muted-foreground">Reopen the ticket before changing its assignment.</p> :
      <div className="space-y-2">
        <label htmlFor="assign-agent" className="block text-sm font-semibold">{ticket.assignedAgentId ? 'Reassign agent' : 'Assign agent'}</label>
        {agents.isPending ? <Busy label="Loading agents" /> : agents.isError
          ? <InlineError message={agents.error.message} retry={() => void agents.refetch()} />
          : agents.data.data.length ? <>
            <select id="assign-agent" className={fieldClass} value={selected} disabled={pending}
              onChange={(e) => setSelected(e.target.value)}>
              <option value="">Choose an active agent</option>
              {agents.data.data.map((agent) => <option key={agent.agentId} value={agent.agentId} disabled={agent.agentId === ticket.assignedAgentId}>{agent.agentUsername}</option>)}
            </select>
            <Pager page={page} totalPages={agents.data.totalPages} onPage={(next) => { setSelected(''); setPage(next) }} />
            <ConfirmDialog title={ticket.assignedAgentId ? 'Reassign this ticket?' : 'Assign this ticket?'}
              description="The selected agent will receive this ticket in their assignment queue."
              trigger={<Button variant="outline" disabled={!selected || pending}>{ticket.assignedAgentId ? 'Reassign ticket' : 'Assign ticket'}</Button>}
              confirm={ticket.assignedAgentId ? 'Confirm reassignment' : 'Confirm assignment'} onConfirm={() => void update('assignment')} />
          </> : <p className="text-sm text-muted-foreground">Invite an agent before assigning this ticket.</p>}
      </div>}
    <div className="space-y-2 border-t border-border pt-4">
      <label htmlFor="update-priority" className="block text-sm font-semibold">Priority</label>
      <select id="update-priority" value={priority} className={fieldClass} disabled={pending} onChange={(e) => setPriority(e.target.value as Priority)}>
        {Object.entries(priorityLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <Button variant="outline" disabled={priority === ticket.priority || pending} onClick={() => void update('priority')}>Save priority</Button>
    </div>
  </Card>
}
