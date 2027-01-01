import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import i18next from 'i18next'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { answerWith } from '@/api/client'
import { hasSeenDemoTour } from '@/lib/introduced'
import { setLessMotion } from '@/lib/motion'
import { today } from '@/lib/netWorth'
import { open } from '@/test/app'
import { answer } from './backend'

const real = (request: Request) => globalThis.fetch(request)
const sent = vi.spyOn(globalThis, 'fetch')

/** Asks the demo's backend directly, as the pages do */
const ask = async (path: string, method = 'GET', body?: unknown) => {
  const response = await answer(
    new Request(`${window.location.origin}/api/${path}`, {
      method, body: body === undefined ? undefined : JSON.stringify(body), headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
    }),
  )
  return { status: response.status, body: response.status === 204 ? undefined : await response.json() }
}

const thisMonth = `from=${today().slice(0, 8)}01&to=${today()}`

beforeEach(() => {
  window.history.pushState({}, '', '/demo')
  answerWith(answer)
  sent.mockClear()
  sessionStorage.setItem('demo-tour-seen', 'true')
})

afterEach(() => {
  window.history.pushState({}, '', '/')
  answerWith(real)
})

test.each([
  ['/', 'heading', /Net worth/],
  ['/', 'region', 'Needs you'],
  ['/?view=household', 'heading', /Household/i],
  ['/investments', 'row', /World Shares ETF|Long term/],
  ['/investments/transactions', 'heading', /transactions/i],
  ['/investments/income', 'heading', 'Income and tax'],
  ['/investments/instruments/world', 'heading', 'World Shares ETF'],
  ['/investments/accounts/ike', 'heading', 'IKE'],
  ['/banking', 'region', 'Coming up'],
  ['/banking', 'region', 'Categories'],
  ['/banking?view=household', 'region', 'Who paid'],
  ['/banking/transactions', 'searchbox', 'Search transactions'],
  ['/banking/transactions?view=household', 'heading', 'Transactions'],
  ['/banking/sort', 'dialog', /./],
  ['/banking/recurring', 'table', ''],
  ['/banking/budget', 'link', 'Change the limits'],
  ['/banking/budget', 'region', 'Goals'],
  ['/banking/budget/edit', 'dialog', 'Budget'],
  ['/banking/budget/edit?view=household', 'dialog', 'Household budget'],
  ['/banking/budget/goals/new', 'dialog', 'Add a goal'],
  ['/banking/budget/goals/japan', 'dialog', 'Three weeks in Japan'],
  ['/social', 'feed', /./],
  ['/social/people', 'heading', 'People'],
  ['/social/notifications', 'heading', 'Notifications'],
  ['/profile', 'heading', 'Alex'],
  ['/people/ola', 'heading', 'Ola'],
  ['/people/kasia', 'heading', 'Kasia'],
  ['/settings/accounts', 'region', 'Banks'],
  ['/settings/household', 'heading', 'Household'],
  ['/settings/categories', 'heading', 'Categories and rules'],
])('%s works in the demo without asking the server for anything', async (address, role, name) => {
  open(address)

  expect((await screen.findAllByRole(role, { name }))[0]).toBeInTheDocument()
  await waitFor(() => expect(screen.queryByRole('status', { name: /loading/i })).not.toBeInTheDocument())
  expect(screen.queryByText(/Something went wrong/i)).not.toBeInTheDocument()
  expect(sent).not.toHaveBeenCalled()
})

test('everything the demo has adds up', async () => {
  const { body: all } = await ask('investments/api/portfolio')
  const last = all.days.at(-1)
  const amounts = (of: string) => Number(of)

  expect(last.date).toBe(today())
  expect(amounts(last.value)).toBeCloseTo(amounts(all.performance.value), 1)
  expect(amounts(last.value) - amounts(last.withoutEarnings)).toBeCloseTo(amounts(all.performance.earned), 1)
  expect(all.accounts.reduce((sum: number, { performance }: { performance: { value: string } }) => sum + amounts(performance.value), 0)).toBeCloseTo(amounts(last.value), 1)
  for (const account of all.accounts) {
    expect(amounts(account.cash)).toBeGreaterThanOrEqual(0)
    const held = account.holdings.reduce((sum: number, { performance }: { performance: { value: string } }) => sum + amounts(performance.value), 0)
    expect(held + amounts(account.cash)).toBeCloseTo(amounts(account.performance.value), 1)
  }

  const { body: [plot] } = await ask('investments/api/properties')
  const { body: plotDays } = await ask(`investments/api/properties/days?from=${all.days[0].date}&to=${today()}`)
  expect(plotDays.days).toHaveLength(all.days.length)
  expect(plotDays.days.at(-1)).toMatchObject({ date: today(), value: plot.value })

  const { body: accounts } = await ask('banking/api/bank-accounts')
  for (const { id, currentBalance } of accounts) {
    const { body: balances } = await ask(`banking/api/bank-accounts/${id}/daily-balances`)
    expect(balances.at(-1).balance).toBe(currentBalance)
    expect(Math.min(...balances.map(({ balance }: { balance: string }) => amounts(balance)))).toBeGreaterThan(0)
  }
})

test("people's shares and savings rates are parts of a whole", async () => {
  for (const handle of ['ola', 'adam', 'kasia']) {
    const { body } = await ask(`social/api/people/${handle}/numbers`)
    expect(Number(body.savingsRate)).toBeLessThan(1)
    expect(body.accounts[0].holdings.reduce((sum: number, { share }: { share: string }) => sum + Number(share), 0)).toBeCloseTo(1, 2)
  }
})

