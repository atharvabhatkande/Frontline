import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { QueryClientProvider } from '@tanstack/react-query'
import { SessionLifecycle } from '@/auth/session-lifecycle'
import { AppErrorBoundary } from '@/components/app-error-boundary'
import { ThemeProvider } from '@/components/theme'
import { queryClient } from '@/config/query'
import { AppRoutes } from '@/routes/app-routes'
import './styles.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <ThemeProvider>
        <BrowserRouter>
          <AppErrorBoundary>
            <SessionLifecycle />
            <AppRoutes />
          </AppErrorBoundary>
        </BrowserRouter>
      </ThemeProvider>
    </QueryClientProvider>
  </StrictMode>,
)
