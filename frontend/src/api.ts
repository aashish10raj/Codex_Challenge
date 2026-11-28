import createClient from 'openapi-fetch'
import type { components, operations, paths } from './api-schema'

export type Schema = components['schemas']
export type AuditQuery = NonNullable<operations['listAudit']['parameters']['query']>
export type OverrideReason = operations['markFalsePositive']['requestBody']['content']['application/json']['reason']

export class ApiError extends Error {
  constructor(readonly status: number, readonly requestId?: string) {
    super({
      400: 'Check the supplied fields and try again.',
      401: 'Sign in with valid demo credentials.',
      403: 'This action is unavailable for your role or server configuration.',
      404: 'The selected decision is unavailable.',
      409: 'This decision already has a false-positive annotation.',
      413: 'The message exceeds the size limit.',
      429: 'Too many requests. Try again shortly.',
    }[status] || 'BankGuard could not complete the request. Try again.')
  }
}

function unwrap<T>(result: { data?: T; error?: Schema['Error']; response: Response }): T {
  if (result.data !== undefined) return result.data
  throw new ApiError(result.response.status, result.error?.requestId)
}

export function createApi(token?: string) {
  const client = createClient<paths>({
    baseUrl: new URL(import.meta.env.VITE_API_URL ?? '/api', window.location.origin).href,
    headers: token ? { Authorization: 'Bearer ' + token } : undefined,
  })
  return {
    login: async (body: Schema['Credentials']) => unwrap(await client.POST('/auth/login', { body })),
    chat: async (body: Schema['ChatRequest']) => unwrap(await client.POST('/v1/chat/proxy', { body })),
    audit: async (query: AuditQuery, signal?: AbortSignal) =>
      unwrap(await client.GET('/v1/audit', { params: { query }, signal })),
    override: async (eventId: string, reason: OverrideReason) => unwrap(await client.POST(
      '/v1/audit/{eventId}/override', { params: { path: { eventId } }, body: { reason } },
    )),
    stats: async (signal?: AbortSignal) => unwrap(await client.GET('/v1/stats/dashboard', { signal })),
    integrity: async (signal?: AbortSignal) => unwrap(await client.GET('/v1/audit/verify', { signal })),
  }
}

export type Api = ReturnType<typeof createApi>
export function errorText(error: unknown) {
  return error instanceof ApiError ? error.message : 'Unable to reach BankGuard. Check your connection and retry.'
}
