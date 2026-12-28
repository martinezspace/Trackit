import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { open } from '@/test/app'
import { backend, bankAccount, recurringPayment } from '@/test/backend'

const title = 'Subscriptions and bills'

beforeEach(() => {
  backend.bankAccounts = [bankAccount()]
  vi.useFakeTimers({ toFake: ['Date'], now: new Date('2025-12-20T12:00:00') })
})

afterEach(() => {
  vi.useRealTimers()
})

test('Banking shows what subscriptions and bills cost, and a new price', async () => {
  backend.recurring = [
    recurringPayment({ before: '49.00', changedOn: '2025-09-30' }),
    recurringPayment({ transactionId: 'r2', payee: 'Power', categoryCode: 'BILLS', amount: '106.67', varies: true, perYear: '1280.00', nextDate: '2025-12-18' }),
    recurringPayment({ transactionId: 'r3', payee: 'Gym', active: false, lastDate: '2025-07-01' }),
  ]
  open('/banking')
  const panel = within(await screen.findByRole('region', { name: title }))

  expect(panel.getByText('PLN 2,000 a year')).toBeInTheDocument()
  expect(panel.getByText(/PLN 167 a month/)).toBeInTheDocument()
  expect(panel.getByText('Next around 30 Dec')).toBeInTheDocument()
  expect(panel.getByText('Expected around 18 Dec')).toBeInTheDocument()
  expect(panel.getByText('Was 49.00 until 30 Sept 2025')).toBeInTheDocument()
  expect(panel.getByText(/~106.67/)).toBeInTheDocument()
  expect(panel.queryByText('Gym')).not.toBeInTheDocument()

  await userEvent.click(panel.getByRole('link', { name: 'See all 3' }))
  const ended = within(within(await screen.findByRole('dialog', { name: title })).getByRole('region', { name: 'No longer paid' }))
  expect(ended.getByText('Last paid 1 Jul 2025')).toBeInTheDocument()
})

test('a payment that is not recurring can be hidden and shown again', async () => {
  backend.recurring = [recurringPayment()]
  open('/banking/recurring')
  const dialog = within(await screen.findByRole('dialog', { name: title }))
  await userEvent.click(await dialog.findByRole('button', { name: 'Not recurring' }))

  expect(await dialog.findByText(/No subscriptions or bills found/)).toBeInTheDocument()
  await userEvent.click(dialog.getByRole('button', { name: 'Show again' }))

  expect(await dialog.findByRole('listitem', { name: 'Netflix' })).toBeInTheDocument()
  expect(dialog.queryByRole('button', { name: 'Show again' })).not.toBeInTheDocument()
})

test('Banking says nothing about them until some are found', async () => {
  open('/banking')
  await screen.findByRole('region', { name: 'Where it went' })

  expect(screen.queryByRole('region', { name: title })).not.toBeInTheDocument()
})
