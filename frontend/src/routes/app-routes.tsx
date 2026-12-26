import { lazy, Suspense } from 'react'
import { Link, Navigate, Outlet, Route, Routes } from 'react-router-dom'
import { DashboardSkeleton, ErrorState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { useSession } from '@/hooks/use-session'
import { AuthLayout } from '@/layouts/auth-layout'
import { portals } from '@/routes/portals'
import type { Role } from '@/types/api'

const AppLayout = lazy(() => import('@/layouts/app-layout').then((mod) => ({ default: mod.AppLayout })))
const AuthPage = lazy(() => import('@/pages/auth-page').then((mod) => ({ default: mod.AuthPage })))
const CustomerDashboard = lazy(() => import('@/features/customer/customer-dashboard').then((mod) => ({ default: mod.CustomerDashboard })))
const MyTickets = lazy(() => import('@/features/customer/my-tickets').then((mod) => ({ default: mod.MyTickets })))
const NewTicket = lazy(() => import('@/features/customer/new-ticket').then((mod) => ({ default: mod.NewTicket })))
const TicketDetails = lazy(() => import('@/features/customer/ticket-details').then((mod) => ({ default: mod.TicketDetails })))
const StaffDashboard = lazy(() => import('@/features/staff/work-queue').then((mod) => ({ default: mod.StaffDashboard })))
const StaffQueue = lazy(() => import('@/features/staff/work-queue').then((mod) => ({ default: mod.StaffQueue })))
const AgentDirectory = lazy(() => import('@/features/staff/directories').then((mod) => ({ default: mod.AgentDirectory })))
const StaffDirectory = lazy(() => import('@/features/staff/directories').then((mod) => ({ default: mod.StaffDirectory })))
const CopilotPage = lazy(() => import('@/features/staff/copilot-panel').then((mod) => ({ default: mod.CopilotPage })))
const Invitations = lazy(() => import('@/features/staff/invitations').then((mod) => ({ default: mod.Invitations })))

function RequireRole({ role }: { role: Role }) {
  const { session } = useSession()
  if (!session) {
    const login = role === 'CUSTOMER' ? '/auth/customer/login' : '/auth/staff/login'
    return <Navigate replace to={login} />
  }
  if (session.role !== role) return <Navigate replace to="/forbidden" />
  return <Outlet />
}

function HomeRedirect() {
  const { session } = useSession()
  return <Navigate to={session ? portals[session.role].base : '/auth/customer/login'} replace />
}

function StatusPage({ forbidden = false }: { forbidden?: boolean }) {
  return <main className="mx-auto max-w-2xl p-6 sm:py-16">
    <ErrorState title={forbidden ? 'Access restricted' : 'Page not found'}
      description={forbidden ? 'This workspace belongs to a different account role.' : 'This address does not match a page in Frontline.'}
      action={<Button asChild variant="outline"><Link to="/">Back to Frontline</Link></Button>} />
  </main>
}

export function AppRoutes() {
  return <Suspense fallback={<main className="mx-auto max-w-2xl p-8"><DashboardSkeleton /></main>}><Routes>
    <Route index element={<HomeRedirect />} />
    <Route element={<AuthLayout />}>
      <Route path="/auth/:kind/login" element={<AuthPage mode="login" />} />
      <Route path="/auth/:kind/register" element={<AuthPage mode="register" />} />
    </Route>
    <Route element={<RequireRole role="CUSTOMER" />}>
      <Route path="/customer" element={<AppLayout />}>
        <Route index element={<CustomerDashboard />} />
        <Route path="tickets" element={<MyTickets />} />
        <Route path="tickets/new" element={<NewTicket />} />
        <Route path="tickets/:ticketNo" element={<TicketDetails />} />
        <Route path="*" element={<StatusPage />} />
      </Route>
    </Route>
    {Object.entries(portals).filter(([key]) => key !== 'CUSTOMER').map(([key, portal]) => {
      const role = key as Role
      const queue = role === 'AGENT' ? 'assignments' : 'queue'
      return <Route key={role} element={<RequireRole role={role} />}>
        <Route path={portal.base} element={<AppLayout />}>
          <Route index element={<StaffDashboard />} />
          <Route path={queue} element={<StaffQueue />} />
          <Route path={queue + '/:ticketNo'} element={<TicketDetails />} />
          <Route path="invitations" element={<Invitations />} />
          <Route path="copilot" element={<CopilotPage />} />
          {role !== 'AGENT' && <Route path="agents" element={<AgentDirectory />} />}
          {role === 'SUPER_ADMIN' && <Route path="staff" element={<StaffDirectory />} />}
          <Route path="*" element={<StatusPage />} />
        </Route>
      </Route>
    })}
    <Route path="/forbidden" element={<StatusPage forbidden />} />
    <Route path="*" element={<StatusPage />} />
  </Routes></Suspense>
}
