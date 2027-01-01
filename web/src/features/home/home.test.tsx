import { cleanup, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { open } from '@/test/app'
import {
  account,
  backend,
  bankAccount,
  bankTransaction,
  categorised,
  holding,
  performance,
  portfolioAccount,
  property,
  recurringPayment,
} from '@/test/backend'
import { panels } from './panels'

const main = () => within(screen.getByRole('main'))
const panel = async (name: string) => within(await main().findByRole('region', { name }))
/** One of the numbers under the chart */
const fact = async (name: string) => (await main().findByText(name, { selector: 'dt' })).nextElementSibling
/** The big change under the net worth */
const change = (text: string) => main().getByText((_, element) => element?.textContent === text, { selector: 'p' })
/** The same amount spent in each of the last 13 months */
const spentEveryMonth = (amount: string) => {
  const today = new Date()
  return Array.from({ length: 13 }, (_, index) =>
    bankTransaction({
      id: `month-${index}`,
      amount,
      bookingDate: new Date(Date.UTC(today.getFullYear(), today.getMonth() - 1 - index, 1)).toISOString().slice(0, 10),
    }),
  )
}
const day = (monthsAgo = 0) => new Date(Date.UTC(new Date().getFullYear(), new Date().getMonth() - monthsAgo, 1)).toISOString().slice(0, 10)

afterEach(() => vi.unstubAllEnvs())

beforeEach(() => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Trading', brokerName: 'Trading 212' })]
  backend.portfolio = [
    portfolioAccount({
      performance: performance({ value: '900.00', returnPct: '12.00' }),
      cash: '100.00',
      holdings: [holding({ instrumentId: 'n1', name: 'Big', performance: performance({ value: '800.00' }) })],
    }),
    portfolioAccount({ accountId: 'a2', performance: performance({ value: '300.00', returnPct: '-2.00' }), holdings: [] }),
  ]
  backend.together = {
    performance: performance({ value: '1200.00', putIn: '100.00', earned: '100.00', returnPct: '9.00' }),
    kinds: [
      { instrumentType: 'ETF', performance: performance({ value: '300.00', returnPct: '-2.00' }) },
      { instrumentType: 'STOCK', performance: performance({ value: '800.00', returnPct: '10.00' }) },
    ],
    cash: '100.00',
  }
})

test('shows net worth and how much it changed, money put in included', async () => {
  open('/')

  expect(await main().findByRole('heading', { name: 'Net worth, PLN' })).toBeInTheDocument()
  expect(await main().findByText('1,200.00')).toBeInTheDocument()
  // 200 more than the 1,000 there was at the start
  expect(change('+20.0% +200.00 this year')).toBeInTheDocument()
})

test('a change that is mostly new money has no percentage', async () => {
  // 1,000 put in on top of the 100 there was
  backend.together.performance = performance({ value: '1200.00', putIn: '1000.00', earned: '100.00' })
  open('/')

  expect(await main().findByText('1,200.00')).toBeInTheDocument()
  expect(change(' +1,100.00 this year')).toBeInTheDocument()
})

test('the numbers under the chart say where the change came from', async () => {
  open('/')

  expect(await fact('You put in')).toHaveTextContent('100.00')
  expect(await fact('Investments earned')).toHaveTextContent('+100.00 +9.0%')
})

test('every account is a part of one circle and leads to Investments with only that account', async () => {
  open('/')
  const links = (await panel('Where it is')).getAllByRole('link')

  expect(links[0]).toHaveAccessibleName('My XTB 900.00 75.0%')
  expect(links[1]).toHaveAccessibleName('Trading 300.00 25.0%')
  expect(links[0]).toHaveAttribute('href', '/investments?accounts=a1')
})

test('beyond the biggest accounts, the others are one part until they are all asked for', async () => {
  backend.accounts = Array.from({ length: 8 }, (_, index) => account({ id: `a${index}`, displayName: `Account ${index}` }))
  backend.portfolio = backend.accounts.map(({ id }, index) =>
    portfolioAccount({ accountId: id, performance: performance({ value: `${800 - index * 100}.00` }), holdings: [] }),
  )
  open('/')
  const where = await panel('Where it is')

  expect(where.getAllByRole('listitem')).toHaveLength(6)
  expect(where.getByText('3 others')).toBeInTheDocument()
  await userEvent.click(where.getByRole('button', { name: 'Show all 8' }))
  expect(where.getAllByRole('listitem')).toHaveLength(8)
  await userEvent.click(where.getByRole('button', { name: 'Show fewer' }))
  expect(where.getAllByRole('listitem')).toHaveLength(6)
})

