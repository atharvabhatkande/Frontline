import { Bot, ClipboardList, Headset, House, Inbox, MailPlus, Ticket, UsersRound } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import type { Role } from '@/types/api'

interface PortalItem {
  path: string
  label: string
  description: string
  icon: LucideIcon
}

interface Portal {
  base: string
  label: string
  title: string
  description: string
  items: PortalItem[]
}

const assigned: PortalItem = { path: 'assignments', label: 'My assignments', description: 'Review tickets currently assigned to you.', icon: ClipboardList }
const copilot: PortalItem = { path: 'copilot', label: 'Copilot', description: 'Look up authorized ticket history.', icon: Bot }
const invitations: PortalItem = { path: 'invitations', label: 'Invitations', description: 'Invite people to the roles you can manage.', icon: MailPlus }
const queue: PortalItem = { path: 'queue', label: 'Ticket queue', description: 'Review incoming tickets and manage assignments.', icon: Inbox }
const agents: PortalItem = { path: 'agents', label: 'Agents', description: 'Find active agents and see current assignments.', icon: UsersRound }
const staff: PortalItem = { path: 'staff', label: 'Staff accounts', description: 'Review staff roles and account status.', icon: UsersRound }

export const portals: Record<Role, Portal> = {
  CUSTOMER: {
    base: '/customer', label: 'Customer portal', title: 'Your support workspace',
    description: 'Open a request or follow up on an existing ticket.',
    items: [{ path: 'tickets', label: 'My tickets', description: 'Track your requests, replies, and resolutions.', icon: Ticket },
      { path: 'tickets/new', label: 'New ticket', description: 'Send a new request to the support team.', icon: Headset }],
  },
  AGENT: {
    base: '/agent', label: 'Agent workspace', title: 'Your agent workspace',
    description: 'Find your assigned tickets and support tools.',
    items: [assigned, copilot, invitations],
  },
  MANAGER: {
    base: '/manager', label: 'Manager workspace', title: 'Manage your support desk',
    description: 'Find the ticket queue, active agents, and team invitations.',
    items: [queue, agents, invitations, copilot],
  },
  SUPER_ADMIN: {
    base: '/admin', label: 'Admin workspace', title: 'Admin workspace',
    description: 'Access the support desk and manage role-based invitations.',
    items: [queue, agents, staff, invitations, copilot],
  },
}

export const overview: PortalItem = { path: '', label: 'Overview', description: 'Workspace overview', icon: House }

export const roleLabels: Record<Role, string> = {
  CUSTOMER: 'Customer', AGENT: 'Agent', MANAGER: 'Manager', SUPER_ADMIN: 'Super administrator',
}
