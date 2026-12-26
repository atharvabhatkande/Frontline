import { z } from 'zod'
import type { CustomerTicketSummary, Priority, TicketStatus } from '@/types/api'

export const categories = ['GENERAL', 'ACCOUNT', 'BILLING', 'TECHNICAL', 'OTHER'] as const
export const statusLabels: Record<TicketStatus, string> = {
  OPEN: 'Open', ASSIGNED: 'Assigned', IN_PROGRESS: 'In progress',
  RESOLVED: 'Resolved', CLOSED: 'Closed', RE_OPENED: 'Reopened',
}
export const priorityLabels: Record<Priority, string> = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High' }

export const ticketSchema = z.object({
  subject: z.string().trim().min(1, 'Enter a subject.').max(255, 'Use 255 characters or fewer.'),
  category: z.enum(categories),
  description: z.string().trim().min(1, 'Describe what you need help with.').max(10_000, 'Use 10,000 characters or fewer.'),
})
export type TicketDraft = z.infer<typeof ticketSchema>
export interface TicketDetail extends CustomerTicketSummary {
  assignedAgentEmail: string | null
  assignedAgentId: number | null
  assignedAt: string | null
  resolvedAt: string | null
  closedAt: string | null
  resolutionComment: string | null
  requester?: { firstName: string | null; lastName: string | null; email: string } | null
}
export interface TicketTransition {
  fromStatus: TicketStatus | null
  status: TicketStatus
  resolutionComment: string | null
  createdAt: string | null
}
export interface Feedback {
  rating: number
  description: string | null
  createdAt: string | null
}
export interface ChatMessage {
  id: number
  ticketNumber: string
  message: string
  sender: { accountType: 'CUSTOMER' | 'EMPLOYEE' | 'UNKNOWN'; accountId: number | null; displayName: string | null; role: string | null }
  createdAt: string | null
  clientMessageId: string | null
}
export interface ConversationPage {
  data: ChatMessage[]
  nextAfterId: number
  hasMore: boolean
}
export interface Attachment {
  id: string
  messageId: number | null
  fileName: string
  contentType: string
  sizeBytes: number
  createdAt: string | null
}
export type TicketAction = 'CLOSED' | 'RE_OPENED'
export function allowedActions(status: TicketStatus): TicketAction[] {
  if (status === 'RESOLVED') return ['CLOSED', 'RE_OPENED']
  return status === 'CLOSED' ? ['RE_OPENED'] : []
}
export const isFinished = (status: TicketStatus) => status === 'RESOLVED' || status === 'CLOSED'
export const ticketHref = (ticketNumber: string) => '/customer/tickets/' + encodeURIComponent(ticketNumber)
export const categoryLabel = (category: string) => category.charAt(0) + category.slice(1).toLowerCase()

const dateFormatter = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' })
export function dateLabel(value: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.valueOf()) ? '—' : dateFormatter.format(date)
}
export function sizeLabel(bytes: number) {
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KiB'
  return (bytes / (1024 * 1024)).toFixed(1) + ' MiB'
}
export function filterTicketPage(items: CustomerTicketSummary[], search: string) {
  const value = search.trim().toLowerCase()
  return value ? items.filter(({ ticketNumber, subject }) =>
    ticketNumber.toLowerCase().includes(value) || subject.toLowerCase().includes(value)) : items
}
export function mergeMessages(current: ChatMessage[], received: ChatMessage[]) {
  const byId = new Map(current.map((message) => [message.id, message]))
  for (const message of received) byId.set(message.id, message)
  return Array.from(byId.values()).sort((left, right) => left.id - right.id)
}
export function retryKey(previous: { fingerprint: string; key: string } | null, fingerprint: string) {
  return previous?.fingerprint === fingerprint ? previous : { fingerprint, key: crypto.randomUUID() }
}

export const attachmentAccept = '.png,.jpg,.jpeg,.txt,.log'
export const maxAttachmentBytes = 5 * 1024 * 1024
export function attachmentIssue(file: Pick<File, 'name' | 'size' | 'type'>) {
  const { name, size, type } = file
  if (!name || name.length > 150 || name !== name.trim() || name.startsWith('.') || /[/\\:\p{Cc}\p{Cf}]/u.test(name)) {
    return 'Use a file name of up to 150 characters without path separators or control characters.'
  }
  const extension = name.slice(name.lastIndexOf('.')).toLowerCase()
  const expected = extension === '.png' ? 'image/png' : ['.jpg', '.jpeg'].includes(extension) ? 'image/jpeg'
    : ['.txt', '.log'].includes(extension) ? 'text/plain' : null
  if (!expected || (type && type !== 'application/octet-stream' && type.split(';')[0].toLowerCase() !== expected)) {
    return 'Choose a PNG, JPEG, TXT, or LOG file.'
  }
  if (size <= 0) return 'Choose a file that is not empty.'
  if (size > maxAttachmentBytes) return 'Choose a file no larger than 5 MiB.'
  return null
}
