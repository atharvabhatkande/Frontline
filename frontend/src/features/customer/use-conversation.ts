import { useCallback, useEffect, useRef, useState } from 'react'
import { asApiError } from '@/api/errors'
import { ticketsApi } from './ticket-api'
import { mergeMessages, type ChatMessage } from './ticket-model'

export function useConversation(ticketNo: string) {
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [loading, setLoading] = useState(true)
  const [hasMore, setHasMore] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const run = useRef<{
    controller: AbortController
    cursor: number
    request?: Promise<boolean>
    catchup?: Promise<void>
    connected: boolean
    remaining: boolean
  } | null>(null)

  const receive = useCallback((message: ChatMessage) => {
    setMessages((current) => mergeMessages(current, [message]))
  }, [])

  const loadMore = useCallback((): Promise<boolean> => {
    const current = run.current
    if (!current || current.controller.signal.aborted) return Promise.resolve(false)
    if (current.request) return current.request
    setLoading(true)
    setError(null)
    const request = ticketsApi.messages(ticketNo, current.cursor, current.controller.signal)
      .then((page) => {
        if (current.controller.signal.aborted) return false
        current.cursor = page.nextAfterId
        current.remaining = page.hasMore
        setMessages((existing) => mergeMessages(existing, page.data))
        setHasMore(page.hasMore)
        return page.hasMore
      })
      .catch((failure: unknown) => {
        if (!current.controller.signal.aborted) setError(asApiError(failure).message)
        return false
      })
      .finally(() => {
        current.request = undefined
        if (!current.controller.signal.aborted) setLoading(false)
      })
    current.request = request
    return request
  }, [ticketNo])

  useEffect(() => {
    const controller = new AbortController()
    run.current = { controller, cursor: 0, connected: false, remaining: true }
    void loadMore()
    return () => controller.abort()
  }, [loadMore])

  const catchUp = useCallback(() => {
    const current = run.current
    if (!current || current.catchup) return
    current.catchup = (async () => {
      while (!current.controller.signal.aborted && await loadMore()) { /* Continue from the REST cursor. */ }
    })().finally(() => { current.catchup = undefined })
  }, [loadMore])

  const onConnect = useCallback(() => {
    const current = run.current
    if (!current) return
    if (current.connected) {
      catchUp()
    } else {
      void Promise.resolve(current.request).then(() => {
        if (!current.controller.signal.aborted && !current.remaining) catchUp()
      })
    }
    current.connected = true
  }, [catchUp])

  useEffect(() => {
    const reconcile = () => { if (run.current?.remaining === false) catchUp() }
    window.addEventListener('focus', reconcile)
    return () => window.removeEventListener('focus', reconcile)
  }, [catchUp])

  return { messages, loading, hasMore, error, receive, loadMore, catchUp, onConnect }
}