test('what Home shows is chosen in Edit Home, and what is owned is by kind, biggest first, with the money together', async () => {
  open('/')
  expect(await panel('Where it is')).toBeTruthy()
  expect(main().queryByRole('region', { name: 'What you own' })).not.toBeInTheDocument()

  await userEvent.click(main().getByRole('button', { name: 'Edit Home' }))
  const window = within(await screen.findByRole('dialog', { name: 'Edit Home' }))
  await userEvent.click(window.getByRole('switch', { name: 'What you own' }))
  await userEvent.click(window.getByRole('switch', { name: 'Where it is' }))
  await userEvent.click(window.getByRole('button', { name: 'Done' }))

  expect(main().queryByRole('region', { name: 'Where it is' })).not.toBeInTheDocument()
  const rows = (await panel('What you own')).getAllByRole('listitem')
  expect(rows.map((row) => row.textContent)).toEqual(['Stocks 800.00 66.7%', 'ETFs 300.00 25.0%', 'Money in accounts 100.00 8.3%'])
  expect(within(rows[0]!).getByRole('link')).toHaveAttribute('href', '/investments?kind=STOCK')
  expect(main().getByText('1,200.00')).toBeInTheDocument()
})

test('Home counts every account, and the menu lists them until the arrow hides them, which is remembered', async () => {
  open('/?accounts=a2')

  expect(await main().findByRole('heading', { name: 'Net worth, PLN' })).toBeInTheDocument()
  const arrow = await screen.findByRole('button', { name: 'Investment accounts' })
  expect(arrow).toHaveAttribute('aria-expanded', 'true')
  const list = screen.getByRole('region', { name: 'Investment accounts' })
  expect(within(list).getByRole('link', { name: /My XTB/ })).toHaveAttribute('href', '/investments?accounts=a1')

  await userEvent.click(arrow)
  await userEvent.click(screen.getAllByRole('link', { name: 'Investments' })[0]!)
  expect(await main().findByRole('link', { name: 'Overview' })).toBeInTheDocument()
  expect(screen.queryByRole('region', { name: 'Investment accounts' })).not.toBeInTheDocument()
})

test("what's left this month is the income less what was spent, invested and still has to be paid", async () => {
  backend.bankAccounts = [bankAccount({ currentBalance: '500.00' })]
  backend.bankTransactions = [
    bankTransaction({ id: 'pay', amount: '5000.00', direction: 'INBOUND', bookingDate: day() }),
    bankTransaction({ id: 'food', amount: '1200.00', bookingDate: day() }),
    categorised('INVESTING', { id: 'broker', amount: '800.00', bookingDate: day() }),
  ]
  open('/')
  const left = within(await main().findByRole('region', { name: /^Left in/ }))

  expect(left.getByText('3,000.00')).toBeInTheDocument()
  expect(left.getByText('Income').nextElementSibling).toHaveTextContent('5,000.00')
  expect(left.getByText('Spent').nextElementSibling).toHaveTextContent('−1,200.00')
  expect(left.getByText('Invested').nextElementSibling).toHaveTextContent('−800.00')
  expect(left.queryByText('Bills still to come')).not.toBeInTheDocument()
  expect(left.getByRole('link', { name: /^See/ })).toHaveAttribute('href', '/banking')
})

test("before anyone paid this month, it's counted with last month's income", async () => {
  backend.bankAccounts = [bankAccount({ currentBalance: '500.00' })]
  backend.bankTransactions = [
    bankTransaction({ id: 'pay', amount: '4000.00', direction: 'INBOUND', bookingDate: day(1) }),
    bankTransaction({ id: 'food', amount: '100.00', bookingDate: day() }),
  ]
  open('/')
  const left = within(await main().findByRole('region', { name: /^Left in/ }))

  expect(left.getByText('Income, as last month').nextElementSibling).toHaveTextContent('4,000.00')
  expect(left.getByText('3,900.00')).toBeInTheDocument()
})

test('the next subscriptions and bills are listed, and those that stopped are not', async () => {
  const soon = new Date(Date.now() + 5 * 86_400_000).toISOString().slice(0, 10)
  backend.bankAccounts = [bankAccount({ currentBalance: '500.00' })]
  backend.recurring = [
    recurringPayment({ payee: 'Norvik Music', amount: '23.99', nextDate: soon, period: 'YEAR' }),
    recurringPayment({ transactionId: 'old', payee: 'Old Gym', active: false, nextDate: soon }),
  ]
  open('/')
  const coming = await panel('Coming up')

  expect(coming.getByText('Norvik Music')).toBeInTheDocument()
  expect(coming.getByText('23.99')).toBeInTheDocument()
  expect(coming.queryByText('Old Gym')).not.toBeInTheDocument()
  expect(coming.getByRole('link', { name: 'All 1' })).toHaveAttribute('href', '/banking/recurring')
})

