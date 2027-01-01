import type { BankAccount, BankBalances, BankSummary, BankTransaction, Category, RecurringPayment, RecurringPayments } from '@/api/banking'
import { idsIn, missing, notInDemo, type Answers } from './answers'
import { addDays, days, everyMonthOn, isWeekend, lastDay, placeOf, randomFrom } from './days'
import { converter, pln, round, sum } from './money'
import { rulesOf, type RulePlan } from './rules'

type Kind = BankTransaction['kind']

const categoryTypes: [string, string, string][] = [
  ['GROCERIES', 'Groceries', 'DEBIT'], ['EATING_OUT', 'Eating out', 'DEBIT'], ['TRANSPORT', 'Transport', 'DEBIT'],
  ['HOUSING', 'Housing', 'DEBIT'], ['BILLS', 'Bills', 'DEBIT'], ['SHOPPING', 'Shopping', 'DEBIT'], ['HEALTH', 'Health', 'DEBIT'],
  ['ENTERTAINMENT', 'Entertainment', 'DEBIT'], ['SUBSCRIPTIONS', 'Subscriptions', 'DEBIT'], ['TRAVEL', 'Travel', 'DEBIT'],
  ['CASH', 'Cash', 'DEBIT'], ['FEES', 'Bank fees', 'DEBIT'], ['TAXES', 'Taxes', 'DEBIT'], ['OTHER_SPENDING', 'Other spending', 'DEBIT'],
  ['FAMILY_FRIENDS', 'Family and friends', 'BOTH'], ['SALARY', 'Salary', 'CREDIT'], ['REFUNDS', 'Refunds', 'CREDIT'],
  ['INTEREST', 'Interest', 'CREDIT'], ['OTHER_INCOME', 'Other income', 'CREDIT'], ['INVESTING', 'Investing', 'BOTH'],
  ['OWN_TRANSFER', 'Own transfer', 'BOTH'],
]

const createdAt = `${days[0]!}T10:00:00`

const category = (id: string, name: string, type: string, code: string | null, order: number): Category => ({
  id, userId: code ? null : 'demo', name, code, icon: null, color: null, type, parentId: null, system: code !== null, sortOrder: order, createdAt, children: [],
})

/** The same rule as the backend's CategoryKind */
const kindOf = (found: Category | undefined, direction: string): Kind => {
  if (found?.code === 'OWN_TRANSFER') return 'TRANSFER'
  if (found?.code === 'INVESTING') return 'INVESTING'
  if (found?.code === 'FAMILY_FRIENDS' || found?.type === 'DEBIT') return 'SPENDING'
  return direction === 'INBOUND' ? 'INCOME' : 'SPENDING'
}

/** Something paid on the same day of every month */
type Regular = {
  payee: string
  code: string
  dayOfMonth: number
  amount: number
  /** What it was until this many days ago */
  before?: { amount: number; ago: number }
  /** How much a bill changes from month to month, as a share of it */
  varies?: number
  /** Months between payments */
  every?: number
  /** Paid for the last time this many days ago */
  endedAgo?: number
  income?: boolean
}

/** Something paid now and then */
type Habit = { payees: string[]; code: string | null; perMonth: number; from: number; to: number; weekends?: boolean }

type Once = { ago: number; payee: string; code: string | null; amount: number; income?: boolean; paysBack?: number; note?: string }

export type Life = {
  seed: number
  accounts: { id: string; name: string; number: string; type: string; start: number }[]
  regulars: Regular[]
  habits: Habit[]
  once: Once[]
  /** Moved to the second account on the 12th of every month */
  saved?: number
  /** Categories of their own, for spending. What's paid names one by its id. */
  own?: { id: string; name: string }[]
  rules?: RulePlan[]
}

const matches = (transaction: BankTransaction, query: URLSearchParams) => {
  const ids = idsIn(query)
  const [from, to, direction, categoryId] = ['from', 'to', 'direction', 'categoryId'].map((name) => query.get(name))
  const kinds = query.getAll('kind').flatMap((each) => each.split(','))
  const search = query.get('search')?.toLowerCase()
  return (
    (!ids.length || ids.includes(transaction.accountId)) &&
    (!from || transaction.bookingDate >= from) &&
    (!to || transaction.bookingDate <= to) &&
    (kinds.length === 0 || (kinds.includes(transaction.kind) && !transaction.repays)) &&
    (!direction || transaction.direction === direction) &&
    (!categoryId || transaction.categoryId === categoryId) &&
    (query.get('uncategorised') !== 'true' || (!transaction.categoryId && !transaction.repays)) &&
    (!search || `${transaction.payee ?? ''} ${transaction.description ?? ''}`.toLowerCase().includes(search) || isAmount(transaction.amount, search))
  )
}

