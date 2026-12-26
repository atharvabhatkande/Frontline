import { describe, expect, it } from 'vitest'
import { invitationRoles, permittedStaffTransitions } from '@/features/staff/staff-permissions'

describe('staff action visibility', () => {
  it('matches invitation roles for agents, managers and super admins', () => {
    expect(invitationRoles('CUSTOMER')).toEqual([])
    expect(invitationRoles('AGENT')).toEqual(['CUSTOMER'])
    expect(invitationRoles('MANAGER')).toEqual(['CUSTOMER', 'AGENT'])
    expect(invitationRoles('SUPER_ADMIN')).toEqual(['CUSTOMER', 'AGENT', 'MANAGER'])
  })

  it('allows agents to progress a current assignment without access to administrative status actions', () => {
    expect(permittedStaffTransitions('AGENT', 'ASSIGNED', true)).toEqual(['IN_PROGRESS', 'RESOLVED'])
    expect(permittedStaffTransitions('AGENT', 'IN_PROGRESS', true)).toEqual(['RESOLVED'])
    expect(permittedStaffTransitions('AGENT', 'IN_PROGRESS', false)).toEqual([])
    expect(permittedStaffTransitions('AGENT', 'RESOLVED', true)).toEqual([])
  })

  it('offers manager closure and reopening, and requires an assignee before starting work', () => {
    expect(permittedStaffTransitions('MANAGER', 'RESOLVED', true)).toEqual(['CLOSED', 'RE_OPENED'])
    expect(permittedStaffTransitions('SUPER_ADMIN', 'CLOSED', true)).toEqual(['RE_OPENED'])
    expect(permittedStaffTransitions('MANAGER', 'RE_OPENED', false)).toEqual([])
  })
})
