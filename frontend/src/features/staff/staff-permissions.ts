import type { Role, TicketStatus } from '@/types/api'

export const mayManage = (role: Role) => role === 'MANAGER' || role === 'SUPER_ADMIN'

export function invitationRoles(role: Role): Role[] {
  if (role === 'SUPER_ADMIN') return ['CUSTOMER', 'AGENT', 'MANAGER']
  if (role === 'MANAGER') return ['CUSTOMER', 'AGENT']
  return role === 'AGENT' ? ['CUSTOMER'] : []
}

export function permittedStaffTransitions(role: Role, status: TicketStatus, assigned: boolean): TicketStatus[] {
  if (role === 'CUSTOMER') return []
  if (mayManage(role) && status === 'RESOLVED') return ['CLOSED', 'RE_OPENED']
  if (mayManage(role) && status === 'CLOSED') return ['RE_OPENED']
  if (!assigned) return []
  if (status === 'ASSIGNED' || status === 'RE_OPENED') return ['IN_PROGRESS', 'RESOLVED']
  return status === 'IN_PROGRESS' ? ['RESOLVED'] : []
}
