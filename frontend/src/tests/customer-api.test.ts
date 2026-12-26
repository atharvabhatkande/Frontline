import { AxiosHeaders } from 'axios'
import { afterEach, expect, it, vi } from 'vitest'
import { authApi } from '@/api/auth'
import { apiClient } from '@/api/client'
import { sessionStore } from '@/auth/session'
import { ticketsApi } from '@/features/customer/ticket-api'

const originalAdapter = apiClient.defaults.adapter
afterEach(async () => {
  await sessionStore.logout()
  apiClient.defaults.adapter = originalAdapter
  vi.restoreAllMocks()
})

it('uses the authorized customer contract for list, idempotent create, status and messages', async () => {
  const exp = Math.floor(Date.now() / 1000) + 900
  const accessToken = 'header.' + btoa(JSON.stringify({ exp })) + '.fixture'
  vi.spyOn(authApi, 'login').mockResolvedValue({ accessToken, refreshToken: 'fixture', role: 'CUSTOMER' })
  vi.spyOn(authApi, 'logout').mockResolvedValue({ message: 'Signed out' })
  await sessionStore.login('customer', { username: 'prajwalgawade@frontline.com', password: 'fixture' })

  const requests: { path: string | undefined; params: unknown; body: unknown; key: unknown }[] = []
  apiClient.defaults.adapter = async (config) => {
    expect(config.headers.get('Authorization')).toBe('Bearer ' + accessToken)
    requests.push({ path: config.url, params: config.params, body: config.data && JSON.parse(config.data), key: config.headers.get('Idempotency-Key') })
    return { status: 200, statusText: 'OK', headers: new AxiosHeaders(), config, data: { data: {} } }
  }
  const params = { page: 2, size: 10, status: 'RESOLVED', name: 'updatedAt', sortDirection: 'desc' } as const
  const draft = { subject: 'Help', description: 'Example', category: 'ACCOUNT' } as const
  await ticketsApi.list(params)
  await ticketsApi.create(draft, 'same-key')
  await ticketsApi.changeStatus('TICKET', 'RESOLVED', 'CLOSED')
  await ticketsApi.send('TICKET', 'A reply', 'retry-id')
  await ticketsApi.messages('TICKET', 42)
  expect(requests).toEqual([
    { path: '/ticket/all', params, body: undefined, key: undefined },
    { path: '/ticket/open-ticket', params: undefined, body: draft, key: 'same-key' },
    { path: '/ticket/status', params: { ticketNo: 'TICKET' }, body: { expectedStatus: 'RESOLVED', status: 'CLOSED' }, key: undefined },
    { path: '/chat/messages', params: { ticketNo: 'TICKET' }, body: { message: 'A reply', clientMessageId: 'retry-id' }, key: undefined },
    { path: '/chat/messages', params: { ticketNo: 'TICKET', afterId: 42, size: 20 }, body: undefined, key: undefined },
  ])
})
