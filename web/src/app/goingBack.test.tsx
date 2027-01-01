import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, accountTransaction, backend, instrumentPosition, portfolioAccount } from '@/test/backend'

const main = () => within(screen.getByRole('main'))
const back = (name: string) => main().findByRole('link', { name })

beforeEach(() => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Trading' })]
  backend.portfolio = [portfolioAccount(), portfolioAccount({ accountId: 'a2' })]
  backend.transactions = [accountTransaction()]
  backend.positions = [instrumentPosition()]
})

test('closing a window goes back to the page under it, so that the back button leaves the page', async () => {
  const router = open('/settings/accounts')
  const addressOf = () => router.state.location.pathname
  await userEvent.click(await main().findByRole('link', { name: 'Categories and rules' }))
  await userEvent.click(await main().findByRole('link', { name: 'Add a category' }))
  const window = await screen.findByRole('dialog')
  expect(addressOf()).toBe('/settings/categories/new')
  await userEvent.click(within(window).getByRole('button', { name: 'Cancel' }))
  await waitFor(() => expect(addressOf()).toBe('/settings/categories'))

  await router.navigate(-1)
  await waitFor(() => expect(addressOf()).toBe('/settings/accounts'))
})

test('a window opened by its address leaves the page it belongs to', async () => {
  const router = open('/settings/categories/new')
  await userEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Cancel' }))
  await waitFor(() => expect(router.state.location.pathname).toBe('/settings/categories'))
})

test('a page inside a section leads back to where it was opened, by name, and up when nobody came from anywhere', async () => {
  const router = open('/investments/transactions?accounts=a1')
  await userEvent.click(await main().findByRole('link', { name: /^Some Company Bought/ }))
  await userEvent.click(within(await screen.findByRole('dialog')).getByRole('link', { name: /^Open/ }))

  await userEvent.click(await back('Transactions'))
  await waitFor(() => expect(router.state.location.pathname + router.state.location.search).toBe('/investments/transactions?accounts=a1'))
  // The panel that led there isn't open again
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test('a page opened by its address leads one step up', async () => {
  open('/investments/instruments/n1')
  expect(await back('Investments')).toHaveAttribute('href', '/investments')
})

test('the pages say which accounts they show, and one press shows all of them again', async () => {
  const router = open('/investments?accounts=a1')
  expect(await main().findByRole('button', { name: 'My XTB' })).toBeInTheDocument()
  await userEvent.click(main().getByRole('link', { name: 'Show all accounts' }))
  expect(await main().findByRole('button', { name: 'All accounts' })).toBeInTheDocument()
  expect(router.state.location.search).toBe('')
})