test("this month's categories are compared with the same days of the month before, and lead to their payments", async () => {
  backend.bankAccounts = [bankAccount({ currentBalance: '500.00' })]
  backend.bankTransactions = [
    categorised('GROCERIES', { id: 'now', amount: '150.00', bookingDate: day() }),
    categorised('GROCERIES', { id: 'before', amount: '100.00', bookingDate: day(1) }),
    bankTransaction({ id: 'unsorted', amount: '30.00', bookingDate: day() }),
  ]
  open('/')
  const went = await panel('Where it went')

  expect(await went.findByRole('link', { name: 'Groceries 150.00 +50.0%' })).toHaveAttribute(
    'href',
    '/banking/transactions?category=cat-GROCERIES',
  )
  expect(went.getByRole('link', { name: /^No category 30.00/ })).toHaveAttribute('href', '/banking/sort')
})

test('everything that needs the user is in one list, and nothing does when all is well', async () => {
  open('/')
  expect(await (await panel('Needs you')).findByText('All done. Nothing needs you now.')).toBeInTheDocument()
  cleanup()

  backend.bankAccounts = [bankAccount({ currentBalance: '500.00' })]
  backend.bankTransactions = [bankTransaction({ id: 't1', bookingDate: day() }), bankTransaction({ id: 't2', bookingDate: day() })]
  open('/')
  const needs = await panel('Needs you')
  const sort = within(await needs.findByRole('listitem', { name: '2 transactions have no category' }))

  expect(sort.getByRole('link', { name: 'Sort' })).toHaveAttribute('href', '/banking/sort')
})

test('bank accounts count towards net worth, and one whose balance is unknown is said to be left out', async () => {
  backend.bankAccounts = [
    bankAccount({ currentBalance: '500.00' }),
    bankAccount({ id: 'card', name: 'A card', displayName: 'A card', accountType: 'CREDIT', currentBalance: null }),
  ]
  open('/')

  expect(await main().findByText('1,700.00')).toBeInTheDocument()
  expect(await (await panel('Where it is')).findByRole('link', { name: /Erste PLN ··2874 500.00/ })).toHaveAttribute(
    'href',
    '/banking?accounts=bank-1',
  )
  expect(main().getByText("A card isn't counted, because its bank doesn't say how much is on it.")).toBeInTheDocument()
  // The same every day here, so it adds nothing to the change
  expect(await fact('Bank accounts')).toHaveTextContent('0.00')
})

