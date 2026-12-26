import { ApiError, asApiError } from '@/api/errors'
import type { authApi } from '@/api/auth'
import type { AccountKind, LoginRequest, Role, SessionTokens } from '@/types/api'

type SessionTransport = Pick<typeof authApi, 'login' | 'refresh' | 'logout'>

export interface Session extends SessionTokens {
  id: number
  kind: AccountKind
  username: string
  expiresAt: number
}

const employeeRoles: readonly Role[] = ['AGENT', 'MANAGER', 'SUPER_ADMIN']

function sessionFrom(tokens: SessionTokens, id: number, kind: AccountKind, username: string): Session {
  let expiresAt: number
  try {
    const encoded = tokens.accessToken.split('.')[1].replaceAll('-', '+').replaceAll('_', '/')
    expiresAt = Number(JSON.parse(atob(encoded)).exp) * 1000
  } catch {
    throw new ApiError('Frontline returned an invalid session.')
  }
  const validRole = kind === 'customer' ? tokens.role === 'CUSTOMER' : employeeRoles.includes(tokens.role)
  if (!validRole || !tokens.refreshToken || !Number.isFinite(expiresAt) || expiresAt <= Date.now()) {
    throw new ApiError('Frontline returned an invalid session.')
  }
  return { ...tokens, id, kind, username, expiresAt }
}

export function createSessionStore(transport: SessionTransport) {
  let revision = 0
  let snapshot: { session: Session | null; reason: string | null } = { session: null, reason: null }
  let refresh: { id: number; result: Promise<Session> } | undefined
  const listeners = new Set<() => void>()

  function publish(session: Session | null, reason: string | null = null) {
    snapshot = { session, reason }
    listeners.forEach((listener) => listener())
  }

  function expire(id: number) {
    if (snapshot.session?.id === id) {
      revision++
      publish(null, 'Your session ended. Sign in to continue.')
    }
  }

  async function login(kind: AccountKind, credentials: LoginRequest) {
    const id = ++revision
    const tokens = await transport.login(kind, credentials)
    if (id !== revision) {
      await transport.logout(kind, tokens.refreshToken).catch(() => undefined)
      throw new ApiError('Sign-in was interrupted. Please try again.')
    }
    const session = sessionFrom(tokens, id, kind, credentials.username)
    publish(session)
    return session
  }

  function renew(id: number): Promise<Session> {
    const current = snapshot.session
    if (!current || current.id !== id) return Promise.reject(new ApiError('Sign in to continue.', 401))
    if (refresh?.id === id) return refresh.result

    const result = transport.refresh(current.kind, current.refreshToken)
      .then((tokens) => {
        const next = sessionFrom(tokens, id, current.kind, current.username)
        if (snapshot.session?.id === id) publish(next)
        return next
      })
      .catch((error: unknown) => {
        const failure = asApiError(error)
        if (failure.status === 401 || failure.status === 403 || current.expiresAt <= Date.now()) expire(id)
        throw failure
      })
      .finally(() => {
        if (refresh?.result === result) refresh = undefined
      })

    refresh = { id, result }
    return result
  }

  async function logout() {
    const current = snapshot.session
    const inFlight = current && refresh?.id === current.id ? refresh.result : undefined
    revision++
    publish(null)
    if (!current) return
    const latest = await inFlight?.catch(() => current) ?? current
    await transport.logout(latest.kind, latest.refreshToken)
  }

  return {
    getSnapshot: () => snapshot,
    subscribe(listener: () => void) {
      listeners.add(listener)
      return () => { listeners.delete(listener) }
    },
    login,
    renew,
    expire,
    logout,
  }
}
