import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { open } from '@/test/app'
import { account, backend, bankAccount, bankTransaction, holding, instrumentPosition, performance, portfolioAccount, property } from '@/test/backend'

const main = () => within(screen.getByRole('main'))
const table = async (name: string) =>
  within((await main().findByRole('heading', { name })).closest('section')!)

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
  expect(main().getByText((_, element) => element?.textContent === '+20.0% +200.00 This year', { selector: 'p' }))
    .toBeInTheDocument()
})

test('a change that is mostly new money has no percentage', async () => {
  // 1,000 put in on top of the 100 there was
  backend.together.performance = performance({ value: '1200.00', putIn: '1000.00', earned: '100.00' })
  open('/')

  expect(await main().findByText('1,200.00')).toBeInTheDocument()
  expect(main().getByText((_, element) => element?.textContent === '+1,100.00 This year', { selector: 'p' }))
    .toBeInTheDocument()
})

test('the period says where the change came from', async () => {
  open('/')
  const period = await table('This year')

  expect(period.getByText('+200.00')).toBeInTheDocument()
  expect(period.getByText('You put in').nextElementSibling).toHaveTextContent('100.00')
  expect(period.getByText('Investments earned').nextElementSibling).toHaveTextContent('+100.00')
  expect(period.getByText('Return on investments').closest('div')!.querySelector('dd')).toHaveTextContent('+9.0%')
})

test('what is owned is by kind, biggest first, with cash apart', async () => {
  open('/')
  const owned = await table('What you own')

  const rows = owned.getAllByRole('listitem')
  expect(rows.map((row) => row.querySelector('.font-semibold')?.textContent)).toEqual(['Stocks', 'ETFs', 'Cash'])
  expect(rows[0]).toHaveTextContent('Stocks 66.7% 800.00 +10.0%')
  expect(rows[2]).toHaveTextContent('Cash 8.3% 100.00 –')
})

test('a kind leads to Investments narrowed to it, with the same period and accounts', async () => {
  open('/?period=3M&accounts=a1,a2')

  expect(await (await table('What you own')).findByRole('link', { name: /Stocks/ })).toHaveAttribute(
    'href',
    '/investments?period=3M&kind=STOCK',
  )
})

test('an account leads to Investments with only that account', async () => {
  open('/')
  const where = await table('Where it is')
  const links = where.getAllByRole('link')
  expect(links[0]).toHaveAccessibleName('My XTB 900.00 +12.0%')
  expect(links[1]).toHaveAccessibleName('Trading 300.00 −2.0%')
  expect(links[0]).toHaveAttribute('href', '/investments?accounts=a1')
})

test('with one account it shows what it holds, and a share leads back with the same period', async () => {
  backend.accounts = [account()]
  backend.portfolio = backend.portfolio.slice(0, 1)
  backend.positions = [instrumentPosition({ instrumentId: 'n1', name: 'Big' })]
  open('/?period=3M')
  const owned = await table('What you own')
  expect(owned.getByText('Waiting at the broker, 8.3%')).toBeInTheDocument()
  await userEvent.click(owned.getByRole('link', { name: /Big/ }))

  const back = await main().findByRole('link', { name: 'Dashboard' })
  expect(back).toHaveAttribute('href', '/?period=3M')
})

test('the dashboard counts every account, and the menu lists them behind an arrow', async () => {
  open('/?accounts=a2')

  expect(await main().findByRole('heading', { name: 'Net worth, PLN' })).toBeInTheDocument()
  const arrow = screen.getByRole('button', { name: 'Investment accounts' })
  expect(arrow).toHaveAttribute('aria-expanded', 'false')
  await userEvent.click(arrow)
  const list = screen.getByRole('region', { name: 'Investment accounts' })
  expect(within(list).getByRole('link', { name: /My XTB/ })).toHaveAttribute('href', '/investments?accounts=a1')
})

test('bank accounts count towards net worth, and one whose balance is unknown is said to be left out', async () => {
  backend.bankAccounts = [
    bankAccount({ currentBalance: '500.00' }),
    bankAccount({ id: 'card', name: 'A card', displayName: 'A card', accountType: 'CREDIT', currentBalance: null }),
  ]
  open('/')

  expect(await main().findByText('1,700.00')).toBeInTheDocument()
  expect(await (await table('Where it is')).findByRole('link', { name: /Erste PLN ··2874 500.00/ })).toHaveAttribute(
    'href',
    '/banking?accounts=bank-1',
  )
  expect(main().getByText("A card isn't counted, because its bank doesn't say how much is on it.")).toBeInTheDocument()
  // The same every day here, so it adds nothing to the change
  expect((await table('This year')).getByText('Bank accounts').nextElementSibling).toHaveTextContent('0.00')
})

