import * as Dialog from '@radix-ui/react-dialog'
import type { ReactNode } from 'react'
import { Button } from '@/components/ui/button'

export function ConfirmDialog({ title, description, trigger, confirm, pending, onConfirm }:
  { title: string; description: string; trigger: ReactNode; confirm: string; pending?: boolean; onConfirm: () => void }) {
  return <Dialog.Root>
    <Dialog.Trigger asChild>{trigger}</Dialog.Trigger>
    <Dialog.Portal>
      <Dialog.Overlay className="fixed inset-0 z-40 bg-black/45" />
      <Dialog.Content className="fixed top-1/2 left-1/2 z-50 w-[min(28rem,calc(100%-2rem))] -translate-1/2 rounded-xl border border-border bg-card p-6">
        <Dialog.Title className="text-lg font-semibold">{title}</Dialog.Title>
        <Dialog.Description className="mt-2 text-sm leading-6 text-muted-foreground">{description}</Dialog.Description>
        <div className="mt-5 flex flex-wrap justify-end gap-2">
          <Dialog.Close asChild><Button variant="outline">Cancel</Button></Dialog.Close>
          <Dialog.Close asChild><Button disabled={pending} onClick={onConfirm}>{confirm}</Button></Dialog.Close>
        </div>
      </Dialog.Content>
    </Dialog.Portal>
  </Dialog.Root>
}
