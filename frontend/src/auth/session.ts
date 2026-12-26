import { authApi } from '@/api/auth'
import { createSessionStore } from '@/auth/session-store'

export const sessionStore = createSessionStore(authApi)
