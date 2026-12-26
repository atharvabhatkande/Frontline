import { useState } from 'react'
import * as Dialog from '@radix-ui/react-dialog'
import * as Dropdown from '@radix-ui/react-dropdown-menu'
import { ChevronDown, ChevronRight, LogOut, Menu, Moon, PanelLeftClose, PanelLeftOpen, Sun, X } from 'lucide-react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { toast } from 'sonner'
import { sessionStore } from '@/auth/session'
import { Brand } from '@/components/brand'
import { ThemeToggle, useAppearance } from '@/components/theme'
import { Button } from '@/components/ui/button'
import { useSession } from '@/hooks/use-session'
import { cn } from '@/lib/utils'
import { overview, portals, roleLabels } from '@/routes/portals'
import type { Role } from '@/types/api'

function Navigation({ role, compact = false, onNavigate }: { role: Role; compact?: boolean; onNavigate?: () => void }) {
  const portal = portals[role]
  return <nav aria-label="Workspace" className="grid gap-1">
    {[overview, ...portal.items].map(({ path, label, icon: Icon }) =>
      <NavLink key={path} end to={portal.base + (path ? '/' + path : '')}
        onClick={onNavigate} title={compact ? label : undefined} aria-label={compact ? label : undefined}
        className={({ isActive }) => cn('flex h-10 items-center gap-3 rounded-lg px-3 text-sm font-medium outline-none focus-visible:ring-2 focus-visible:ring-ring',
          isActive ? 'bg-accent text-accent-foreground' : 'text-muted-foreground hover:bg-muted hover:text-foreground',
          compact && 'justify-center px-0')}>
        <Icon size={17} strokeWidth={1.85} aria-hidden="true" />
        {!compact && label}
      </NavLink>)}
  </nav>
}

function ProfileMenu({ username, role }: { username: string; role: Role }) {
  const { theme, toggle } = useAppearance()
  const initial = username[0]?.toUpperCase() ?? '?'
  const signOut = async () => {
    try {
      await sessionStore.logout()
      toast.success('Signed out')
    } catch {
      toast.error('Signed out on this device. Server sign-out could not be confirmed.')
    }
  }
  return <Dropdown.Root>
    <Dropdown.Trigger asChild>
      <Button type="button" variant="ghost" aria-label="Account menu" className="gap-2 px-1.5">
        <span aria-hidden="true" className="grid size-8 place-items-center rounded-full bg-accent text-sm font-semibold text-accent-foreground">{initial}</span>
        <span className="hidden max-w-40 truncate font-medium md:inline">{username}</span>
        <ChevronDown className="hidden text-muted-foreground md:block" />
      </Button>
    </Dropdown.Trigger>
    <Dropdown.Portal>
      <Dropdown.Content align="end" sideOffset={8} className="z-50 min-w-56 max-w-[calc(100vw-2rem)] rounded-xl border border-border bg-card p-1.5 text-sm text-foreground shadow-lg">
        <Dropdown.Label className="px-2.5 py-2">
          <div className="break-all font-semibold">{username}</div>
          <div className="mt-0.5 text-xs text-muted-foreground">{roleLabels[role]}</div>
        </Dropdown.Label>
        <Dropdown.Separator className="my-1 h-px bg-border" />
        <Dropdown.Item className="menu-item" onSelect={toggle}>
          {theme === 'dark' ? <Sun size={16} /> : <Moon size={16} />}
          {theme === 'dark' ? 'Light mode' : 'Dark mode'}
        </Dropdown.Item>
        <Dropdown.Item className="menu-item" onSelect={() => { void signOut() }}><LogOut size={16} /> Sign out</Dropdown.Item>
      </Dropdown.Content>
    </Dropdown.Portal>
  </Dropdown.Root>
}

export function AppLayout() {
  const { session } = useSession()
  const [compact, setCompact] = useState(false)
  const [mobileOpen, setMobileOpen] = useState(false)
  const { pathname } = useLocation()
  if (!session) return null
  const portal = portals[session.role]
  const page = portal.items.find(({ path }) => portal.base + '/' + path === pathname)
  const pageLabel = page?.label ?? (pathname.split('/').filter(Boolean).length === 3 ? 'Ticket details' : 'Overview')
  return <div className={cn('portal-layout', compact && 'portal-layout-compact')}>
    <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-60 focus:rounded focus:bg-card focus:p-3">Skip to content</a>
    <aside className="portal-sidebar">
      <div className={cn('mb-8 flex h-9 items-center gap-2', compact && 'justify-center')}>
        <Brand to={portal.base} compact={compact} />
      </div>
      {!compact && <p className="mb-2 px-3 text-xs font-semibold text-muted-foreground">{portal.label}</p>}
      <Navigation role={session.role} compact={compact} />
      <Button variant="ghost" size={compact ? 'icon' : 'default'} className={cn('mt-auto text-muted-foreground', compact && 'self-center')}
        aria-label={compact ? 'Expand sidebar' : 'Collapse sidebar'} onClick={() => setCompact(!compact)}>
        {compact ? <PanelLeftOpen /> : <><PanelLeftClose /> Collapse</>}
      </Button>
    </aside>
    <div className="min-w-0">
      <header className="portal-topbar">
        <Dialog.Root open={mobileOpen} onOpenChange={setMobileOpen}>
          <Dialog.Trigger asChild><Button variant="ghost" size="icon" className="lg:hidden" aria-label="Open navigation"><Menu /></Button></Dialog.Trigger>
          <Dialog.Portal>
            <Dialog.Overlay className="fixed inset-0 z-40 bg-black/45" />
            <Dialog.Content className="fixed inset-y-0 left-0 z-50 flex w-[min(18rem,90vw)] flex-col border-r border-border bg-card p-5 outline-none">
              <div className="mb-7 flex items-center justify-between">
                <Dialog.Title className="font-semibold">Frontline</Dialog.Title>
                <Dialog.Close asChild><Button variant="ghost" size="icon" aria-label="Close navigation"><X /></Button></Dialog.Close>
              </div>
              <Dialog.Description className="mb-3 text-xs font-semibold text-muted-foreground">{portal.label}</Dialog.Description>
              <Navigation role={session.role} onNavigate={() => setMobileOpen(false)} />
            </Dialog.Content>
          </Dialog.Portal>
        </Dialog.Root>
        <div className="flex min-w-0 flex-1 items-center gap-2 text-sm">
          <span className="truncate text-muted-foreground">{portal.label}</span>
          <ChevronRight size={14} className="shrink-0 text-muted-foreground" aria-hidden="true" />
          <span className="truncate font-semibold">{pageLabel}</span>
        </div>
        <ThemeToggle />
        <span className="mx-1 h-6 w-px bg-border" aria-hidden="true" />
        <ProfileMenu username={session.username} role={session.role} />
      </header>
      <main id="main" tabIndex={-1} className="portal-content"><Outlet /></main>
    </div>
  </div>
}
