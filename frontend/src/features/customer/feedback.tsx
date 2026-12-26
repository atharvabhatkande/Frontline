import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Star } from 'lucide-react'
import { z } from 'zod'
import { toast } from 'sonner'
import { ApiError, asApiError } from '@/api/errors'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { cn } from '@/lib/utils'
import { customerKeys, ticketsApi } from './ticket-api'
import { dateLabel, isFinished, type TicketDetail } from './ticket-model'
import { Busy, Field, FormTextarea, InlineError } from './ticket-ui'

const feedbackSchema = z.object({
  rating: z.coerce.number<string>().int().min(1, 'Choose a rating.').max(5),
  description: z.string().max(255, 'Use 255 characters or fewer.'),
})
const stars = [1, 2, 3, 4, 5] as const

export function TicketFeedback({ ticket, canSubmit = true }: { ticket: TicketDetail; canSubmit?: boolean }) {
  const ticketNo = ticket.ticketNumber
  const queries = useQueryClient()
  const key = customerKeys.feedback(ticketNo)
  const query = useQuery({ queryKey: key, queryFn: ({ signal }) => ticketsApi.feedback(ticketNo, signal) })
  const feedback = query.data
  const [error, setError] = useState<string | null>(null)
  const active = useRef(false)
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<
    z.input<typeof feedbackSchema>, unknown, z.output<typeof feedbackSchema>
  >({ resolver: zodResolver(feedbackSchema), defaultValues: { rating: '', description: '' } })

  const submit = handleSubmit(async ({ rating, description }) => {
    if (!canSubmit || active.current || query.data !== null || !isFinished(ticket.ticketStatus)) return
    active.current = true
    setError(null)
    try {
      await ticketsApi.submitFeedback(ticketNo, rating, description)
      await queries.invalidateQueries({ queryKey: key })
      toast.success('Feedback submitted')
    } catch (failure) {
      setError(asApiError(failure).message)
      if (failure instanceof ApiError && (failure.status === 409 || failure.status === 403)) {
        await Promise.all([queries.invalidateQueries({ queryKey: key }),
          queries.invalidateQueries({ queryKey: customerKeys.detail(ticketNo) })])
      }
    } finally {
      active.current = false
    }
  })

  return <Card aria-labelledby="feedback-title" className="px-5 py-4">
    <h2 id="feedback-title" className="font-semibold">Feedback</h2>
    {query.isPending ? <Busy label="Loading feedback" /> : query.isError
      ? <div className="mt-3"><InlineError message={query.error.message} retry={() => void query.refetch()} /></div>
      : feedback ? <div className="mt-3 space-y-2">
        <div className="flex items-center gap-1.5" aria-label={feedback.rating + ' out of 5 stars'}>
          {stars.map((star) => <Star key={star} size={17} aria-hidden="true"
            className={cn(star <= feedback.rating ? 'fill-primary text-primary' : 'text-muted-foreground')} />)}
          <span className="ml-1 text-sm font-semibold">{feedback.rating}/5</span>
        </div>
        {feedback.description && <p className="whitespace-pre-wrap break-words text-sm leading-6">{feedback.description}</p>}
        <time dateTime={feedback.createdAt ?? undefined} className="text-xs text-muted-foreground">{dateLabel(feedback.createdAt)}</time>
      </div> : !canSubmit ? <p className="mt-2 text-sm text-muted-foreground">The customer has not submitted feedback.</p>
      : !isFinished(ticket.ticketStatus) ? <p className="mt-2 text-sm text-muted-foreground">
        You can rate this ticket once it is resolved.
      </p> : <form noValidate onSubmit={submit} className="mt-3 space-y-3">
        {error && <InlineError message={error} />}
        <fieldset aria-describedby={errors.rating ? 'rating-error' : undefined}>
          <legend className="mb-2 text-sm font-semibold">Rate your support experience</legend>
          <div className="flex flex-wrap gap-1.5">
            {stars.map((star) => <label key={star} className="relative cursor-pointer">
              <input className="peer sr-only" type="radio" value={star} {...register('rating')} />
              <span className="grid size-9 place-items-center rounded-lg border border-border text-sm peer-checked:border-ring peer-checked:bg-accent peer-checked:text-accent-foreground peer-focus-visible:ring-2 peer-focus-visible:ring-ring">
                <span aria-hidden="true">{star}</span><span className="sr-only">{star} of 5 stars</span>
              </span>
            </label>)}
          </div>
          {errors.rating && <p id="rating-error" className="mt-2 text-sm text-danger">{errors.rating.message}</p>}
        </fieldset>
        <Field id="feedback-description" label="Comment (optional)" error={errors.description?.message}>
          <FormTextarea id="feedback-description" maxLength={255} {...register('description')}
            aria-invalid={!!errors.description} aria-describedby={errors.description ? 'feedback-description-error' : undefined} />
        </Field>
        <Button type="submit" variant="outline" disabled={isSubmitting}>{isSubmitting ? 'Submitting…' : 'Submit feedback'}</Button>
      </form>}
  </Card>
}
