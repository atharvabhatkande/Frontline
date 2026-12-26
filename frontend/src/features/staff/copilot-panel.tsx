import { useState, type FormEvent } from 'react'
import { Bot, CornerDownLeft } from 'lucide-react'
import { asApiError } from '@/api/errors'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Field, FormTextarea, InlineError, SectionHeading } from '@/features/customer/ticket-ui'
import { staffApi } from './staff-api'

export function CopilotPanel({ ticketNo, onUseDraft }: { ticketNo?: string; onUseDraft?: (draft: string) => void }) {
  const [number, setNumber] = useState(ticketNo ?? '')
  const [prompt, setPrompt] = useState('')
  const [draft, setDraft] = useState('')
  const [mode, setMode] = useState<'local' | 'live'>()
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<string | null>(null)
  async function ask(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending || !number.trim() || !prompt.trim()) return
    setPending(true)
    setError(null)
    setDraft('')
    setMode(undefined)
    try {
      const reply = await staffApi.copilot(number.trim(), prompt.trim())
      setDraft(reply.response ?? '')
      setMode(reply.mode)
      if (!reply.response?.trim()) setError('Copilot returned an empty suggestion. Try a more specific request.')
    } catch (failure) {
      setError(asApiError(failure).message)
    } finally {
      setPending(false)
    }
  }
  return <Card id="copilot" className="px-5 py-4">
    <h2 className="flex items-center gap-2 font-semibold"><Bot size={18} className="text-primary" /> AI Copilot</h2>
    <p className="mt-1 text-sm text-muted-foreground">Ask about ticket history or draft a reply. Review suggestions before sharing.</p>
    <form onSubmit={ask} className="mt-4 space-y-3">
      {!ticketNo && <Field id="copilot-ticket" label="Ticket number"><Input id="copilot-ticket" required
        maxLength={100} value={number} onChange={(event) => setNumber(event.target.value)} /></Field>}
      <Field id="copilot-prompt" label="What would you like help with?">
        <FormTextarea id="copilot-prompt" required maxLength={4000} rows={3} value={prompt}
          onChange={(event) => setPrompt(event.target.value)} placeholder="Draft a reply asking for steps to reproduce." />
      </Field>
      {error && <InlineError message={error} />}
      <Button type="submit" disabled={pending || !prompt.trim() || !number.trim()}>{pending ? 'Generating…' : 'Ask Copilot'}</Button>
    </form>
    {mode && <div className="mt-4 space-y-3 border-t border-border pt-4">
      {mode === 'local' && <p className="rounded-lg bg-muted px-3 py-2 text-xs text-muted-foreground">Local demonstration. Uses a predefined reply without calling an AI provider.</p>}
      <Field id="copilot-draft" label="Editable suggestion">
        <FormTextarea id="copilot-draft" value={draft} maxLength={4000} rows={5} onChange={(event) => setDraft(event.target.value)} />
      </Field>
      {onUseDraft && <Button type="button" variant="outline" disabled={!draft.trim()} onClick={() => onUseDraft(draft)}><CornerDownLeft /> Use in reply</Button>}
    </div>}
  </Card>
}

export function CopilotPage() {
  return <div className="max-w-3xl"><SectionHeading title="Copilot" description="Use the number of a ticket you can access." /><CopilotPanel /></div>
}
