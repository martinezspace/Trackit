import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import type { Account, NewAccount } from '@/api/accounts'
import type { BankAccount, BankTransaction, StatementImport, StatementIssue } from '@/api/banking'
import type { Instrument, InstrumentPosition, Transaction } from '@/api/instruments'
import type { Import, ImportIssue } from '@/api/imports'
import type { AccountTransaction } from '@/api/transactions'
import type { Holding, Performance, Portfolio, PortfolioAccount } from '@/api/portfolio'

const api = `${window.location.origin}/api/investments/api`
const bankingApi = `${window.location.origin}/api/banking/api`

/** Stands in for the backend. Tests put their data here, and it's emptied after each one. */
export const backend = {
  accounts: [] as Account[],
  imports: [] as Import[],
  issues: [] as ImportIssue[],
  /** The numbers of each account. One that isn't here is empty. */
  portfolio: [] as PortfolioAccount[],
  /** Which accounts and dates the page asked for, the newest last */
  portfolioRequests: [] as { accountIds: string[]; from: string | null; to: string | null; kind: string | null }[],
  /** Changes to the numbers of the chosen accounts together, which add up the values of each */
  together: {} as Partial<Portfolio>,
  uploads: [] as { accountId: string | null; format: string | null }[],
  instruments: [] as Instrument[],
  positions: [] as InstrumentPosition[],
  transactions: [] as AccountTransaction[],
  merges: [] as { from: string; into: string }[],
  bankAccounts: [] as BankAccount[],
  bankTransactions: [] as BankTransaction[],
  /** The balance at the end of each day of each account, oldest first */
  dailyBalances: {} as Record<string, { date: string; balance: string }[]>,
  /** What the next statement import answers. Without one it's refused, as bank-account-service refuses an empty file. */
  statementResult: undefined as StatementImport | undefined,
  statementIssues: [] as StatementIssue[],
  /** The format of each statement sent. jsdom loses the file's name on the way, so it isn't kept. */
  statementUploads: [] as (string | null)[],
}

export const resetBackend = () => {
  backend.accounts = []
  backend.imports = []
  backend.issues = []
  backend.portfolio = []
  backend.portfolioRequests = []
  backend.together = {}
  backend.uploads = []
  backend.instruments = []
  backend.positions = []
  backend.transactions = []
  backend.merges = []
  backend.bankAccounts = []
  backend.bankTransactions = []
  backend.dailyBalances = {}
  backend.statementResult = undefined
  backend.statementIssues = []
  backend.statementUploads = []
}

export const bankAccount = (changes: Partial<BankAccount> = {}): BankAccount => {
  return {
    id: 'bank-1',
    connectionId: null,
    userId: 'user-1',
    externalAccountId: null,
    iban: 'PL11109010140000071219812874',
    displayName: 'Erste PLN ··2874',
    name: 'Erste PLN ··2874',
    currency: 'PLN',
    accountType: 'CURRENT',
    currentBalance: '1150.00',
    availableBalance: null,
    balanceUpdatedAt: '2026-02-05T00:00:00',
    active: true,
    createdAt: '2026-03-10T10:00:00',
    updatedAt: '2026-03-10T10:00:00',
    ...changes,
  }
}

export const bankTransaction = (changes: Partial<BankTransaction> = {}): BankTransaction => {
  return {
    id: 'bt-1',
    accountId: 'bank-1',
    userId: 'user-1',
    externalId: 'file:1',
    amount: '50.00',
    direction: 'OUTBOUND',
    currency: 'PLN',
    bookingDate: '2026-02-04',
    valueDate: '2026-02-02',
    description: 'DOP. VISA PŁATNOŚĆ KARTĄ',
    merchantName: null,
    counterpartyAccount: null,
    balanceAfter: '950.00',
    categoryId: null,
    categoryName: null,
    categorizationStatus: 'UNCATEGORIZED',
    manual: false,
    notes: null,
    createdAt: '2026-03-10T10:00:00',
    updatedAt: '2026-03-10T10:00:00',
    ...changes,
  }
}

export const statementImport = (changes: Partial<StatementImport> = {}): StatementImport => {
  return {
    id: 'statement-1',
    accountId: 'bank-1',
    accountName: 'Erste PLN ··2874',
    format: 'ERSTE_CSV',
    filename: 'historia.csv',
    status: 'COMPLETED',
    newCount: 3,
    duplicateCount: 0,
    failedCount: 0,
    mismatchCount: 0,
    failureReason: null,
    createdAt: '2026-03-10T10:00:00Z',
    ...changes,
  }
}

