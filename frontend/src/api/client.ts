import axios from 'axios'
import { createHttpClient } from '@/api/http'
import { ApiError, asApiError, unwrap } from '@/api/errors'
import { sessionStore } from '@/auth/session'
import type { ApiEnvelope } from '@/types/api'

declare module 'axios' {
  interface AxiosRequestConfig {
    frontlineSession?: { id: number; token: string; retried?: boolean }
  }
}

export const apiClient = createHttpClient()

apiClient.interceptors.request.use(async (config) => {
  const current = sessionStore.getSnapshot().session
  if (!current || (config.frontlineSession && config.frontlineSession.id !== current.id)) {
    throw new ApiError('Sign in to continue.', 401)
  }

  const active = current.expiresAt - Date.now() <= 30_000 ? await sessionStore.renew(current.id) : current
  if (sessionStore.getSnapshot().session?.id !== active.id) throw new ApiError('Sign in to continue.', 401)
  config.headers.set('Authorization', 'Bearer ' + active.accessToken)
  config.frontlineSession = {
    id: active.id, token: active.accessToken, retried: config.frontlineSession?.retried,
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => {
    if (response.config.frontlineSession?.id !== sessionStore.getSnapshot().session?.id) {
      throw new ApiError('The active account changed.', 401)
    }
    return response
  },
  async (error: unknown) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      const config = error.config
      const sent = config?.frontlineSession
      const current = sessionStore.getSnapshot().session
      if (config && sent && current?.id === sent.id) {
        if (!sent.retried) {
          if (current.accessToken === sent.token) await sessionStore.renew(current.id)
          config.frontlineSession = { ...sent, retried: true }
          return apiClient.request(config)
        }
        if (current.accessToken === sent.token) sessionStore.expire(current.id)
      }
    }
    throw asApiError(error)
  },
)

export async function apiGet<T>(url: string, signal?: AbortSignal): Promise<T> {
  return unwrap((await apiClient.get<ApiEnvelope<T>>(url, { signal })).data)
}
