import type { LucideIcon } from 'lucide-react'
import { CircleAlert, Inbox } from 'lucide-react'
import type { ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'

export function EmptyState({ icon: Icon = Inbox, title, description, action }:
  { icon?: LucideIcon; title: string; description: string; action?: ReactNode }) {
  return (
    <Card className="grid min-h-68 place-content-center justify-items-center gap-2 px-6 py-12 text-center">
      <span className="mb-2 grid size-12 place-items-center rounded-xl bg-accent text-accent-foreground"><Icon size={22} /></span>
      <h2 className="text-base font-semibold">{title}</h2>
      <p className="max-w-sm text-sm leading-6 text-muted-foreground">{description}</p>
      {action && <div className="mt-3">{action}</div>}
    </Card>
  )
}

export function ErrorState({ title = 'Something went wrong', description, retry, action }:
  { title?: string; description: string; retry?: () => void; action?: ReactNode }) {
  return <EmptyState icon={CircleAlert} title={title} description={description}
    action={retry ? <Button variant="outline" onClick={retry}>Try again</Button> : action} />
}

export function DashboardSkeleton() {
  return (
    <div aria-label="Loading workspace" role="status" className="motion-safe:animate-pulse">
      <div className="h-8 w-48 rounded bg-muted" />
      <div className="mt-3 h-4 w-64 max-w-full rounded bg-muted" />
      <div className="mt-9 grid gap-4 sm:grid-cols-2">
        {[1, 2].map((key) => <div key={key} className="h-32 rounded-xl border border-border bg-muted" />)}
      </div>
    </div>
  )
}
