import axios from 'axios'
import type { ApiEnvelope, ApiIssue } from '@/types/api'

export class ApiError extends Error {
  constructor(message: string, readonly status?: number, readonly issues: ApiIssue[] = []) {
    super(message)
    this.name = 'ApiError'
  }
}

export function asApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error
  if (!axios.isAxiosError<ApiEnvelope<unknown>>(error)) return new ApiError('Something went wrong. Please try again.')
  const status = error.response?.status
  if (!status) return new ApiError('Could not reach Frontline. Check your connection and try again.')

  const issues = Array.isArray(error.response?.data?.errors) ? error.response.data.errors : []
  if (status >= 500) return new ApiError('Frontline is temporarily unavailable. Please try again.', status)
  const fallback = status === 401 ? 'Your session has ended. Sign in again.'
    : status === 403 ? 'You do not have permission to perform this action.'
      : 'The request could not be completed.'
  return new ApiError(issues.find((issue) => !issue.field)?.message || fallback, status, issues)
}

export function unwrap<T>(envelope: ApiEnvelope<T>): T {
  if (envelope.data === null || envelope.data === undefined) {
    throw new ApiError('Frontline returned an incomplete response.')
  }
  return envelope.data
}
