import { describe, expect, it } from 'vitest'
import { allowedActions, attachmentIssue, filterTicketPage, isFinished, maxAttachmentBytes, mergeMessages,
  retryKey, ticketSchema, type ChatMessage } from '@/features/customer/ticket-model'
import type { CustomerTicketSummary } from '@/types/api'

const message = (id: number, text: string): ChatMessage => ({
  id, ticketNumber: 'TICKET', message: text, createdAt: null, clientMessageId: null,
  sender: { accountType: 'EMPLOYEE', accountId: 7, displayName: 'Agent', role: 'AGENT' },
})

describe('customer ticket workflows', () => {
  it('validates active backend categories and trims required ticket fields', () => {
    expect(ticketSchema.parse({ subject: '  Login help ', category: 'ACCOUNT', description: ' A request ' }))
      .toEqual({ subject: 'Login help', category: 'ACCOUNT', description: 'A request' })
    expect(ticketSchema.safeParse({ subject: ' ', category: 'GENERAL', description: 'Text' }).success).toBe(false)
    expect(ticketSchema.safeParse({ subject: 'x'.repeat(256), category: 'GENERAL', description: 'Text' }).success).toBe(false)
    expect(ticketSchema.safeParse({ subject: 'Valid', category: 'OTHER', description: 'x'.repeat(10_001) }).success).toBe(false)
  })

  it('keeps the same idempotency key for an unchanged retry', () => {
    const original = retryKey(null, 'immutable draft')
    expect(retryKey(original, 'immutable draft')).toBe(original)
    expect(retryKey(original, 'edited draft').key).not.toBe(original.key)
  })

  it('limits customer mutations and feedback by the actual lifecycle', () => {
    expect(allowedActions('OPEN')).toEqual([])
    expect(allowedActions('IN_PROGRESS')).toEqual([])
    expect(allowedActions('RESOLVED')).toEqual(['CLOSED', 'RE_OPENED'])
    expect(allowedActions('CLOSED')).toEqual(['RE_OPENED'])
    expect(isFinished('RE_OPENED')).toBe(false)
    expect(isFinished('CLOSED')).toBe(true)
  })

  it('deduplicates overlapping REST, mutation and out-of-order STOMP messages', () => {
    const previous = [message(1, 'Initial'), message(5, 'Live message')]
    const replay = [message(5, 'Live message'), message(3, 'Missed while disconnected')]
    expect(mergeMessages(previous, replay).map(({ id }) => id)).toEqual([1, 3, 5])
    expect(mergeMessages(previous, replay.concat(replay))).toHaveLength(3)
  })

  it('accepts supported uploads and rejects unsafe names, mismatches, empty and large files', () => {
    expect(attachmentIssue({ name: 'screen.PNG', type: 'image/png', size: maxAttachmentBytes })).toBeNull()
    expect(attachmentIssue({ name: 'server.log', type: '', size: 1 })).toBeNull()
    expect(attachmentIssue({ name: '../private.txt', type: 'text/plain', size: 4 })).toMatch(/file name/)
    expect(attachmentIssue({ name: 'x' + String.fromCharCode(0x202e) + '.txt', type: 'text/plain', size: 4 })).toMatch(/file name/)
    expect(attachmentIssue({ name: 'fake.png', type: 'image/svg+xml', size: 4 })).toMatch(/Choose a PNG/)
    expect(attachmentIssue({ name: 'empty.txt', type: 'text/plain', size: 0 })).toMatch(/empty/)
    expect(attachmentIssue({ name: 'large.txt', type: 'text/plain', size: maxAttachmentBytes + 1 })).toMatch(/5 MiB/)
  })

  it('searches the supplied page by subject and ticket ID without mutating it', () => {
    const sample: CustomerTicketSummary = {
      subject: 'Email delivery', ticketNumber: 'ABC-123', category: 'ACCOUNT', description: '',
      priority: 'LOW', ticketStatus: 'OPEN', createdAt: null, updatedAt: null,
    }
    expect(filterTicketPage([sample], ' email ')).toEqual([sample])
    expect(filterTicketPage([sample], 'abc-123')).toEqual([sample])
    expect(filterTicketPage([sample], 'outside this page')).toEqual([])
  })
})