test('says how long it would last with usual spending, once that is switched on', async () => {
  backend.bankTransactions = spentEveryMonth('100.00')
  backend.bankAccounts = [bankAccount({ currentBalance: '2400.00' })]
  open('/')
  expect(await main().findByText('3,600.00')).toBeInTheDocument()
  expect(main().queryByText('Enough for')).not.toBeInTheDocument()

  await userEvent.click(main().getByRole('button', { name: 'Edit Home' }))
  await userEvent.click(await screen.findByRole('switch', { name: 'How long it would last' }))
  await userEvent.click(screen.getByRole('button', { name: 'Done' }))

  // 3,600 at 100 a month is 3 years
  expect(await fact('Enough for')).toHaveTextContent('3 years of usual spending')
  await userEvent.click(main().getByRole('button', { name: /Enough for/ }))
  expect(await screen.findByText(/100.00, the average of the last 12 full months/)).toBeInTheDocument()
  expect(screen.queryByText(/Property isn't counted/)).not.toBeInTheDocument()
})

test('property is left out of how long it would last', async () => {
  vi.stubEnv('VITE_SHOWS_ASSETS', 'true')
  panels.lasts.set(true)
  backend.bankTransactions = spentEveryMonth('100.00')
  backend.bankAccounts = [bankAccount({ currentBalance: '2400.00' })]
  backend.properties = [property({ value: '900000.00' })]
  open('/')

  expect(await main().findByText('903,600.00')).toBeInTheDocument()
  expect(await fact('Enough for')).toHaveTextContent('3 years of usual spending')
  await userEvent.click(main().getByRole('button', { name: /Enough for/ }))
  expect(await screen.findByText(/Property isn't counted here/)).toBeInTheDocument()
})

test("doesn't say how long it would last with a short history or for a period that ended before", async () => {
  panels.lasts.set(true)
  backend.bankAccounts = [bankAccount({ currentBalance: '2400.00' })]
  backend.bankTransactions = [bankTransaction({ bookingDate: new Date().toISOString().slice(0, 10) })]
  open('/')
  expect(await panel('Where it is')).toBeTruthy()
  expect(main().queryByText(/of usual spending/)).not.toBeInTheDocument()
  cleanup()

  backend.bankTransactions = spentEveryMonth('100.00')
  open('/?period=2025-01-01_2025-06-30')
  expect(await panel('Where it is')).toBeTruthy()
  expect(main().queryByText(/of usual spending/)).not.toBeInTheDocument()
})

test('an open fixed-term deposit counts towards net worth and leads to the transaction that opened it', async () => {
  backend.bankAccounts = [bankAccount({ currentBalance: '500.00' })]
  backend.deposits = [{ transactionId: 'bt-9', openedOn: '2026-01-05', amount: '3000.00' }]
  open('/')

  expect(await main().findByText('4,700.00')).toBeInTheDocument()
  expect(
    await (await panel('Where it is')).findByRole('link', { name: /^Fixed-term deposit since 5 Jan 2026 3,000.00/ }),
  ).toHaveAttribute('href', '/banking/transactions/bt-9')
})

test("an account that doesn't add up is pointed out", async () => {
  backend.portfolio[1] = portfolioAccount({
    accountId: 'a2',
    performance: performance({ value: null, putIn: null, earned: null, returnPct: null }),
    missingOlderTransactions: true,
  })
  open('/')

  const gap = within(await main().findByRole('listitem', { name: 'Trading is missing older transactions' }))
  expect(gap.getByRole('link', { name: 'Check' })).toHaveAttribute('href', '/investments/accounts/a2')
})

test('without accounts it offers to add the first one', async () => {
  backend.accounts = []
  open('/')

  expect(await screen.findByRole('link', { name: 'Add an investment account' })).toHaveAttribute('href', '/investments/accounts/new')
  expect(screen.getByRole('link', { name: 'Add a bank' })).toHaveAttribute('href', '/banking/connect')
  expect(screen.getByRole('link', { name: 'Import a statement' })).toHaveAttribute('href', '/banking/import')
})

test('property is nowhere while it is hidden, and does not count', async () => {
  backend.properties = [property({ value: '500.00' })]
  open('/')

  expect(await main().findByText('1,200.00')).toBeInTheDocument()
  expect(screen.queryByText('Property')).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Assets' })).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Add a flat or house' })).not.toBeInTheDocument()
})

test('the address of hidden assets leads to Home', async () => {
  open('/assets')

  expect(await main().findByText('1,200.00')).toBeInTheDocument()
})

test('property counts in the net worth, and how it changed is shown apart', async () => {
  vi.stubEnv('VITE_SHOWS_ASSETS', 'true')
  backend.properties = [property({ value: '500.00' })]
  backend.assetDays = [
    { date: '2025-12-31', value: '400.00', putIn: '300.00' },
    { date: '2026-03-05', value: '500.00', putIn: '300.00' },
  ]
  open('/')

  // 1,200 with 500 of property. It was 1,000 and 400 at the start.
  expect(await main().findByText('1,700.00')).toBeInTheDocument()
  expect(change('+21.4% +300.00 this year')).toBeInTheDocument()
  expect(await fact('Property')).toHaveTextContent('+100.00')
  expect((await panel('Where it is')).getByRole('link', { name: 'Property 500.00 29.4%' })).toHaveAttribute('href', '/assets')
})

test('a flat that was just added is new, so the change has no percentage', async () => {
  vi.stubEnv('VITE_SHOWS_ASSETS', 'true')
  backend.properties = [property({ value: '5000.00' })]
  backend.assetDays = [
    { date: '2025-12-31', value: '0.00', putIn: '0.00' },
    { date: '2026-03-05', value: '5000.00', putIn: '5000.00' },
  ]
  open('/')

  expect(await main().findByText('6,200.00')).toBeInTheDocument()
  expect(change(' +5,200.00 this year')).toBeInTheDocument()
})

test('property alone is enough for a net worth', async () => {
  vi.stubEnv('VITE_SHOWS_ASSETS', 'true')
  backend.accounts = []
  backend.portfolio = []
  backend.together = { performance: performance({ value: '0.00', putIn: '0.00', earned: '0.00', returnPct: null }) }
  backend.properties = [property({ value: '500.00' })]
  open('/')

  expect((await panel('Where it is')).getByRole('link', { name: /^Property/ })).toBeInTheDocument()
  expect(main().queryByText('Your investments')).not.toBeInTheDocument()
})
