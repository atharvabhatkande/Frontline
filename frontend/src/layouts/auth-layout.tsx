import { ArrowUpRight, Headset, MessageSquareText, Ticket } from 'lucide-react'
import { Outlet } from 'react-router-dom'
import { Brand } from '@/components/brand'
import { ThemeToggle } from '@/components/theme'

export function AuthLayout() {
  return (
    <div className="auth-layout">
      <div className="auth-workspace">
        <header className="flex items-center justify-between">
          <Brand />
          <ThemeToggle />
        </header>
        <main id="main" className="auth-content"><Outlet /></main>
        <footer className="text-xs text-muted-foreground">Frontline Support</footer>
      </div>
      <aside className="auth-visual" aria-hidden="true">
        <div className="signal-grid" />
        <div className="signal-orbit signal-orbit-outer" />
        <div className="signal-orbit signal-orbit-inner" />
        <div className="signal-connector" />
        <div className="signal-node signal-node-left"><Ticket size={25} strokeWidth={1.5} /></div>
        <div className="signal-node signal-node-main"><Headset size={51} strokeWidth={1.3} /></div>
        <div className="signal-node signal-node-right"><MessageSquareText size={25} strokeWidth={1.5} /></div>
        <div className="auth-visual-caption">
          <span className="grid size-9 place-items-center rounded-full border border-white/25"><ArrowUpRight size={17} /></span>
          <p className="max-w-xs text-3xl font-semibold leading-tight tracking-[-0.045em]">One workspace for every support request.</p>
        </div>
      </aside>
    </div>
  )
}
