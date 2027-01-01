import type { Account } from '@/api/accounts'
import { idsIn, missing, notInDemo, Refused, type Answers } from './answers'
import { assetAnswers } from './assets'
import { bankingOf } from './banking'
import { budgetOf } from './budget'
import { days, lastDay } from './days'
import { goalAnswers } from './goals'
import { investmentsOf } from './investing'
import { kasiaLife, kasiaPlans, yourLife, yourLimits, yourPlans } from './lives'
import { instruments, pricesOf } from './market'
import { peopleAround } from './people'

// The whole backend of the demo. It lives in this tab only, so every visit starts from the beginning.
const investments = investmentsOf(yourPlans)
const banking = bankingOf(yourLife)

const datesIn = (query: URLSearchParams) => ({ from: query.get('from'), to: query.get('to') })

const account = (id: string | undefined): Account => {
  const found = investments.accounts.find((each) => each.id === id)
  if (!found) throw missing('Account')
  return found
}

const services: Record<string, Answers> = {
  investments: {
    'GET /investment-accounts': () => investments.accounts,
    'PATCH /investment-accounts/*': ({ path: [id], body }) => Object.assign(account(id), { displayName: String(body.displayName) }),
    'POST /investment-accounts/*/close': ({ path: [id] }) => Object.assign(account(id), { active: false, closedOn: days[lastDay]! }),
    'POST /investment-accounts/*/reopen': ({ path: [id] }) => Object.assign(account(id), { active: true, closedOn: null }),
    'GET /portfolio': ({ query }) => investments.portfolio(idsIn(query), datesIn(query), query.get('kind'), query.get('currency')),
    'GET /portfolio/transactions': ({ query }) => investments.transactions(idsIn(query), datesIn(query), query.get('currency')),
    'GET /portfolio/income': ({ query }) =>
      investments.income(idsIn(query), Number(query.get('year') ?? days[lastDay]!.slice(0, 4)), query.get('currency')),
    'GET /portfolio/instruments/*': ({ path: [id], query }) => {
      if (!instruments.some((each) => each.id === id)) throw missing('Instrument')
      return investments.position(id!, idsIn(query), datesIn(query), query.get('currency'))
    },
    'GET /instruments/*/prices': ({ path: [id] }) => {
      if (!instruments.some((each) => each.id === id)) throw missing('Instrument')
      return pricesOf(id!)
    },
    'GET /user-instruments': () => instruments,
    'GET /import-batches': () => [],
    ...assetAnswers,
  },
  banking: {
    ...banking.answers,
    ...budgetOf(banking.transactions, { period: 'MONTH', startDay: 1, limits: yourLimits }),
    ...goalAnswers(),
  },
  social: peopleAround({ investments, banking }, { investments: investmentsOf(kasiaPlans), banking: bankingOf(kasiaLife) }),
}

const partsOf = (path: string) => path.split('/').filter(Boolean)

/** What answers an address, with the parts it has in place of the stars. An exact address wins over one with a star. */
const find = (answers: Answers, method: string, path: string[]) => {
  const fitting = Object.keys(answers).flatMap((key) => {
    const [itsMethod, address] = key.split(' ')
    const parts = partsOf(address!)
    const fits = itsMethod === method && parts.length === path.length && parts.every((part, index) => part === '*' || part === path[index])
    return fits ? [{ key, stars: path.filter((_, index) => parts[index] === '*') }] : []
  })
  return fitting.toSorted((a, b) => a.stars.length - b.stars.length)[0]
}

const respond = (status: number, body?: unknown) =>
  new Response(body === undefined ? null : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

/** Answers a request as the services would. Whatever isn't here changes nothing and says that it's only a demo. */
export const answer = async (request: Request): Promise<Response> => {
  const { pathname, searchParams } = new URL(request.url)
  // As in /api/banking/api/transactions
  const [, service, , ...path] = partsOf(pathname)
  const answers = services[service ?? ''] ?? {}
  const found = find(answers, request.method, path)
  try {
    if (!found) throw notInDemo()
    const isJson = request.headers.get('Content-Type')?.includes('json')
    const body = isJson ? ((await request.json()) as Record<string, unknown>) : {}
    const result = answers[found.key]!({ path: found.stars, query: searchParams, body })
    return result === undefined ? respond(204) : respond(200, result)
  } catch (error) {
    if (!(error instanceof Refused)) throw error
    return respond(error.status, { detail: error.message })
  }
}
