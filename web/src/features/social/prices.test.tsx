import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { inDays } from '@/lib/period'
import { open } from '@/test/app'
import { account, backend, instrument, instrumentPosition, post, profile } from '@/test/backend'

beforeEach(() => {
  backend.profile = profile()
  backend.posts = [post({ tradedOn: inDays(-9) })]
  backend.prices = { novo: [[inDays(-60), '80.00'], [inDays(-10), '100.00'], [inDays(-1), '112.00']] }
})

const openPrice = async () => {
  await userEvent.click(await screen.findByRole('link', { name: 'Open the price of Novo Nordisk' }))
  return within(await screen.findByRole('dialog', { name: 'Novo Nordisk' }))
}

test('a post shows the price and its change since the trade, and opens the whole chart with that day', async () => {
  const router = open('/social')
  const link = await screen.findByRole('link', { name: 'Open the price of Novo Nordisk' })
  expect(link).toHaveTextContent('USD 112.00')
  expect(link).toHaveTextContent('+12.0% since the trade')

  const window = await openPrice()
  expect(await window.findByText(/^The day Ola bought/)).toBeInTheDocument()
  // The newest price before the trade, because that day had none
  expect(window.getByText('USD 100.00')).toBeInTheDocument()
  expect(window.getByText('+40.0%')).toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: '1M' }))
  expect(window.getAllByText('+12.0%')).toHaveLength(1)

  await router.navigate(-1)
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(router.state.location.pathname + router.state.location.search).toBe('/social')
})

test('a share the user has too leads to their own page of it', async () => {
  backend.accounts = [account()]
  backend.instruments = [instrument({ id: 'novo' })]
  backend.positions = [instrumentPosition({ instrumentId: 'novo' })]
  open('/social')
  expect(await (await openPrice()).findByRole('link', { name: 'See it in your portfolio' })).toHaveAttribute(
    'href',
    '/investments/instruments/novo',
  )
})

test('without prices it says so, and there is nothing to open', async () => {
  backend.prices = {}
  open('/social')
  expect(await screen.findByText('There are no prices for this one.')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /^Open the price/ })).not.toBeInTheDocument()
})

test('what an account holds after the trade shows each price when pointed at, and opens it', async () => {
  backend.posts = [
    post({ split: [{ instrumentId: 'novo', name: 'Novo Nordisk', ticker: 'NVO', percentBefore: '0.0', percentAfter: '100.0' }] }),
  ]
  const router = open('/social/posts/post-1')
  const share = await within(await screen.findByRole('region', { name: /after it$/ })).findByRole('link', { name: /^Novo Nordisk/ })

  await userEvent.hover(share)
  expect(await screen.findByText('Last 3 months')).toBeInTheDocument()
  await userEvent.click(share)
  expect(await screen.findByRole('dialog', { name: 'Novo Nordisk' })).toBeInTheDocument()
  expect(router.state.location.search).toBe('?price=novo')
})
