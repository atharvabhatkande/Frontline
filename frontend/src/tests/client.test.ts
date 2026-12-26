import { AxiosError, AxiosHeaders, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api/client'
import { authApi } from '@/api/auth'
import { sessionStore } from '@/auth/session'

const payload = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 900 }))
const originalAccess = 'header.' + payload + '.original'
const replacementAccess = 'header.' + payload + '.rotated'

function reject(config: InternalAxiosRequestConfig, status: number): never {
  throw new AxiosError('Denied', undefined, config, undefined, {
    status, statusText: 'Denied', headers: new AxiosHeaders(), config,
    data: { data: null, errors: [{ message: 'Denied', statusCode: status }] },
  })
}

async function signIn() {
  vi.spyOn(authApi, 'login').mockResolvedValue({
    accessToken: originalAccess, refreshToken: 'old', role: 'CUSTOMER',
  })
  vi.spyOn(authApi, 'logout').mockResolvedValue({ message: 'Signed out' })
  await sessionStore.login('customer', { username: 'siddhijaiswal@frontline.com', password: 'fixture' })
}

const adapter = apiClient.defaults.adapter

afterEach(async () => {
  await sessionStore.logout()
  apiClient.defaults.adapter = adapter
  vi.restoreAllMocks()
})

describe('authenticated HTTP', () => {
  it('rotates once for parallel 401 responses and retries with the new access token', async () => {
    await signIn()
    const refresh = vi.spyOn(authApi, 'refresh').mockResolvedValue({
      accessToken: replacementAccess, refreshToken: 'new', role: 'CUSTOMER',
    })
    const headers: string[] = []
    apiClient.defaults.adapter = async (config) => {
      const authorization = String(config.headers.get('Authorization'))
      headers.push(authorization)
      if (authorization === 'Bearer ' + originalAccess) reject(config, 401)
      return { status: 200, statusText: 'OK', headers: new AxiosHeaders(), config, data: { data: {} } }
    }
    await Promise.all([apiClient.get('/ticket/all'), apiClient.get('/ticket/all')])
    expect(refresh).toHaveBeenCalledExactlyOnceWith('customer', 'old')
    expect(headers.filter((header) => header === 'Bearer ' + replacementAccess)).toHaveLength(2)
  })

  it('keeps the session after 403 and does not rotate the token', async () => {
    await signIn()
    const refresh = vi.spyOn(authApi, 'refresh')
    apiClient.defaults.adapter = async (config) => reject(config, 403)
    await expect(apiClient.get('/ticket/queue')).rejects.toMatchObject({ status: 403 })
    expect(refresh).not.toHaveBeenCalled()
    expect(sessionStore.getSnapshot().session?.role).toBe('CUSTOMER')
  })
})
