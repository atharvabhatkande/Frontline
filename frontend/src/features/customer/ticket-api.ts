import { apiClient } from '@/api/client'
import { ApiError, unwrap } from '@/api/errors'
import type { ApiEnvelope, CustomerTicketSummary, MessageResponse, Page, TicketStatus } from '@/types/api'
import type { Attachment, ChatMessage, ConversationPage, Feedback, TicketDetail, TicketDraft, TicketTransition } from './ticket-model'

export interface TicketListParams {
  status?: TicketStatus
  page: number
  size: number
  name: 'createdAt' | 'updatedAt' | 'subject' | 'id'
  sortDirection: 'asc' | 'desc'
}

async function get<T>(path: string, params: object, signal?: AbortSignal) {
  return unwrap((await apiClient.get<ApiEnvelope<T>>(path, { params, signal })).data)
}

export const customerKeys = {
  lists: ['customer', 'tickets'] as const,
  list: (params: TicketListParams) => ['customer', 'tickets', params] as const,
  detail: (ticketNo: string) => ['customer', 'ticket', ticketNo] as const,
  history: (ticketNo: string) => ['customer', 'history', ticketNo] as const,
  attachments: (ticketNo: string) => ['customer', 'attachments', ticketNo] as const,
  feedback: (ticketNo: string) => ['customer', 'feedback', ticketNo] as const,
}

export const ticketsApi = {
  list: (params: TicketListParams, signal?: AbortSignal) => get<Page<CustomerTicketSummary>>('/ticket/all', params, signal),
  detail: (ticketNo: string, signal?: AbortSignal) => get<TicketDetail>('/ticket', { ticketNo }, signal),
  history: (ticketNo: string, page: number, signal?: AbortSignal) =>
    get<Page<TicketTransition>>('/ticket/history', { ticketNo, page, size: 10 }, signal),
  async create(draft: TicketDraft, key: string) {
    return unwrap((await apiClient.post<ApiEnvelope<{ ticketNumber: string; message: string }>>('/ticket/open-ticket', draft,
      { headers: { 'Idempotency-Key': key } })).data)
  },
  async changeStatus(ticketNo: string, expectedStatus: TicketStatus, status: TicketStatus, resolutionComment?: string) {
    return unwrap((await apiClient.patch<ApiEnvelope<TicketDetail>>('/ticket/status', { expectedStatus, status, resolutionComment },
      { params: { ticketNo } })).data)
  },
  messages: (ticketNo: string, afterId: number, signal?: AbortSignal) =>
    get<ConversationPage>('/chat/messages', { ticketNo, afterId, size: 20 }, signal),
  async send(ticketNo: string, message: string, clientMessageId: string) {
    return unwrap((await apiClient.post<ApiEnvelope<ChatMessage>>('/chat/messages', { message, clientMessageId },
      { params: { ticketNo } })).data)
  },
  attachments: (ticketNo: string, page: number, signal?: AbortSignal) =>
    get<Page<Attachment>>('/attachments', { ticketNo, page, size: 10 }, signal),
  async upload(ticketNo: string, file: File, onProgress: (percent: number) => void, messageId?: number) {
    const body = new FormData()
    body.append('file', file)
    return unwrap((await apiClient.post<ApiEnvelope<Attachment>>('/attachments', body, {
      params: { ticketNo, messageId },
      onUploadProgress: ({ progress }) => {
        if (progress !== undefined) onProgress(Math.min(99, Math.round(progress * 100)))
      },
    })).data)
  },
  async download(ticketNo: string, attachment: Attachment) {
    const response = await apiClient.get<Blob>('/attachments/' + encodeURIComponent(attachment.id) + '/download', {
      params: { ticketNo }, responseType: 'blob', headers: { Accept: 'application/octet-stream' },
    })
    const objectUrl = URL.createObjectURL(response.data)
    const link = document.createElement('a')
    link.href = objectUrl
    link.download = attachment.fileName
    document.body.append(link)
    link.click()
    link.remove()
    window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000)
  },
  async feedback(ticketNo: string, signal?: AbortSignal) {
    try {
      return await get<Feedback>('/rating', { ticketNo }, signal)
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) return null
      throw error
    }
  },
  async submitFeedback(ticketNo: string, rating: number, description: string) {
    return unwrap((await apiClient.post<ApiEnvelope<MessageResponse>>('/rating', {
      rating, description: description.trim() || undefined,
    }, { params: { ticketNo } })).data)
  },
}
