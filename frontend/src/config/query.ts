import { QueryClient } from '@tanstack/react-query'
import { ApiError } from '@/api/errors'
import { sessionStore } from '@/auth/session'

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: (count, error) => count < 1 && !(error instanceof ApiError && error.status && error.status < 500),
    },
  },
})

let activeScope: string | undefined
sessionStore.subscribe(() => {
  const session = sessionStore.getSnapshot().session
  const nextScope = session ? session.id + ':' + session.role : undefined
  if (activeScope !== nextScope) queryClient.clear()
  activeScope = nextScope
})
