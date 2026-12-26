import { createHttpClient } from '@/api/http'
import { asApiError, unwrap } from '@/api/errors'
import type {
  AccountKind, ApiEnvelope, CustomerRegistrationRequest, LoginRequest,
  MessageResponse, RegistrationRequest, SessionTokens,
} from '@/types/api'

const http = createHttpClient()
const authPath = (kind: AccountKind) => kind === 'customer' ? '/auth/customer' : '/auth/user'

async function post<T>(path: string, body: object) {
  try {
    return unwrap((await http.post<ApiEnvelope<T>>(path, body)).data)
  } catch (error) {
    throw asApiError(error)
  }
}

export const authApi = {
  login: (kind: AccountKind, credentials: LoginRequest) =>
    post<SessionTokens>(authPath(kind) + '/login', credentials),
  register: (kind: AccountKind, data: RegistrationRequest | CustomerRegistrationRequest) =>
    post<MessageResponse>(authPath(kind) + '/register', data),
  refresh: (kind: AccountKind, refreshToken: string) =>
    post<SessionTokens>(authPath(kind) + '/refresh', { refreshToken }),
  logout: (kind: AccountKind, refreshToken: string) =>
    post<MessageResponse>(authPath(kind) + '/logout', { refreshToken }),
}
