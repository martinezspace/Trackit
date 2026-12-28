/** A request the demo doesn't do, answered as a service would */
export class Refused extends Error {
  readonly status: number

  constructor(status: number, reason: string) {
    super(reason)
    this.status = status
  }
}

export const notInDemo = () => new Refused(403, "The demo can't do this. It works once you have an account.")

export const missing = (what: string) => new Refused(404, `${what} not found`)

export type Asked = {
  /** The parts of the address, such as the id */
  path: string[]
  query: URLSearchParams
  body: Record<string, unknown>
}

/** What answers an address, such as "GET /bank-accounts/*". Nothing given back is an empty answer. */
export type Answers = Record<string, (asked: Asked) => unknown>

export const idsIn = (query: URLSearchParams) => query.getAll('accountIds').flatMap((ids) => ids.split(',')).filter(Boolean)