test('says how long it would last with usual spending, but not for a period that ended before', async () => {
  const today = new Date()
  // The same amount in each of the last 13 months
  backend.bankTransactions = Array.from({ length: 13 }, (_, index) =>
    bankTransaction({
      id: `month-${index}`,
      amount: '100.00',
      bookingDate: new Date(Date.UTC(today.getFullYear(), today.getMonth() - 1 - index, 1)).toISOString().slice(0, 10),
    }),
  )
  backend.bankAccounts = [bankAccount({ currentBalance: '2400.00' })]
  open('/')

  // 3,600 at 100 a month is 3 years
  expect(await main().findByText('Enough for 3 years of usual spending')).toBeInTheDocument()
  await userEvent.click(main().getByRole('button', { name: /How long it would last/ }))
  expect(await screen.findByText(/100.00, the average of the last 12 full months/)).toBeInTheDocument()
  expect(screen.queryByText(/Property isn't counted/)).not.toBeInTheDocument()
})

test('property is left out of how long it would last', async () => {
  vi.stubEnv('VITE_SHOWS_ASSETS', 'true')
  const today = new Date()
  backend.bankTransactions = Array.from({ length: 13 }, (_, index) =>
    bankTransaction({
      id: `month-${index}`,
      amount: '100.00',
      bookingDate: new Date(Date.UTC(today.getFullYear(), today.getMonth() - 1 - index, 1)).toISOString().slice(0, 10),
    }),
  )
  backend.bankAccounts = [bankAccount({ currentBalance: '2400.00' })]
  backend.properties = [property({ value: '900000.00' })]
  open('/')

  expect(await main().findByText('903,600.00')).toBeInTheDocument()
  expect(await main().findByText('Enough for 3 years of usual spending')).toBeInTheDocument()
  await userEvent.click(main().getByRole('button', { name: /How long it would last/ }))
  expect(await screen.findByText(/Property isn't counted here/)).toBeInTheDocument()
})

test("doesn't say how long it would last with a short history or for a period that ended before", async () => {
  backend.bankAccounts = [bankAccount({ currentBalance: '2400.00' })]
  backend.bankTransactions = [bankTransaction({ bookingDate: new Date().toISOString().slice(0, 10) })]
  open('/?period=2025-01-01_2025-06-30')

  expect(await main().findByRole('heading', { name: 'What you own' })).toBeInTheDocument()
  expect(main().queryByText(/usual spending/)).not.toBeInTheDocument()
})

test('an open fixed-term deposit counts towards net worth and leads to the transaction that opened it', async () => {
  backend.bankAccounts = [bankAccount({ currentBalance: '500.00' })]
  backend.deposits = [{ transactionId: 'bt-9', openedOn: '2026-01-05', amount: '3000.00' }]
  open('/')

  expect(await main().findByText('4,700.00')).toBeInTheDocument()
  expect(
    await (await table('Where it is')).findByRole('link', { name: 'Fixed-term deposit since 5 Jan 2026 3,000.00' }),
  ).toHaveAttribute('href', '/banking/transactions/bt-9')
})

test("an account that doesn't add up is pointed out", async () => {
  backend.portfolio[1] = portfolioAccount({
    accountId: 'a2',
    performance: performance({ value: null, putIn: null, earned: null, returnPct: null }),
    missingOlderTransactions: true,
  })
  open('/')

  expect(await main().findByText(/Trading doesn't add up/)).toBeInTheDocument()
  expect(main().getByRole('link', { name: 'See its imports' })).toHaveAttribute('href', '/investments/accounts/a2')
  expect(main().queryByRole('link', { name: 'Leave it out' })).not.toBeInTheDocument()
})

test('without accounts it offers to add the first one', async () => {
  backend.accounts = []
  open('/')

  expect(await screen.findByRole('link', { name: 'Add investments' })).toHaveAttribute('href', '/investments/accounts/new')
  expect(screen.getByRole('link', { name: 'Add a bank account' })).toHaveAttribute('href', '/banking')
})

test('property is nowhere while it is hidden, and does not count', async () => {
  backend.properties = [property({ value: '500.00' })]
  open('/')

  expect(await main().findByText('1,200.00')).toBeInTheDocument()
  expect(screen.queryByText('Property')).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Assets' })).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Add a flat or house' })).not.toBeInTheDocument()
})

test('the address of hidden assets leads to the Dashboard', async () => {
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
  expect(main().getByText((_, element) => element?.textContent === '+21.4% +300.00 This year', { selector: 'p' })).toBeInTheDocument()
  expect((await table('This year')).getByText('Property').nextElementSibling).toHaveTextContent('+100.00')
  expect((await table('What you own')).getByRole('link', { name: 'Property 29.4% 500.00' })).toHaveAttribute('href', '/assets')
  expect((await table('Where it is')).getByRole('link', { name: 'Property 500.00' })).toBeInTheDocument()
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
  expect(main().getByText((_, element) => element?.textContent === '+5,200.00 This year', { selector: 'p' })).toBeInTheDocument()
})

test('property alone is enough for a net worth', async () => {
  vi.stubEnv('VITE_SHOWS_ASSETS', 'true')
  backend.accounts = []
  backend.portfolio = []
  backend.together = { performance: performance({ value: '0.00', putIn: '0.00', earned: '0.00', returnPct: null }) }
  backend.properties = [property({ value: '500.00' })]
  open('/')

  expect((await table('What you own')).getByRole('link', { name: /^Property/ })).toBeInTheDocument()
  expect(main().queryByText('Add your first account')).not.toBeInTheDocument()
})
