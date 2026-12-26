import { useEffect, useEffectEvent, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { Client } from '@stomp/stompjs'
import { apiBaseUrl } from '@/config/env'
import { useSession } from '@/hooks/use-session'
import { customerKeys, ticketsApi } from '@/features/customer/ticket-api'
import type { ChatMessage } from '@/features/customer/ticket-model'
import { staffKeys } from '@/features/staff/staff-api'
import { mayManage } from '@/features/staff/staff-permissions'

type SocketState = 'connecting' | 'live' | 'reconnecting'
interface ConversationEvent {
  type: 'MESSAGE_CREATED' | 'ATTACHMENT_ADDED'
  ticketNumber: string
  message: ChatMessage | null
}

function readEvent<T>(body: string): T | null {
  try { return JSON.parse(body) as T } catch { return null }
}

export function useTicketSocket(options: {
  ticketNo?: string
  onMessage?: (message: ChatMessage) => void
  onConnect?: () => void
  onRemoved?: () => void
} = {}) {
  const { session } = useSession()
  const token = session?.accessToken
  const role = session?.role
  const { ticketNo } = options
  const queries = useQueryClient()
  const [state, setState] = useState<SocketState>('connecting')
  const receiveMessage = useEffectEvent((message: ChatMessage) => options.onMessage?.(message))
  const connected = useEffectEvent(() => options.onConnect?.())
  const removed = useEffectEvent(() => options.onRemoved?.())

  useEffect(() => {
    if (!token) return
    setState('connecting')
    let disposed = false
    const url = new URL(apiBaseUrl.replace(/\/$/, '') + '/ws', window.location.origin)
    url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
    const client = new Client({
      brokerURL: url.href, connectHeaders: { Authorization: 'Bearer ' + token },
      reconnectDelay: 1500, maxReconnectDelay: 10_000, connectionTimeout: 8000,
      heartbeatIncoming: 0, heartbeatOutgoing: 0,
    })
    const refreshLists = () => {
      if (role === 'CUSTOMER') void queries.invalidateQueries({ queryKey: customerKeys.lists })
      else {
        void queries.invalidateQueries({ queryKey: staffKeys.tickets })
        if (role && mayManage(role)) void queries.invalidateQueries({ queryKey: staffKeys.agents })
      }
    }
    const refreshTicket = async () => {
      if (!ticketNo) return true
      try {
        await queries.fetchQuery({
          queryKey: customerKeys.detail(ticketNo),
          queryFn: ({ signal }) => ticketsApi.detail(ticketNo, signal),
          staleTime: 0,
        })
      } catch { return false }
      if (disposed) return false
      void queries.invalidateQueries({ queryKey: customerKeys.history(ticketNo) })
      void queries.invalidateQueries({ queryKey: customerKeys.attachments(ticketNo) })
      void queries.invalidateQueries({ queryKey: customerKeys.feedback(ticketNo) })
      return true
    }

    client.onConnect = () => {
      if (disposed) return
      const receiveChange = ({ body }: { body: string }) => {
        if (disposed) return
        const event = readEvent<{ ticketNumber: string; type: string }>(body)
        if (!event?.ticketNumber) return
        refreshLists()
        if (event.ticketNumber === ticketNo) {
          if (role === 'AGENT' && event.type === 'REMOVED') {
            removed()
            queries.removeQueries({ queryKey: customerKeys.detail(ticketNo) })
            queries.removeQueries({ queryKey: customerKeys.history(ticketNo) })
            queries.removeQueries({ queryKey: customerKeys.attachments(ticketNo) })
            return
          }
          void refreshTicket()
        }
      }
      client.subscribe('/user/queue/tickets', receiveChange)
      if (role && mayManage(role)) client.subscribe('/topic/manager', receiveChange)
      if (ticketNo) {
        client.subscribe('/topic/conversations/' + ticketNo, ({ body }) => {
          if (disposed) return
          const event = readEvent<ConversationEvent>(body)
          if (event?.ticketNumber !== ticketNo) return
          if (event.type === 'MESSAGE_CREATED' && event.message) receiveMessage(event.message)
          if (event.type === 'ATTACHMENT_ADDED') {
            void queries.invalidateQueries({ queryKey: customerKeys.attachments(ticketNo) })
          }
        })
      }
      setState('live')
      refreshLists()
      void refreshTicket().then((allowed) => { if (allowed && !disposed) connected() })
    }
    client.onWebSocketClose = () => { if (!disposed) setState('reconnecting') }
    client.onStompError = () => {
      if (!disposed) {
        setState('reconnecting')
        client.forceDisconnect()
      }
    }
    client.activate()
    return () => {
      disposed = true
      void client.deactivate({ force: true })
    }
  }, [queries, role, ticketNo, token])

  return state
}
