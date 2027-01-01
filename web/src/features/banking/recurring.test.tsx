import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { open } from '@/test/app'
import { backend, bankAccount, recurringPayment } from '@/test/backend'
import { fact } from '@/test/facts'

const page = '/banking/recurring'
const panel = async (name: string) => within(await screen.findByRole('region', { name }))

beforeEach(() => {
  backend.bankAccounts = [bankAccount()]
  vi.useFakeTimers({ toFake: ['Date'], now: new Date('2025-12-20T12:00:00') })
})

afterEach(() => {
  vi.useRealTimers()
})

test('subscriptions and bills say what they cost, when they come next and which got dearer', async () => {
  backend.recurring = [
    recurringPayment({ before: '49.00', changedOn: '2025-09-30' }),
    recurringPayment({ transactionId: 'r2', payee: 'Power', categoryCode: 'BILLS', amount: '106.67', varies: true, perYear: '1280.00', nextDate: '2025-12-18' }),
    recurringPayment({ transactionId: 'r3', payee: 'Gym', active: false, lastDate: '2025-07-01' }),
  ]
  open(page)

  const table = within(await screen.findByRole('table'))
  expect(fact('A year')).toHaveTextContent('2,000.00')
  expect(fact('A month')).toHaveTextContent('166.67')
  const netflix = table.getByRole('row', { name: /^Netflix/ })
  expect(netflix).toHaveTextContent('was 49.00')
  expect(netflix).toHaveTextContent('720.00')
  const power = table.getByRole('row', { name: /^Power/ })
  expect(power).toHaveTextContent('Expected around 18 Dec')
  expect(power).toHaveTextContent('~106.67')
  expect(table.queryByText('Gym')).not.toBeInTheDocument()

  expect((await panel('Netflix')).getByText(/^The price went up by 11.00 on 30 Sept?/)).toHaveTextContent("That's 132.00 more a year.")
  expect((await panel('No longer paid')).getByRole('listitem')).toHaveTextContent(/^Gym Last paid 1 Jul/)
})

test('only bills or only subscriptions can be shown', async () => {
  backend.recurring = [recurringPayment(), recurringPayment({ transactionId: 'r2', payee: 'Power', categoryCode: 'BILLS' })]
  open(page)
  await userEvent.click(await screen.findByRole('button', { name: 'Bills' }))

  const table = within(screen.getByRole('table'))
  expect(table.getByRole('button', { name: /^Power/ })).toBeInTheDocument()
  expect(table.queryByRole('button', { name: /^Netflix/ })).not.toBeInTheDocument()
})

test('a payment that is not recurring can be hidden and shown again', async () => {
  backend.recurring = [recurringPayment()]
  open(page)
  await userEvent.click(await screen.findByRole('button', { name: /^Netflix/ }))
  await userEvent.click(screen.getByRole('button', { name: 'Not recurring' }))

  const hidden = await panel('Not recurring')
  expect(screen.queryByRole('table')).not.toBeInTheDocument()
  await userEvent.click(hidden.getByRole('button', { name: 'Show again' }))

  expect(await screen.findByRole('button', { name: /^Netflix/ })).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Show again' })).not.toBeInTheDocument()
})

test('Banking says nothing about them until some are found', async () => {
  open('/banking')
  await screen.findByRole('region', { name: 'Where it went' })
  expect(screen.queryByRole('region', { name: 'Coming up' })).not.toBeInTheDocument()

  // It has no tab of its own yet, but its address works
  expect(within(screen.getByRole('navigation', { name: 'Banking' })).queryByRole('link', { name: 'Recurring' })).not.toBeInTheDocument()
})

test('without any the page says when they would show up', async () => {
  open(page)

  expect(await screen.findByText(/No subscriptions or bills found/)).toBeInTheDocument()
})
