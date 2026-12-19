import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, holding, instrumentPosition, performance, portfolioAccount } from '@/test/backend'

const main = () => within(screen.getByRole('main'))
const table = async (name: string) =>
  within((await main().findByRole('heading', { name })).closest('section')!)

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

test('choosing an account shows what it holds, and where it all is goes away', async () => {
  open('/')
  const where = await table('Where it is')
  const links = where.getAllByRole('link')
  expect(links[0]).toHaveAccessibleName('My XTB 900.00 +12.0%')
  expect(links[1]).toHaveAccessibleName('Trading 300.00 −2.0%')

  await userEvent.click(where.getByRole('link', { name: /My XTB/ }))

  const owned = await table('What you own')
  expect(owned.getByRole('link', { name: /Big/ })).toHaveAttribute('href', '/investments/instruments/n1?accounts=a1')
  expect(owned.getByText('Waiting at the broker, 8.3%')).toBeInTheDocument()
  expect(main().queryByRole('heading', { name: 'Where it is' })).not.toBeInTheDocument()
  expect(main().getByRole('heading', { name: 'Net worth, My XTB, PLN' })).toBeInTheDocument()
})

test('a share opened from the dashboard leads back to it, with the same period and account', async () => {
  backend.positions = [instrumentPosition({ instrumentId: 'n1', name: 'Big' })]
  open('/?period=3M&accounts=a1')
  await userEvent.click(await (await table('What you own')).findByRole('link', { name: /Big/ }))

  const back = await main().findByRole('link', { name: 'Dashboard' })
  expect(back).toHaveAttribute('href', '/?period=3M&accounts=a1')
  await userEvent.click(back)
  expect(await main().findByRole('heading', { name: 'Net worth, My XTB, PLN' })).toBeInTheDocument()
})

test('the accounts in the menu choose what the dashboard shows', async () => {
  open('/?accounts=a2')

  expect(await main().findByRole('heading', { name: 'Net worth, Trading, PLN' })).toBeInTheDocument()
  expect(screen.getAllByRole('link', { name: /Trading/ }).some((link) => link.getAttribute('aria-current') === 'true'))
    .toBe(true)
})

test("an account that doesn't add up is pointed out, and can be left out", async () => {
  backend.portfolio[1] = portfolioAccount({
    accountId: 'a2',
    performance: performance({ value: null, putIn: null, earned: null, returnPct: null }),
    missingOlderTransactions: true,
  })
  open('/')

  expect(await main().findByText(/Trading doesn't add up/)).toBeInTheDocument()
  expect(main().getByRole('link', { name: 'See its imports' })).toHaveAttribute('href', '/investments/accounts/a2')
  await userEvent.click(main().getByRole('link', { name: 'Leave it out' }))
  expect(await main().findByRole('heading', { name: 'Net worth, My XTB, PLN' })).toBeInTheDocument()
})

test('without accounts it offers to add the first one', async () => {
  backend.accounts = []
  open('/')

  expect(await screen.findByRole('link', { name: 'Add an account' })).toHaveAttribute('href', '/investments/accounts/new')
})
