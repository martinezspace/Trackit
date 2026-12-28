import createClient from 'openapi-fetch'
import type { paths as BankingPaths } from './banking.schema'
import type { paths as InvestmentPaths } from './investments.schema'
import type { paths as SocialPaths } from './social.schema'
import { accessToken, forgetLogin, usesLogin } from '@/lib/login'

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
    if (typeof body !== 'object' || body === null) return undefined
    // investment-service gives { error }, bank-account-service and social-service a ProblemDetail with its reason in detail
    if ('error' in body && typeof body.error === 'string') return body.error
    if ('detail' in body && typeof body.detail === 'string') return body.detail
  } catch {
    // Not JSON, for example when the service isn't running
  }
  return undefined
}

type Answer = (request: Request) => Promise<Response>

let send: Answer = (request) => globalThis.fetch(request)

/** Answers every request in the browser instead of sending it. Only the demo does this. */
export const answerWith = (answer: Answer) => {
  send = answer
}

// The service's own addresses start with /api too. That second one goes away when the gateway gives each service a prefix.
export const investmentsApi = createClient<InvestmentPaths>({
  baseUrl: `${window.location.origin}/api/investments`,
  fetch: (request) => send(request),
})

export const bankingApi = createClient<BankingPaths>({
  baseUrl: `${window.location.origin}/api/banking`,
  fetch: (request) => send(request),
})

export const socialApi = createClient<SocialPaths>({
  baseUrl: `${window.location.origin}/api/social`,
  fetch: (request) => send(request),
})

for (const api of [investmentsApi, bankingApi, socialApi]) {
  api.use({
    async onRequest({ request }) {
      const token = usesLogin() ? await accessToken() : undefined
      if (token) request.headers.set('Authorization', `Bearer ${token}`)
      return request
    },
    async onResponse({ response }) {
      if (response.status === 401 && usesLogin()) await forgetLogin()
      if (!response.ok) throw new ApiError(response.status, await reasonFrom(response))
    },
  })
}
