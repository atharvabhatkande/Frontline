import { useRef, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { ArrowLeft } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { asApiError } from '@/api/errors'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { customerKeys, ticketsApi } from './ticket-api'
import { categories, categoryLabel, retryKey, ticketHref, ticketSchema, type TicketDraft } from './ticket-model'
import { Field, fieldClass, FormTextarea, InlineError, SectionHeading } from './ticket-ui'

export function NewTicket() {
  const navigate = useNavigate()
  const queries = useQueryClient()
  const attempt = useRef<ReturnType<typeof retryKey> | null>(null)
  const busy = useRef(false)
  const [failure, setFailure] = useState<string | null>(null)
  const { register, handleSubmit, setError, formState: { errors, isSubmitting } } = useForm<TicketDraft>({
    resolver: zodResolver(ticketSchema), defaultValues: { subject: '', description: '', category: 'GENERAL' },
  })

  const submit = handleSubmit(async (draft) => {
    if (busy.current) return
    busy.current = true
    setFailure(null)
    attempt.current = retryKey(attempt.current, JSON.stringify(draft))
    try {
      const ticket = await ticketsApi.create(draft, attempt.current.key)
      void queries.invalidateQueries({ queryKey: customerKeys.lists })
      toast.success('Ticket created')
      navigate(ticketHref(ticket.ticketNumber), { replace: true })
    } catch (error) {
      const apiError = asApiError(error)
      for (const issue of apiError.issues) {
        if (issue.field === 'subject' || issue.field === 'category' || issue.field === 'description') {
          setError(issue.field, { message: issue.message })
        }
      }
      setFailure(apiError.message)
      toast.error('Could not create the ticket')
    } finally {
      busy.current = false
    }
  })

  return <div className="max-w-3xl">
    <Button asChild variant="ghost" className="-ml-3 mb-2"><Link to="/customer/tickets"><ArrowLeft /> My tickets</Link></Button>
    <SectionHeading title="New ticket" description="Tell the support team what happened and how they can help." />
    <Card className="p-5 sm:p-7">
      <form noValidate onSubmit={submit} className="space-y-5">
        {failure && <InlineError message={failure} />}
        <Field id="subject" label="Subject" error={errors.subject?.message}>
          <Input {...register('subject')} id="subject" maxLength={255} placeholder="A short summary of your request"
            aria-invalid={!!errors.subject} aria-describedby={errors.subject ? 'subject-error' : undefined} />
        </Field>
        <Field id="category" label="Category" error={errors.category?.message}>
          <select {...register('category')} id="category" className={fieldClass + ' h-11'} aria-invalid={!!errors.category}
            aria-describedby={errors.category ? 'category-error' : undefined}>
            {categories.map((category) => <option key={category} value={category}>{categoryLabel(category)}</option>)}
          </select>
        </Field>
        <Field id="description" label="Description" error={errors.description?.message}>
          <FormTextarea {...register('description')} id="description" rows={7} maxLength={10_000}
            placeholder="Include the steps you took and what you expected to happen." aria-invalid={!!errors.description}
            aria-describedby={errors.description ? 'description-error' : 'description-hint'} />
        </Field>
        <p id="description-hint" className="text-sm text-muted-foreground">You can add screenshots or logs after creating the ticket.</p>
        <div className="flex flex-wrap items-center justify-end gap-2 border-t border-border pt-5">
          <Button asChild variant="ghost"><Link to="/customer/tickets">Cancel</Link></Button>
          <Button type="submit" disabled={isSubmitting}>{isSubmitting ? 'Creating…' : 'Create ticket'}</Button>
        </div>
      </form>
    </Card>
  </div>
}
