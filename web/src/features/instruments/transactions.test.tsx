import { fireEvent, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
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
  await userEvent.click(await within(screen.getByRole('main')).findByRole('link', { name: 'Transactions' }))

  expect(await main().findByRole('link', { name: /^Gone Sold 10/ })).toBeInTheDocument()
  expect(main().queryByText('Deposit')).not.toBeInTheDocument()
  expect(main().getByRole('link', { name: 'Overview' })).toHaveAttribute(
    'href',
    '/investments?period=3M&accounts=a1',
  )
})

test('transactions can be narrowed down by kind and by name', async () => {
  open(page)
  await loaded()
  // Moved shares were bought at the other broker
  await userEvent.click(main().getByRole('button', { name: 'Bought' }))
  expect(main().getAllByRole('listitem')).toHaveLength(2)

  await userEvent.type(main().getByRole('searchbox'), 'gone')
  expect(main().getAllByRole('listitem')).toHaveLength(1)
  expect(main().getByRole('link', { name: /^Gone Moved in 10/ })).toBeInTheDocument()

  await userEvent.type(main().getByRole('searchbox'), 'x')
  expect(main().getByText(/Nothing matches/)).toBeInTheDocument()
})

test('shares moved to another broker are with the sales, and exchanged money with the deposits, none of it a gain', async () => {
  const money = { instrumentId: null, instrumentName: null, ticker: null, quantity: null, price: null } as const
  backend.transactions = [
    accountTransaction({ id: 't7', type: 'TRANSFER_OUT', convertedAmount: '500.00' }),
    accountTransaction({ id: 't6', type: 'CONVERSION_IN', convertedAmount: '99.00', ...money }),
    accountTransaction({ id: 't5', type: 'CONVERSION_OUT', convertedAmount: '100.00', ...money }),
  ]
  open(page)
  await loaded()
  await userEvent.click(main().getByRole('button', { name: 'Sold' }))

  expect(main().getByRole('listitem')).toHaveTextContent(/Moved out 10/)
  expect(main().getByText('+500.00')).not.toHaveClass('text-profit')

  await userEvent.click(main().getByRole('button', { name: 'Money in and out' }))
  expect(main().getAllByRole('listitem')).toHaveLength(2)
  expect(main().getByText('Exchanged, received')).toBeInTheDocument()
  expect(main().getByText(/^.100\.00$/)).not.toHaveClass('text-profit')
})

test('a trade opens with its details, and a deposit has none', async () => {
  backend.positions = [instrumentPosition({ instrumentId: 'n2', name: 'Gone', transactions: [transaction({ id: 't4', type: 'SELL' })] })]
  open(page)
  await loaded()
  expect((await main().findByText('Deposit')).closest('a')).toBeNull()
  await userEvent.click(main().getByRole('link', { name: /^Gone Sold 10/ }))

  expect(await screen.findByRole('dialog', { name: 'Sold 10' })).toBeInTheDocument()
})

test('the stock page leads back to the same place in the list', async () => {
  backend.transactions = Array.from({ length: 60 }, (_, index) =>
    accountTransaction({ id: `t${index}`, instrumentId: 'n2', instrumentName: `Company ${index}` }),
  )
  backend.positions = [
    instrumentPosition({ instrumentId: 'n2', name: 'Company 55', transactions: [transaction({ id: 't55' })] }),
  ]
  const scrollTo = vi.spyOn(window, 'scrollTo')
  open(`${page}?find=company`)
  await loaded()
  await userEvent.click(await main().findByRole('button', { name: 'Show 10 more' }))
  window.scrollY = 1234
  fireEvent.scroll(window)
  await userEvent.click(main().getByRole('link', { name: /^Company 55 / }))
  await userEvent.click(within(await screen.findByRole('dialog')).getByRole('link', { name: /^Open/ }))

  const back = await main().findByRole('link', { name: 'Transactions' })
  expect(back).toHaveAttribute('href', `${page}?find=company`)
  window.scrollY = 0
  await userEvent.click(back)

  // As long as it was, and where it was
  expect(await main().findByRole('link', { name: /^Company 59 / })).toBeInTheDocument()
  expect(scrollTo).toHaveBeenLastCalledWith(0, 1234)
})
