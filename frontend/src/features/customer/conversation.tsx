import { useRef, useState, type FormEvent } from 'react'
import { MessageSquareText, Paperclip, Send } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useSession } from '@/hooks/use-session'
import { ApiError, asApiError } from '@/api/errors'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { cn } from '@/lib/utils'
import { customerKeys, ticketsApi } from './ticket-api'
import { dateLabel, isFinished, retryKey, type TicketDetail } from './ticket-model'
import { Busy, FormTextarea, InlineError } from './ticket-ui'
import type { useConversation } from './use-conversation'
import type { useTicketSocket } from '@/hooks/use-ticket-socket'

export function Conversation({ ticket, timeline, connection, onAttach, draft, setDraft }: {
  ticket: TicketDetail
  timeline: ReturnType<typeof useConversation>
  connection: ReturnType<typeof useTicketSocket>
  onAttach: (messageId: number) => void
  draft: string
  setDraft: (value: string) => void
}) {
  const { session } = useSession()
  const [error, setError] = useState<string | null>(null)
  const [sending, setSending] = useState(false)
  const inFlight = useRef(false)
  const attempt = useRef<ReturnType<typeof retryKey> | null>(null)
  const queries = useQueryClient()
  const finished = isFinished(ticket.ticketStatus)

  async function send(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const message = draft.trim()
    if (inFlight.current || finished) return
    if (!message || message.length > 4000) {
      setError('Enter a message of up to 4,000 characters.')
      return
    }
    inFlight.current = true
    setSending(true)
    setError(null)
    attempt.current = retryKey(attempt.current, message)
    try {
      timeline.receive(await ticketsApi.send(ticket.ticketNumber, message, attempt.current.key))
      attempt.current = null
      setDraft('')
    } catch (failure) {
      setError(asApiError(failure).message)
      if (failure instanceof ApiError && failure.status === 409) {
        void queries.invalidateQueries({ queryKey: customerKeys.detail(ticket.ticketNumber) })
      }
    } finally {
      inFlight.current = false
      setSending(false)
    }
  }

  return <Card aria-labelledby="conversation-title" className="min-w-0">
    <header className="flex flex-wrap items-center justify-between gap-2 border-b border-border px-5 py-4">
      <h2 id="conversation-title" className="font-semibold">Conversation</h2>
      <span role="status" className="flex items-center gap-1.5 text-xs text-muted-foreground">
        <span className={cn('size-2 rounded-full', connection === 'live' ? 'bg-emerald-500' : 'bg-amber-500')} aria-hidden="true" />
        {connection === 'live' ? 'Live' : connection === 'connecting' ? 'Connecting…' : 'Reconnecting…'}
      </span>
    </header>
    <div className="space-y-4 px-5 py-5">
      {timeline.error && <InlineError message={timeline.error} retry={() => void timeline.loadMore()} />}
      {timeline.messages.length ? <ol className="space-y-4" aria-label="Ticket messages" aria-live="polite">
        {timeline.messages.map((message) => {
          const own = session?.role === 'CUSTOMER' ? message.sender.accountType === 'CUSTOMER'
            : message.sender.accountType === 'EMPLOYEE' && message.sender.displayName === session?.username
          return <li key={message.id} className={cn('flex', own && 'justify-end')}>
            <article className={cn('min-w-0 max-w-[min(100%,40rem)] rounded-xl border border-border px-3.5 py-3',
              own ? 'bg-accent/65' : 'bg-background/70')}>
              <header className="flex flex-wrap items-baseline gap-x-2 gap-y-1 text-xs">
                <span className="font-semibold">{own ? 'You' : message.sender.displayName || 'Support'}</span>
                <time dateTime={message.createdAt ?? undefined} className="text-muted-foreground">{dateLabel(message.createdAt)}</time>
              </header>
              <p className="mt-1.5 whitespace-pre-wrap break-words text-sm leading-6">{message.message}</p>
              {own && !finished && <Button type="button" variant="ghost" className="mt-1 h-8 px-1.5 text-xs text-muted-foreground"
                onClick={() => onAttach(message.id)}><Paperclip /> Attach file</Button>}
            </article>
          </li>
        })}
      </ol> : !timeline.loading && !timeline.error && <div className="grid justify-items-center gap-2 py-6 text-center">
        <MessageSquareText className="text-primary" size={25} aria-hidden="true" />
        <p className="text-sm font-semibold">No messages yet</p>
        <p className="text-sm text-muted-foreground">{finished ? 'This conversation is read-only.' : 'Send a message to follow up with support.'}</p>
      </div>}
      {timeline.loading ? <Busy label="Loading messages" /> : timeline.hasMore && !timeline.error
        ? <Button type="button" variant="outline" onClick={() => void timeline.loadMore()}>Load more messages</Button> : null}
    </div>
    {finished ? <p className="border-t border-border px-5 py-4 text-sm text-muted-foreground">Reopen this ticket to send another message.</p>
      : <form onSubmit={send} className="space-y-3 border-t border-border px-5 py-4">
        {error && <InlineError message={error} />}
        <label htmlFor="customer-message" className="block text-sm font-semibold">Your message</label>
        <FormTextarea id="customer-message" rows={3} maxLength={4000} value={draft} disabled={sending}
          placeholder={session?.role === 'CUSTOMER' ? 'Write a message to the support team…' : 'Write a reply to the customer…'}
          onChange={(e) => setDraft(e.target.value)} />
        <div className="flex justify-end">
          <Button type="submit" disabled={sending || !draft.trim()}><Send /> {sending ? 'Sending…' : 'Send message'}</Button>
        </div>
      </form>}
  </Card>
}