export const account = (changes: Partial<Account> = {}): Account => {
  return {
    id: 'a1',
    accountType: 'BROKERAGE',
    brokerName: 'XTB',
    displayName: 'My XTB',
    accountNumber: null,
    currency: 'PLN',
    closedOn: null,
    active: true,
    notes: null,
    createdAt: '2026-01-01T10:00:00Z',
    ...changes,
  }
}

export const finishedImport = (changes: Partial<Import> = {}): Import => {
  return {
    id: 'i1',
    accountId: 'a1',
    brokerFormat: 'XTB_STANDARD',
    filename: 'xtb.xlsx',
    status: 'COMPLETED',
    newCount: 12,
    duplicateCount: 3,
    skippedCount: 0,
    failedCount: 0,
    unknownCount: 0,
    mismatchCount: null,
    savedSoFar: null,
    failureReason: null,
    finishedAt: '2026-01-02T10:00:05Z',
    createdAt: '2026-01-02T10:00:00Z',
    ...changes,
  }
}

export const importIssue = (changes: Partial<ImportIssue> = {}): ImportIssue => {
  return { rowNumber: 2, kind: 'SKIPPED', reason: 'A reason', instrumentId: null, instrumentName: null, ...changes }
}

/**
 * Returns with and without dividends are the same unless a test gives the one without, and returns on money put in
 * the same as time-weighted ones unless a test gives them.
 */
export const performance = (changes: Partial<Performance> = {}): Performance => {
  const returnPct = changes.returnPct === undefined ? '5.40' : changes.returnPct
  const priceReturnPct = changes.priceReturnPct === undefined ? returnPct : changes.priceReturnPct
  const putInReturnPct = changes.putInReturnPct === undefined ? returnPct : changes.putInReturnPct
  return {
    value: '1000.00',
    putIn: '100.00',
    earned: '50.00',
    returnPct,
    priceReturnPct,
    putInReturnPct,
    pricePutInReturnPct: changes.putInReturnPct === undefined ? priceReturnPct : putInReturnPct,
    investedDays: 200,
    dividends: '7.00',
    taxes: '1.50',
    ...changes,
  }
}

export const holding = (changes: Partial<Holding> = {}): Holding => {
  return {
    instrumentId: 'n1',
    name: 'Some Company',
    ticker: 'SOME',
    quantity: '12.5',
    performance: performance(),
    price: '80.00',
    priceCurrency: 'PLN',
    priceDate: '2026-03-05',
    priceSource: 'MARKET',
    averagePrice: '60.00',
    trend: ['900.00', '1000.00'],
    ...changes,
  }
}

export const portfolioAccount = (changes: Partial<PortfolioAccount> = {}): PortfolioAccount => {
  return {
    accountId: 'a1',
    performance: performance(),
    paidInThisYear: '0.00',
    cash: '0.00',
    importing: false,
    missingOlderTransactions: false,
    trend: ['900.00', '1000.00'],
    holdings: [holding()],
    ...changes,
  }
}

export const instrument = (changes: Partial<Instrument> = {}): Instrument => {
  return {
    id: 'n1',
    name: 'Some Company',
    ticker: 'SOME',
    isin: null,
    type: 'STOCK',
    country: 'PL',
    logoUrl: null,
    confirmed: true,
    possibleDuplicates: [],
    merged: [],
    ...changes,
  }
}

export const transaction = (changes: Partial<Transaction> = {}): Transaction => {
  return {
    id: 't1',
    accountId: 'a1',
    type: 'BUY',
    date: '2026-03-02',
    quantity: '10',
    price: '50',
    priceCurrency: 'PLN',
    amount: '501.00',
    currency: 'PLN',
    amountPln: '501.00',
    exchangeRate: null,
    fee: '1.00',
    tax: null,
    taxCurrency: null,
    priceChangePct: '60.00',
    importId: 'i1',
    saleProfit: null,
    ...changes,
  }
}

export const accountTransaction = (changes: Partial<AccountTransaction> = {}): AccountTransaction => {
  const { id, accountId, type, date, quantity, price, priceCurrency, amount, currency, amountPln } = transaction()
  return {
    ...{ id, accountId, type, date, quantity, price, priceCurrency, amount, currency, amountPln },
    instrumentId: 'n1',
    instrumentName: 'Some Company',
    ticker: 'SOME',
    ...changes,
  }
}

