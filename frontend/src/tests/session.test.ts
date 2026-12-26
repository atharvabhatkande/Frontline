import { describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api/errors'
import { createSessionStore } from '@/auth/session-store'
import type { Role } from '@/types/api'

function tokens(role: Role = 'CUSTOMER', suffix = 'first') {
  const claims = btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 900 }))
  return { accessToken: 'header.' + claims + '.' + suffix, refreshToken: suffix, role }
}

function fixture() {
  const transport = {
    login: vi.fn(async () => tokens()),
    refresh: vi.fn(async () => tokens('CUSTOMER', 'rotated')),
    logout: vi.fn(async () => ({ message: 'Logged out' })),
  }
  return { transport, store: createSessionStore(transport) }
}

const credentials = { username: 'siddhijaiswal@frontline.com', password: 'test-fixture-password' }

describe('session lifecycle', () => {
  it('shares a rotation between concurrent requests and stores the replacement', async () => {
    const { store, transport } = fixture()
    const session = await store.login('customer', credentials)
    const [a, b] = await Promise.all([store.renew(session.id), store.renew(session.id)])
    expect(transport.refresh).toHaveBeenCalledExactlyOnceWith('customer', 'first')
    expect(a).toBe(b)
    expect(store.getSnapshot().session?.refreshToken).toBe('rotated')
  })

  it('retains the staff namespace and uses the current role after refresh', async () => {
    const { store, transport } = fixture()
    transport.login.mockResolvedValueOnce(tokens('MANAGER'))
    transport.refresh.mockResolvedValueOnce(tokens('AGENT', 'rotated'))
    const session = await store.login('staff', credentials)
    expect(session.role).toBe('MANAGER')
    await store.renew(session.id)
    expect(transport.refresh).toHaveBeenCalledWith('staff', 'first')
    expect(store.getSnapshot().session?.role).toBe('AGENT')
    await store.logout()
    expect(transport.logout).toHaveBeenCalledWith('staff', 'rotated')
  })

  it('rejects a token response for the other account type', async () => {
    const { store, transport } = fixture()
    transport.login.mockResolvedValueOnce(tokens('MANAGER'))
    await expect(store.login('customer', credentials)).rejects.toThrow('invalid session')
    expect(store.getSnapshot().session).toBeNull()
  })

  it('clears an expired or revoked session after a failed refresh', async () => {
    const { store, transport } = fixture()
    const session = await store.login('customer', credentials)
    transport.refresh.mockRejectedValueOnce(new ApiError('Expired', 401))
    await expect(store.renew(session.id)).rejects.toThrow('Expired')
    expect(store.getSnapshot()).toEqual({ session: null, reason: 'Your session ended. Sign in to continue.' })
  })

  it('signs out immediately and revokes credentials from a refresh already in flight', async () => {
    const { store, transport } = fixture()
    const session = await store.login('customer', credentials)
    let complete!: (value: ReturnType<typeof tokens>) => void
    transport.refresh.mockImplementationOnce(() => new Promise((resolve) => { complete = resolve }))
    const renewing = store.renew(session.id)
    const signingOut = store.logout()
    expect(store.getSnapshot().session).toBeNull()
    complete(tokens('CUSTOMER', 'rotated'))
    await renewing
    await signingOut
    expect(store.getSnapshot().session).toBeNull()
    expect(transport.logout).toHaveBeenCalledExactlyOnceWith('customer', 'rotated')
  })
})