/** "114,80", or "114" with any grosze */
const isAmount = (amount: string, search: string) => {
  const typed = search.replace(/[\s+−-]/g, '').replace(',', '.')
  return /^\d+(\.\d{1,2})?$/.test(typed) && (typed.includes('.') ? amount.startsWith(typed) : amount.split('.')[0] === typed)
}

const newestFirst = (transactions: BankTransaction[]) => transactions.toSorted((a, b) => b.bookingDate.localeCompare(a.bookingDate))

/** Someone's bank accounts, and everything the pages ask about them. Categories and notes can be changed. */
export const bankingOf = (life: Life) => {
  const categories = categoryTypes.map(([code, name, type], index) => category(`cat-${code}`, name, type, code, index))
  categories.push(...(life.own ?? []).map(({ id, name }, index) => category(id, name, 'DEBIT', null, categoryTypes.length + index)))
  const random = randomFrom(life.seed)
  const everyday = life.accounts[0]!.id
  const transactions: BankTransaction[] = []

  const add = (at: number, accountId: string, payee: string, code: string | null, amount: number, income = false) => {
    const found = code ? categories.find((each) => each.code === code || each.id === code) : undefined
    const direction = income ? 'INBOUND' : 'OUTBOUND'
    const made: BankTransaction = {
      id: `${life.seed}-${transactions.length + 1}`,
      accountId,
      userId: 'demo',
      externalId: null,
      amount: pln(amount),
      direction,
      currency: 'PLN',
      bookingDate: days[at]!,
      valueDate: days[at]!,
      description: payee,
      merchantName: payee,
      payee,
      counterpartyAccount: null,
      balanceAfter: null,
      categoryId: found?.id ?? null,
      categoryName: found?.name ?? null,
      categoryCode: found?.code ?? null,
      kind: kindOf(found, direction),
      categorizationStatus: found ? 'AUTO' : 'UNCATEGORIZED',
      manual: false,
      notes: null,
      personal: false,
      repays: null,
      paidBack: [],
      createdAt: `${days[at]!}T10:00:00`,
      updatedAt: `${days[at]!}T10:00:00`,
    }
    transactions.push(made)
    return made
  }

  for (const { payee, code, dayOfMonth, amount, before, varies = 0, every = 1, endedAgo = 0, income } of life.regulars) {
    everyMonthOn(dayOfMonth).forEach((at, month) => {
      if (month % every || at > lastDay - endedAgo) return
      const price = before && at < lastDay - before.ago ? before.amount : amount
      add(at, everyday, payee, code, round(price * (1 + (random() - 0.5) * 2 * varies)), income)
    })
  }
  for (const { payees, code, perMonth, from, to, weekends } of life.habits) {
    for (let at = 0; at <= lastDay; at++) {
      const chance = perMonth / 30.4
      if (random() > (weekends ? (isWeekend(at) ? chance * 2.2 : chance * 0.5) : chance)) continue
      add(at, everyday, payees[Math.floor(random() * payees.length)]!, code, round(from + (to - from) * random() ** 1.6))
    }
  }
  if (life.saved && life.accounts[1]) {
    for (const at of everyMonthOn(12)) {
      add(at, everyday, life.accounts[1].name, 'OWN_TRANSFER', life.saved)
      add(at, life.accounts[1].id, life.accounts[0]!.name, 'OWN_TRANSFER', life.saved, true)
    }
  }
  const paymentsFor = (expense: BankTransaction) => transactions.filter(({ repays }) => repays?.id === expense.id)

  const payBack = (expense: BankTransaction, payments: BankTransaction[]) => {
    for (const each of paymentsFor(expense)) {
      each.repays = null
      each.kind = kindOf(categories.find(({ id }) => id === each.categoryId), each.direction)
    }
    for (const each of payments) {
      each.repays = { id: expense.id, title: expense.payee, bookingDate: expense.bookingDate }
      each.kind = 'SPENDING'
    }
    expense.paidBack = payments.length ? [{ currency: 'PLN', amount: pln(sum(payments.map(({ amount }) => Number(amount)))) }] : []
  }

  for (const { ago, payee, code, amount, income, paysBack, note } of life.once) {
    const made = add(lastDay - ago, everyday, payee, code, amount, income)
    made.notes = note ?? null
    const expense = paysBack && transactions.find(({ bookingDate, categoryCode }) => bookingDate === days[lastDay - paysBack] && categoryCode === 'TRAVEL')
    if (expense) payBack(expense, [...paymentsFor(expense), made])
  }

  // Changing a category doesn't move money, so the balances are worked out once
  const balances = new Map(
    life.accounts.map(({ id, start }) => {
      const moved = new Map<string, number>()
      for (const { accountId, bookingDate, direction, amount } of transactions) {
        if (accountId === id) moved.set(bookingDate, (moved.get(bookingDate) ?? 0) + (direction === 'INBOUND' ? 1 : -1) * Number(amount))
      }
      let balance = start
      return [id, days.map((day) => (balance += moved.get(day) ?? 0))]
    }),
  )

  const accounts: BankAccount[] = life.accounts.map(({ id, name, number, type }) => ({
    id,
    connectionId: 'demo-bank',
    userId: 'demo',
    externalAccountId: null,
    iban: number,
    displayName: name,
    name,
    currency: 'PLN',
    accountType: type,
    currentBalance: pln(balances.get(id)![lastDay]!),
    availableBalance: null,
    balanceUpdatedAt: `${days[lastDay]!}T06:00:00`,
    active: true,
    closedOn: null,
    createdAt,
    updatedAt: createdAt,
  }))

  const balanceOn = (at: number) => sum(accounts.map(({ id }) => balances.get(id)![at]!))

  /** Per month, category and kind. Money back lowers the spending it belongs to, never below nothing. */
  const summary = (query: URLSearchParams): BankSummary => {
    const money = converter(query.get('currency'))
    const flows = new Map<string, { month: string; categoryId: string | null; kind: Kind; direction: string; amount: number; count: number }>()
    for (const transaction of transactions) {
      const counted = transactions.find(({ id }) => id === transaction.repays?.id) ?? transaction
      if (!matches(counted, query)) continue
      const { kind, direction } = transaction
      const month = counted.bookingDate.slice(0, 7)
      const key = [month, counted.categoryId, kind, direction].join('|')
      const flow = flows.get(key) ?? { month, categoryId: counted.categoryId, kind, direction, amount: 0, count: 0 }
      const sign = kind === 'SPENDING' && direction === 'INBOUND' ? -1 : 1
      flows.set(key, { ...flow, amount: flow.amount + sign * Number(transaction.amount), count: flow.count + (transaction.repays ? 0 : 1) })
    }
    for (const [key, back] of flows) {
      if (back.kind !== 'SPENDING' || back.direction !== 'INBOUND') continue
      const spent = flows.get([back.month, back.categoryId, 'SPENDING', 'OUTBOUND'].join('|'))
      const rest = -(back.amount + (spent?.amount ?? 0))
      if (rest <= 0) continue
      flows.set([back.month, back.categoryId, 'INCOME', 'INBOUND'].join('|'), { ...back, kind: 'INCOME', amount: rest, count: spent ? 0 : back.count })
      if (spent) flows.set(key, { ...back, amount: -spent.amount })
      else flows.delete(key)
    }
    const ids = idsIn(query)
    const chosen = accounts.filter(({ id }) => !ids.length || ids.includes(id))
    return {
      currency: query.get('currency') ?? 'PLN',
      from: query.get('from')!,
      to: query.get('to')!,
      balance: money(sum(chosen.map(({ currentBalance }) => Number(currentBalance)))),
      accounts: chosen.map(({ id, currentBalance }) => ({ accountId: id, balance: money(Number(currentBalance)) })),
      flows: [...flows.values()].map((flow) => ({ ...flow, amount: money(flow.amount) })),
      firstDate: days[0]!,
    }
  }

  /** What the summary of a longer and longer period gives, so that its last day is the same */
  const spendingDays = (query: URLSearchParams) => {
    const [from, to] = [query.get('from')!, query.get('to')!]
    const last = to < days[lastDay]! ? to : days[lastDay]!
    const costs = new Map<string, number>()
    for (const { kind, direction, bookingDate, amount, paidBack } of transactions.filter((each) => matches(each, query) && !each.repays)) {
      if (kind !== 'SPENDING') continue
      const cost = (direction === 'INBOUND' ? -1 : 1) * Number(amount) - sum(paidBack.map((back) => Number(back.amount)))
      costs.set(bookingDate, (costs.get(bookingDate) ?? 0) + cost)
    }
    const money = converter(query.get('currency'))
    let spent = 0
    const found = []
    for (let day = from; day <= to; day = addDays(day, 1)) {
      if (day <= last) spent += costs.get(day) ?? 0
      found.push({ date: day, spent: money(spent) })
    }
    return { currency: query.get('currency') ?? 'PLN', days: found }
  }

  const bankBalances = (query: URLSearchParams): BankBalances => {
    const money = converter(query.get('currency'))
    const from = placeOf(query.get('from')!)
    return {
      currency: query.get('currency') ?? 'PLN',
      days: days.slice(from, placeOf(query.get('to')!) + 1).map((date, index) => ({ date, balance: money(balanceOn(from + index)) })),
      accounts: accounts.map(({ id, currentBalance }) => ({ accountId: id, balance: money(Number(currentBalance)), counted: true })),
      deposits: [],
    }
  }

  const notRecurring = new Set<string>()

  // The real service finds these in the transactions. Here it's known which ones they are.
  const recurring = (currency: string | null): RecurringPayments => {
    const money = converter(currency)
    const payments = life.regulars
      .filter(({ income, code, payee }) => !income && code !== 'INVESTING' && !notRecurring.has(payee.toLowerCase()))
      .map(({ payee, code, amount, before, varies, every = 1, endedAgo }): { payment: RecurringPayment; cost: number } => {
        const own = newestFirst(transactions.filter((each) => each.payee === payee))
        const last = own[0]!
        const next = new Date(`${last.bookingDate}T00:00:00Z`)
        next.setUTCMonth(next.getUTCMonth() + every)
        const cost = (amount * 12) / every
        const payment: RecurringPayment = {
          transactionId: last.id,
          payee,
          categoryId: last.categoryId,
          categoryCode: code,
          period: every === 3 ? 'QUARTER' : every === 12 ? 'YEAR' : 'MONTH',
          amount: pln(amount),
          currency: 'PLN',
          varies: Boolean(varies),
          perYear: money(cost),
          before: before ? pln(before.amount) : null,
          changedOn: before ? own.findLast((each) => Number(each.amount) === amount)!.bookingDate : null,
          since: own.at(-1)!.bookingDate,
          lastDate: last.bookingDate,
          nextDate: next.toISOString().slice(0, 10),
          active: !endedAgo,
        }
        return { payment, cost }
      })
      .toSorted((a, b) => Number(b.payment.active) - Number(a.payment.active) || b.cost - a.cost)
    return {
      currency: currency ?? 'PLN',
      perYear: money(sum(payments.filter(({ payment }) => payment.active).map(({ cost }) => cost))),
      payments: payments.map(({ payment }) => payment),
      hidden: [...notRecurring].map((payee) => ({ payee, currency: 'PLN' })),
    }
  }

  const transaction = (id: string | undefined) => {
    const found = transactions.find((each) => each.id === id)
    if (!found) throw missing('Transaction')
    return found
  }

  const put = (each: BankTransaction, chosen: Category | undefined, status: BankTransaction['categorizationStatus']) => {
    Object.assign(each, {
      categoryId: chosen?.id ?? null, categoryName: chosen?.name ?? null, categoryCode: chosen?.code ?? null, categorizationStatus: status,
    })
    if (!each.repays) each.kind = kindOf(chosen, each.direction)
  }

  const answers: Answers = {
    ...rulesOf({ plans: life.rules ?? [], categories, transactions, put, createdAt }),
    'GET /bank-accounts': () => accounts,
    'PATCH /bank-accounts/*': ({ path: [id], body }) => {
      const found = accounts.find((each) => each.id === id)
      if (!found) throw missing('Account')
      return Object.assign(found, { displayName: String(body.displayName) })
    },
    'GET /bank-accounts/*/daily-balances': ({ path: [id] }) =>
      days.map((date, at) => ({ date, balance: pln(balances.get(id!)?.[at] ?? 0), currency: 'PLN' })),
    'GET /bank-balances': ({ query }) => bankBalances(query),
    'GET /bank-summary': ({ query }) => summary(query),
    'GET /bank-summary/days': ({ query }) => spendingDays(query),
    'GET /bank-connections': () => [
      {
        id: 'demo-bank', bankName: 'Demo Bank', country: 'PL', status: 'ACTIVE', consentExpiresAt: `${addDays(days[lastDay]!, 120)}T10:00:00`,
        lastSyncedAt: new Date(Date.now() - 60 * 60 * 1000).toISOString().slice(0, 19), lastError: null, createdAt,
      },
    ],
    'GET /bank-connections/banks': () => ['Demo Bank', 'Another Bank', 'Third Bank'].map((name) => ({ name, country: 'PL', logo: null })),
    'GET /categories': () => categories,
    'POST /categories': ({ body }) => {
      const made = category(`own-${categories.length}`, String(body.name), String(body.type), null, categories.length)
      categories.push(made)
      return made
    },
    'PATCH /categories/*': ({ path: [id], body }) => {
      const found = categories.find((each) => each.id === id)
      if (!found) throw missing('Category')
      return Object.assign(found, { name: String(body.name) })
    },
    'DELETE /categories/*': ({ path: [id] }) => {
      categories.splice(categories.findIndex((each) => each.id === id), 1)
      for (const each of transactions.filter(({ categoryId }) => categoryId === id)) {
        put(each, undefined, 'UNCATEGORIZED')
      }
    },
    'GET /other-accounts': () => [],
    'GET /recurring-payments': ({ query }) => recurring(query.get('currency')),
    'POST /recurring-payments/answers': ({ body }) => {
      const payee = String(body.payee).toLowerCase()
      if (body.recurring) notRecurring.delete(payee)
      else notRecurring.add(payee)
    },
    'GET /transactions': ({ query }) => {
      const page = Number(query.get('page') ?? 0)
      const size = Number(query.get('size') ?? 50)
      const all = newestFirst(transactions.filter((each) => matches(each, query)))
      const totalPages = Math.ceil(all.length / size)
      return { content: all.slice(page * size, (page + 1) * size), page, size, totalElements: all.length, totalPages, last: page + 1 >= totalPages }
    },
    'GET /transactions/shared-expenses': () => [],
    'GET /transactions/uncategorised-groups': ({ query }) => {
      const left = newestFirst(transactions.filter((each) => matches(each, query) && !each.categoryId && !each.repays))
      const groups = new Map<string, BankTransaction[]>()
      for (const each of left) {
        const key = `${each.direction} ${each.payee ?? ''}`
        groups.set(key, [...(groups.get(key) ?? []), each])
      }
      return {
        transactionCount: left.length,
        groups: [...groups.values()]
          .toSorted((a, b) => b.length - a.length)
          .map((group) => ({ payee: group[0]!.payee, count: group.length, latest: group.slice(0, 3) })),
      }
    },
    'GET /transactions/*': ({ path: [id] }) => transaction(id),
    'PATCH /transactions/*': ({ path: [id], body }) => {
      const changed = transaction(id)
      if (typeof body.personal === 'boolean') changed.personal = body.personal
      if (typeof body.notes === 'string') changed.notes = body.notes || null
      const chosen = categories.find((each) => each.id === body.categoryId)
      // Remembering it sorts the others like it too
      const others = body.rememberForMerchant
        ? transactions.filter((each) => !each.categoryId && each.payee === changed.payee && each.direction === changed.direction)
        : []
      for (const each of chosen ? [...others, changed] : []) put(each, chosen, 'MANUAL')
      return changed
    },
    'GET /transactions/*/repayments': ({ path: [id], query }) => {
      const expense = transaction(id)
      const money = converter(query.get('currency'))
      const near = (day: string) => day >= addDays(expense.bookingDate, -60) && day <= addDays(expense.bookingDate, 60)
      return {
        currency: query.get('currency') ?? 'PLN',
        cost: money(Number(expense.amount)),
        payments: transactions
          .filter((each) => each.repays?.id === id || (!each.repays && each.categoryCode === 'FAMILY_FRIENDS' && each.direction === 'INBOUND' && near(each.bookingDate)))
          .map((each) => ({
            id: each.id, payee: each.payee, description: each.description, bookingDate: each.bookingDate, amount: each.amount, currency: each.currency,
            worth: money(Number(each.amount)), chosen: each.repays?.id === id, suggested: false,
          })),
      }
    },
    'PUT /transactions/*/repayments': ({ path: [id], body }) => {
      const ids = body.transactionIds as string[]
      payBack(transaction(id), transactions.filter((each) => ids.includes(each.id)))
    },
    'POST /bank-connections': () => {
      throw notInDemo()
    },
  }

  return { accounts, transactions, balanceOn, balances, summary, answers }
}

export type Banking = ReturnType<typeof bankingOf>