type PositionChanges = Partial<Omit<InstrumentPosition, 'position'>> & {
  position?: Partial<InstrumentPosition['position']>
}

export const instrumentPosition = ({ position, ...changes }: PositionChanges = {}): InstrumentPosition => {
  return {
    instrumentId: 'n1',
    name: 'Some Company',
    ticker: 'SOME',
    type: 'STOCK',
    confirmed: true,
    importing: false,
    heldByAccountIds: ['a1'],
    price: '80',
    priceCurrency: 'PLN',
    priceDate: '2026-03-05',
    priceSource: 'MARKET',
    priceChangePct: '60.00',
    days: [],
    performance: performance(),
    position: {
      quantity: '10',
      value: '800.00',
      cost: '501.00',
      profit: '299.00',
      profitPct: '59.68',
      realisedProfit: '0.00',
      dividends: '0.00',
      realised: '0.00',
      totalProfit: '299.00',
      taxThisYear: '0.00',
      taxIfSold: '56.81',
      averagePrice: '50',
      price: '80',
      sharePct: '12.50',
      soldWithoutPurchase: '0',
      ...position,
    },
    transactions: [transaction()],
    ...changes,
  }
}

const addUp = (accounts: PortfolioAccount[]) => {
  const values = accounts.map((each) => each.performance.value)
  return values.includes(null) ? null : values.reduce((sum, value) => sum + Number(value), 0).toFixed(2)
}

const portfolio = (accountIds: string[]): Portfolio => {
  const accounts = backend.accounts
    .filter(({ id }) => accountIds.length === 0 || accountIds.includes(id))
    .map(
      ({ id }) =>
        backend.portfolio.find(({ accountId }) => accountId === id) ??
        portfolioAccount({ accountId: id, performance: performance({ value: '0.00' }), trend: [], holdings: [] }),
    )
  return {
    currency: 'PLN',
    from: '2025-12-31',
    to: '2026-03-05',
    performance: performance({ value: addUp(accounts) }),
    taxToPay: '120.00',
    days: [],
    accounts,
    kinds: [],
    cash: '0.00',
    ...backend.together,
  }
}

const changeAccount = (id: unknown, changes: Partial<Account>) => {
  const found = backend.accounts.find((each) => each.id === id)
  if (!found) return HttpResponse.json({ error: 'Account not found' }, { status: 404 })
  Object.assign(found, changes)
  return HttpResponse.json(found)
}

const find = (id: unknown) => backend.imports.find((each) => each.id === id)
const missing = () => HttpResponse.json({ error: 'Import Batch Not Found' }, { status: 404 })

