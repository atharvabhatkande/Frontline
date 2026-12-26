import { useSyncExternalStore } from 'react'
import { sessionStore } from '@/auth/session'

export function useSession() {
  return useSyncExternalStore(sessionStore.subscribe, sessionStore.getSnapshot)
}
