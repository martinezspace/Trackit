import createClient from 'openapi-fetch'
import type { paths as InvestmentPaths } from './investments.schema'

/** A request that the backend refused or couldn't answer. */
export class ApiError extends Error {
  readonly status: number
  /** Why, as one English sentence. Missing when the backend gave no reason. */
  readonly reason?: string

  constructor(status: number, reason?: string) {
    super(reason ?? `The backend answered ${status}`)
    this.status = status
    this.reason = reason
  }
}

const reasonFrom = async (response: Response): Promise<string | undefined> => {
  try {
    const body: unknown = await response.json()
    if (typeof body === 'object' && body !== null && 'error' in body && typeof body.error === 'string') {
      return body.error
    }
  } catch {
    // Not JSON, for example when the service isn't running
  }
  return undefined
}

// The service's own addresses start with /api too. That second one goes away when the gateway gives each service a prefix.
export const investmentsApi = createClient<InvestmentPaths>({
  baseUrl: `${window.location.origin}/api/investments`,
  fetch: (request) => globalThis.fetch(request),
})

investmentsApi.use({
  async onResponse({ response }) {
    if (!response.ok) throw new ApiError(response.status, await reasonFrom(response))
  },
})
