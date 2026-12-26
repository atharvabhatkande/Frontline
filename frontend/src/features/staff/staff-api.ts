import { apiClient } from '@/api/client'
import { unwrap } from '@/api/errors'
import type { ApiEnvelope, MessageResponse, Page, Priority, Role, TicketCategory, TicketStatus } from '@/types/api'

export interface StaffTicketRow {
  ticketNumber: string
  subject: string
  ticketStatus: TicketStatus
  priority: Priority
  category: TicketCategory
  updatedAt: string | null
  assignedAt?: string | null
  assignedAgentEmail?: string | null
  agentId?: number | null
}
interface AssignmentRow extends Omit<StaffTicketRow, 'ticketNumber' | 'ticketStatus'> {
  ticketNo: string
  status: TicketStatus
  assignedById: number | null
}
export interface AgentAccount {
  agentId: number
  agentUsername: string
  ticketsAssigned: AssignmentRow[]
}
export interface StaffAccount { id: number; username: string; role: Role; enabled: boolean }
export interface Invitation { id: number; email: string; role: Role; createdAt: string; expiresAt: string }
export interface CopilotReply { response: string; mode: 'local' | 'live' }

export interface StaffFilters {
  page: number
  size: number
  status?: TicketStatus
  name?: string
  sortDirection?: 'asc' | 'desc'
  priority?: Priority
  category?: TicketCategory
  q?: string
  assigned?: boolean
  unassigned?: boolean
  agentId?: number
}

export const staffKeys = {
  tickets: ['staff', 'tickets'] as const,
  agents: ['staff', 'agents'] as const,
  invitations: ['staff', 'invitations'] as const,
  accounts: ['staff', 'accounts'] as const,
}
async function get<T>(path: string, params: object, signal?: AbortSignal) {
  return unwrap((await apiClient.get<ApiEnvelope<T>>(path, { params, signal })).data)
}
async function post<T>(path: string, data: object) {
  return unwrap((await apiClient.post<ApiEnvelope<T>>(path, data)).data)
}
export const staffApi = {
  async assignments(filters: StaffFilters, signal?: AbortSignal): Promise<Page<StaffTicketRow>> {
    const page = await get<Page<AssignmentRow>>('/assign/agent', filters, signal)
    return { ...page, data: page.data.map(({ ticketNo, status, ...rest }) => ({ ...rest, ticketNumber: ticketNo, ticketStatus: status })) }
  },
  queue: (filters: StaffFilters, signal?: AbortSignal) => get<Page<StaffTicketRow>>('/ticket/queue', filters, signal),
  agents: (page: number, size: number, signal?: AbortSignal) =>
    get<Page<AgentAccount>>('/user/agents', { page, size, name: 'username', sortDirection: 'asc' }, signal),
  accounts: (page: number, signal?: AbortSignal) => get<Page<StaffAccount>>('/user/staff', { page }, signal),
  assign: (ticketNo: string, agentId: number, expectedAgentId?: number) =>
    post<MessageResponse>(expectedAgentId ? '/assign/escalate' : '/assign', { ticketNo, agentId, expectedAgentId }),
  async setPriority(ticketNo: string, priority: Priority) {
    return unwrap((await apiClient.patch<ApiEnvelope<MessageResponse>>('/ticket/set-priority', { ticketNo, priority })).data)
  },
  invite: (email: string, role: Role) => post<MessageResponse>('/invite', { email, role }),
  invitations: (page: number, signal?: AbortSignal) => get<Page<Invitation>>('/invite', { page }, signal),
  async revoke(id: number) {
    return unwrap((await apiClient.delete<ApiEnvelope<MessageResponse>>('/invite/' + id)).data)
  },
  async copilot(ticketNo: string, message: string): Promise<CopilotReply> {
    return (await apiClient.post<CopilotReply>('/copilot/chat', { ticketNo, message })).data
  },
}
