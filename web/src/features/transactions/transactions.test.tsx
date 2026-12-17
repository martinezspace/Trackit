import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, accountTransaction, backend, instrumentPosition, portfolioAccount, transaction } from '@/test/backend'

const page = '/investments/transactions'
const main = () => within(screen.getByRole('main'))
const loaded = () => screen.findByRole('searchbox')

beforeEach(() => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Trading' })]
  backend.transactions = [
    accountTransaction({ id: 't4', type: 'SELL', instrumentId: 'n2', instrumentName: 'Gone', ticker: 'GONE.US' }),
    accountTransaction({ id: 't3', type: 'TRANSFER_IN', instrumentId: 'n2', instrumentName: 'Gone', ticker: 'GONE.US' }),
    accountTransaction(),
    accountTransaction({
      id: 't0',
      accountId: 'a2',
      type: 'DEPOSIT',
      instrumentId: null,
      instrumentName: null,
      ticker: null,
      quantity: null,
      price: null,
    }),
  ]
})

test('the Investments page leads to all transactions, with the same period and accounts', async () => {
  backend.portfolio = [portfolioAccount()]
  open('/investments?period=3M&accounts=a1')
  await userEvent.click(await screen.findByRole('link', { name: 'All transactions' }))

  expect(await main().findByRole('link', { name: 'Gone, Sold 10' })).toBeInTheDocument()
  expect(main().queryByText('Deposit')).not.toBeInTheDocument()
  expect(main().getByRole('link', { name: 'Investments' })).toHaveAttribute(
    'href',
    '/investments?period=3M&accounts=a1',
  )
})

test('transactions can be narrowed down by kind and by name', async () => {
  open(page)
  await loaded()
  // Moved shares were bought at the other broker
  await userEvent.click(main().getByRole('button', { name: /Buys/ }))
  expect(main().getAllByRole('listitem')).toHaveLength(2)

  await userEvent.type(main().getByRole('searchbox'), 'gone')
  expect(main().getAllByRole('listitem')).toHaveLength(1)
  expect(main().getByRole('link', { name: 'Gone, Moved in 10' })).toBeInTheDocument()

  await userEvent.type(main().getByRole('searchbox'), 'x')
  expect(main().getByText(/Nothing matches/)).toBeInTheDocument()
})

test('a trade opens with its details, and a deposit has none', async () => {
  backend.positions = [instrumentPosition({ instrumentId: 'n2', name: 'Gone', transactions: [transaction({ id: 't4', type: 'SELL' })] })]
  open(page)
  await loaded()
  expect(main().getByText('Deposit').closest('a')).toBeNull()
  await userEvent.click(main().getByRole('link', { name: 'Gone, Sold 10' }))

  expect(await screen.findByRole('dialog', { name: /Sold 10/ })).toBeInTheDocument()
})