export const server = setupServer(
  http.get(`${api}/investment-accounts`, () => HttpResponse.json(backend.accounts)),
  http.post(`${api}/investment-accounts`, async ({ request }) => {
    const { displayName, ...rest } = (await request.json()) as NewAccount
    const created = account({ ...(rest as Partial<Account>), id: 'a9', displayName: displayName ?? '' })
    backend.accounts.push(created)
    return HttpResponse.json(created, { status: 201 })
  }),
  http.patch(`${api}/investment-accounts/:id`, async ({ params, request }) => {
    const { displayName } = (await request.json()) as { displayName: string }
    return changeAccount(params.id, { displayName })
  }),
  http.post(`${api}/investment-accounts/:id/close`, ({ params }) =>
    changeAccount(params.id, { active: false, closedOn: '2026-03-05' }),
  ),
  http.delete(`${api}/investment-accounts/:id`, ({ params }) => {
    if (!backend.accounts.some(({ id }) => id === params.id)) return HttpResponse.json({ error: 'Account not found' }, { status: 404 })
    backend.accounts = backend.accounts.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.post(`${api}/investment-accounts/:id/reopen`, ({ params }) =>
    changeAccount(params.id, { active: true, closedOn: null }),
  ),
  http.get(`${api}/portfolio`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const accountIds = query.getAll('accountIds').flatMap((ids) => ids.split(','))
    backend.portfolioRequests.push({ accountIds, from: query.get('from'), to: query.get('to'), kind: query.get('kind') })
    return HttpResponse.json(portfolio(accountIds))
  }),
  http.get(`${api}/portfolio/instruments/:id`, ({ params, request }) => {
    const found = backend.positions.find(({ instrumentId }) => instrumentId === params.id)
    if (!found) return HttpResponse.json({ error: 'Instrument Not Found' }, { status: 404 })
    const accountIds = new URL(request.url).searchParams.getAll('accountIds').flatMap((ids) => ids.split(','))
    const transactions = found.transactions.filter(
      ({ accountId }) => accountIds.length === 0 || accountIds.includes(accountId),
    )
    return HttpResponse.json({ ...found, transactions })
  }),
  http.get(`${api}/portfolio/transactions`, ({ request }) => {
    const accountIds = new URL(request.url).searchParams.getAll('accountIds').flatMap((ids) => ids.split(','))
    return HttpResponse.json(
      backend.transactions.filter(({ accountId }) => accountIds.length === 0 || accountIds.includes(accountId)),
    )
  }),
  http.get(`${api}/user-instruments`, () => HttpResponse.json(backend.instruments)),
  http.put(`${api}/user-instruments/:id`, async ({ params, request }) => {
    const found = backend.instruments.find(({ id }) => id === params.id)!
    Object.assign(found, { country: null }, await request.json(), { confirmed: true })
    return HttpResponse.json(found)
  }),
  http.post(`${api}/user-instruments/:id/merge`, async ({ params, request }) => {
    const { intoInstrumentId } = (await request.json()) as { intoInstrumentId: string }
    const from = String(params.id)
    backend.merges.push({ from, into: intoInstrumentId })
    const { name, ticker, isin } = backend.instruments.find(({ id }) => id === from)!
    backend.instruments = backend.instruments
      .filter(({ id }) => id !== from)
      .map((each) => ({
        ...each,
        possibleDuplicates: each.possibleDuplicates.filter(({ id }) => id !== from),
        merged: each.id === intoInstrumentId ? [{ id: from, name, ticker, isin }] : each.merged,
      }))
    return new HttpResponse(null, { status: 204 })
  }),
  http.delete(`${api}/user-instruments/:id/merge`, ({ params }) => {
    backend.merges = backend.merges.filter(({ from }) => from !== params.id)
    for (const each of backend.instruments) each.merged = each.merged.filter(({ id }) => id !== params.id)
    return new HttpResponse(null, { status: 204 })
  }),
  http.post(`${api}/import`, ({ request }) => {
    const query = new URL(request.url).searchParams
    backend.uploads.push({ accountId: query.get('accountId'), format: query.get('brokerFormat') })
    const started = finishedImport({ accountId: query.get('accountId') ?? '' })
    backend.imports.push(started)
    return HttpResponse.json({ ...started, status: 'PENDING', newCount: null }, { status: 202 })
  }),
  http.get(`${api}/import-batches`, () => HttpResponse.json(backend.imports)),
  http.get(`${api}/import-batches/:id`, ({ params }) => {
    const found = find(params.id)
    return found ? HttpResponse.json(found) : missing()
  }),
  http.get(`${api}/import-batches/:id/issues`, () => HttpResponse.json(backend.issues)),
  http.patch(`${api}/import-batches/:id/cancel`, ({ params }) => {
    const found = find(params.id)
    if (!found) return missing()
    found.status = 'CANCELLED'
    return HttpResponse.json(found)
  }),
  http.get(`${bankingApi}/bank-accounts`, () => HttpResponse.json(backend.bankAccounts)),
  http.get(`${bankingApi}/bank-accounts/:id/daily-balances`, ({ params }) =>
    HttpResponse.json(
      (backend.dailyBalances[String(params.id)] ?? []).map((day) => ({ ...day, currency: 'PLN' })),
    ),
  ),
  http.get(`${bankingApi}/transactions`, ({ request }) => {
    const query = new URL(request.url).searchParams
    const page = Number(query.get('page') ?? 0)
    const size = Number(query.get('size') ?? 50)
    const all = backend.bankTransactions.filter(({ accountId }) => accountId === query.get('accountId'))
    const content = all.slice(page * size, (page + 1) * size)
    const totalPages = Math.ceil(all.length / size)
    return HttpResponse.json({
      content,
      page,
      size,
      totalElements: all.length,
      totalPages,
      last: page + 1 >= totalPages,
    })
  }),
  http.post(`${bankingApi}/bank-imports`, ({ request }) => {
    backend.statementUploads.push(new URL(request.url).searchParams.get('format'))
    return backend.statementResult
      ? HttpResponse.json(backend.statementResult)
      : HttpResponse.json({ status: 400, title: 'Bad Request', detail: 'The file is empty' }, { status: 400 })
  }),
  http.get(`${bankingApi}/bank-imports/:id/issues`, () => HttpResponse.json(backend.statementIssues)),
)

export { api }
