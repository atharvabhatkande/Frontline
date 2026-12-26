import { useRef, useState, type FormEvent } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Download, File, Paperclip, X } from 'lucide-react'
import { toast } from 'sonner'
import { ApiError, asApiError } from '@/api/errors'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { customerKeys, ticketsApi } from './ticket-api'
import { attachmentAccept, attachmentIssue, dateLabel, isFinished, sizeLabel, type TicketDetail } from './ticket-model'
import { Busy, InlineError, Pager } from './ticket-ui'

export function Attachments({ ticket, messageId, clearMessage }: {
  ticket: TicketDetail; messageId?: number; clearMessage: () => void
}) {
  const ticketNo = ticket.ticketNumber
  const queries = useQueryClient()
  const [page, setPage] = useState(0)
  const [progress, setProgress] = useState<number | null>(null)
  const [uploading, setUploading] = useState(false)
  const [downloading, setDownloading] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [file, setFile] = useState<File | null>(null)
  const input = useRef<HTMLInputElement>(null)
  const active = useRef(false)
  const query = useQuery({
    queryKey: [...customerKeys.attachments(ticketNo), page],
    queryFn: ({ signal }) => ticketsApi.attachments(ticketNo, page, signal),
  })

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (active.current || isFinished(ticket.ticketStatus) || !file) return
    const issue = attachmentIssue(file)
    if (issue) { setError(issue); return }
    active.current = true
    setError(null)
    setUploading(true)
    setProgress(null)
    try {
      await ticketsApi.upload(ticketNo, file, setProgress, messageId)
      setProgress(100)
      setFile(null)
      if (input.current) input.current.value = ''
      clearMessage()
      void queries.invalidateQueries({ queryKey: customerKeys.attachments(ticketNo) })
      toast.success('Attachment uploaded')
    } catch (failure) {
      setError(asApiError(failure).message)
      if (failure instanceof ApiError && failure.status === 409) {
        void queries.invalidateQueries({ queryKey: customerKeys.detail(ticketNo) })
      }
    } finally {
      active.current = false
      setUploading(false)
    }
  }

  async function download(attachment: NonNullable<typeof query.data>['data'][number]) {
    setDownloading(attachment.id)
    try {
      await ticketsApi.download(ticketNo, attachment)
    } catch (failure) {
      const error = asApiError(failure)
      toast.error(error.status === 404 ? 'This attachment is unavailable.' : error.message)
    } finally {
      setDownloading(null)
    }
  }

  return <Card id="ticket-attachments" aria-labelledby="attachments-title" className="scroll-mt-20 px-5 py-4">
    <h2 id="attachments-title" className="font-semibold">Attachments</h2>
    <p className="mt-1 text-sm text-muted-foreground">Screenshots and logs shared on this ticket.</p>
    {query.isPending ? <Busy label="Loading attachments" />
      : query.isError ? <div className="mt-3"><InlineError message={query.error.message} retry={() => void query.refetch()} /></div>
        : query.data.data.length ? <ul className="mt-3 divide-y divide-border">
          {query.data.data.map((attachment) => <li key={attachment.id} className="flex items-center gap-3 py-3">
            <File size={18} className="shrink-0 text-primary" aria-hidden="true" />
            <div className="min-w-0 flex-1">
              <div className="break-all text-sm font-medium">{attachment.fileName}</div>
              <div className="mt-0.5 text-xs text-muted-foreground">
                {sizeLabel(attachment.sizeBytes)} · {dateLabel(attachment.createdAt)}
                {attachment.messageId != null && ' · Message #' + attachment.messageId}
              </div>
            </div>
            <Button size="icon" variant="outline" disabled={downloading !== null}
              aria-label={'Download ' + attachment.fileName} title="Download file" onClick={() => void download(attachment)}>
              <Download />
            </Button>
          </li>)}
        </ul> : <p className="py-4 text-sm text-muted-foreground">No attachments yet.</p>}
    {query.data && <Pager page={page} totalPages={query.data.totalPages} onPage={setPage} />}
    {!isFinished(ticket.ticketStatus) && <form onSubmit={submit} className="mt-3 space-y-3 border-t border-border pt-4">
      {messageId != null && <p className="flex items-center justify-between gap-2 rounded-lg bg-muted px-3 py-1.5 text-sm">
        Attaching to message #{messageId}
        <Button type="button" size="icon" variant="ghost" disabled={uploading} aria-label="Attach to ticket instead" onClick={clearMessage}><X /></Button>
      </p>}
      <label htmlFor="customer-attachment-file" className="block text-sm font-semibold">Choose an attachment</label>
      <input ref={input} id="customer-attachment-file" type="file" accept={attachmentAccept} disabled={uploading}
        aria-describedby="attachment-formats"
        className="block w-full text-sm text-muted-foreground outline-none file:mr-3 file:rounded-lg file:border-0 file:bg-muted file:px-3 file:py-2 file:font-semibold file:text-foreground focus-visible:ring-2 focus-visible:ring-ring"
        onChange={(e) => {
          const selected = e.target.files?.[0] ?? null
          const issue = selected && attachmentIssue(selected)
          setError(issue || null)
          setFile(issue ? null : selected)
          if (issue) e.target.value = ''
        }} />
      <p id="attachment-formats" className="text-xs text-muted-foreground">PNG, JPEG, TXT, or LOG up to 5 MiB.</p>
      {error && <InlineError message={error} />}
      {uploading && <progress className="block w-full accent-primary" aria-label="Upload progress" value={progress ?? undefined} max={100} />}
      <div className="flex justify-end"><Button type="submit" variant="outline" disabled={!file || uploading}>
        <Paperclip /> {uploading ? 'Uploading…' : 'Upload attachment'}
      </Button></div>
    </form>}
  </Card>
}
