export type Role = 'CUSTOMER' | 'AGENT' | 'MANAGER' | 'SUPER_ADMIN'
export type AccountKind = 'customer' | 'staff'

export interface ApiIssue {
  message: string
  time: string | null
  statusCode: number
  field: string | null
}

export interface ApiEnvelope<T> {
  data: T | null
  errors: ApiIssue[] | null
}

export interface Page<T> {
  data: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  last: boolean
}

export interface LoginRequest {
  username: string
  password: string
}

export interface RegistrationRequest extends LoginRequest {
  code: string
}

export interface CustomerRegistrationRequest extends RegistrationRequest {
  firstName: string
  lastName: string
  phoneNumber: string
}

export interface SessionTokens {
  accessToken: string
  refreshToken: string
  role: Role
}

export interface MessageResponse { message: string }

export type TicketStatus = 'OPEN' | 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED' | 'RE_OPENED'
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH'
export type TicketCategory = 'GENERAL' | 'ACCOUNT' | 'BILLING' | 'TECHNICAL' | 'OTHER'

export interface CustomerTicketSummary {
  ticketNumber: string
  subject: string
  description: string
  ticketStatus: TicketStatus
  priority: Priority
  category: TicketCategory
  createdAt: string | null
  updatedAt: string | null
}
