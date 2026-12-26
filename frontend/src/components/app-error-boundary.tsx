import { Component, type ReactNode } from 'react'
import { ErrorState } from '@/components/states'

export class AppErrorBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    if (!this.state.failed) return this.props.children
    return <main className="mx-auto max-w-2xl p-6 sm:py-16">
      <ErrorState title="Frontline couldn't load" description="Reload the page to try again."
        retry={() => window.location.reload()} />
    </main>
  }
}