test.each(['2027-01-01', '2027-03-15', '2028-02-29', '2028-08-31'])('it still makes sense when opened on %s', async (day) => {
  vi.useFakeTimers({ toFake: ['Date'], now: new Date(`${day}T12:00:00`) })
  vi.resetModules()
  const later = (await import('./backend')).answer
  const get = async (path: string) => (await later(new Request(`${window.location.origin}/api/${path}`))).json()
  vi.useRealTimers()

  const portfolio = await get('investments/api/portfolio')
  expect(portfolio.to).toBe(day)
  expect(Number(portfolio.performance.earned)).toBeGreaterThan(0)
  expect(Math.min(...portfolio.accounts.map(({ cash }: { cash: string }) => Number(cash)))).toBeGreaterThanOrEqual(0)
  for (const id of ['everyday', 'savings']) {
    const balances = await get(`banking/api/bank-accounts/${id}/daily-balances`)
    expect(Math.min(...balances.map(({ balance }: { balance: string }) => Number(balance)))).toBeGreaterThan(0)
  }
  const shared = (await get('banking/api/transactions?categoryId=cat-TRAVEL')).content[0]
  expect(shared.paidBack).toEqual([{ currency: 'PLN', amount: '3600.00' }])
})

test('amounts follow the main currency', async () => {
  const [pln, eur] = await Promise.all(['PLN', 'EUR'].map(async (currency) => (await ask(`investments/api/portfolio?currency=${currency}`)).body))

  expect(Number(pln.performance.value) / Number(eur.performance.value)).toBeCloseTo(4.3, 2)
  expect(eur.performance.returnPct).toBe(pln.performance.returnPct)
})

test('sorting a payment sorts the others from the same shop, until the demo is left', async () => {
  const before = (await ask('banking/api/transactions/uncategorised-groups')).body
  const { payee, count, latest } = before.groups[0]

  await ask(`banking/api/transactions/${latest[0].id}`, 'PATCH', { categoryId: 'cat-HEALTH', rememberForMerchant: true })

  const after = (await ask('banking/api/transactions/uncategorised-groups')).body
  expect(after.transactionCount).toBe(before.transactionCount - count)
  expect(after.groups.map((group: { payee: string }) => group.payee)).not.toContain(payee)
  expect((await ask(`banking/api/bank-summary?${thisMonth}&currency=PLN`)).status).toBe(200)
})

test("what the demo can't do is refused with a reason, and changes nothing", async () => {
  expect(await ask('social/api/my-data', 'DELETE')).toEqual({ status: 403, body: { detail: "The demo can't do this. It works once you have an account." } })
  expect((await ask('banking/api/bank-connections', 'POST', { bankName: 'Demo Bank' })).status).toBe(403)
  expect((await ask('investments/api/portfolio/instruments/nothing')).status).toBe(404)
  expect((await ask('investments/api/investment-accounts')).body).toHaveLength(3)
})

const arrivedAt = async (title: string | RegExp) => {
  const card = await screen.findByRole('dialog', { name: title })
  await waitFor(() => expect(card).toHaveAttribute('aria-busy', 'false'))
  return within(card)
}

test('whoever comes in is shown around once, and can skip it', async () => {
  setLessMotion(true)
  sessionStorage.clear()
  open('/')
  const first = await arrivedAt('Everything you own, in one number')
  expect(first.getByText(/This is Alex, who is made up/)).toBeInTheDocument()
  await userEvent.click(first.getByRole('button', { name: 'Stop' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(sessionStorage.getItem('demo-tour-seen')).toBe('true')
  // They may still need it when they get an account
  expect(hasSeenDemoTour()).toBe(false)
})

test('the tour goes back and forth, and Escape ends it', async () => {
  setLessMotion(true)
  open('/')
  await userEvent.click(await screen.findByRole('button', { name: 'Show me around' }))
  const first = await arrivedAt('Everything you own, in one number')
  expect(first.getByText(/^1 of 7/)).toBeInTheDocument()
  expect(first.queryByRole('button', { name: 'Back' })).not.toBeInTheDocument()
  await userEvent.click(first.getByRole('button', { name: 'Next' }))

  await userEvent.click((await arrivedAt('Only what needs you')).getByRole('button', { name: 'Next' }))

  const third = await arrivedAt('What your investments really earned')
  expect((await screen.findAllByRole('heading', { name: /^Investments/ }))[0]).toBeInTheDocument()
  await userEvent.click(third.getByRole('button', { name: 'Back' }))
  await arrivedAt('Only what needs you')
  await userEvent.keyboard('{Escape}')

  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(hasSeenDemoTour()).toBe(false)
})

test.each(['en', 'pl'] as const)('every step of the tour shows a part of its page in %s', async (language) => {
  setLessMotion(true)
  await i18next.changeLanguage(language)
  open('/')
  await userEvent.click(await screen.findByRole('button', { name: i18next.t('demo.showAround') }))
  for (const name of ['netWorth', 'needs', 'returns', 'spending', 'recurring', 'whoPaid', 'social'] as const) {
    const card = await arrivedAt(i18next.t(`demo.tour.${name}.title`))
    expect(document.querySelector(`[data-tour="${name}"]`)).toBeInTheDocument()
    await userEvent.click(card.getAllByRole('button').at(-1)!)
  }
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(hasSeenDemoTour()).toBe(true)
  await i18next.changeLanguage('en')
  // It walks through every page, which takes a slow machine a while
}, 20_000)

test('only the demo says that it is one', async () => {
  window.history.pushState({}, '', '/')
  answerWith(real)
  open('/settings/language')
  await screen.findByRole('heading', { name: 'Language and currency', level: 1 })

  expect(screen.queryByRole('region', { name: 'Demo' })).not.toBeInTheDocument()
})
