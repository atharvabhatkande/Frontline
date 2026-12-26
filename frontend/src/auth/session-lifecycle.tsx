import { useEffect } from 'react'
import { useSession } from '@/hooks/use-session'
import { sessionStore } from '@/auth/session'

export function SessionLifecycle() {
  const { session } = useSession()
  const id = session?.id
  const expiresAt = session?.expiresAt

  useEffect(() => {
    if (id === undefined || expiresAt === undefined) return
    const timeout = window.setTimeout(() => {
      void sessionStore.renew(id).catch(() => sessionStore.expire(id))
    }, Math.max(0, expiresAt - Date.now()))
    return () => window.clearTimeout(timeout)
  }, [id, expiresAt])

  return null
}
