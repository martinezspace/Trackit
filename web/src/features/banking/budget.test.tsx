import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import type { Budget, HouseholdBudget } from '@/api/budget'
import { open } from '@/test/app'
import { backend, bankAccount, bankTransaction, person } from '@/test/backend'

beforeEach(() => {
  backend.bankAccounts = [bankAccount()]
  vi.useFakeTimers({ toFake: ['Date'], now: new Date('2026-12-20T12:00:00') })
})

afterEach(() => {
  vi.useRealTimers()
})

const budget = (changes: Partial<Budget> = {}): Budget => ({
  period: 'MONTH',
  startDay: 10,
  from: '2026-12-10',
  to: '2027-01-09',
  currency: 'PLN',
  limits: [
    { categoryId: 'cat-GROCERIES', limit: '1000.00', spent: '300.00', usuallyLeft: '400.00' },
    { categoryId: 'cat-EATING_OUT', limit: '200.00', spent: '230.50', usuallyLeft: '50.00' },
    { categoryId: 'cat-HOUSING', limit: '2500.00', spent: '2500.00', usuallyLeft: '0.00' },
  ],
  ...changes,
})

const panel = async () => within(await screen.findByRole('region', { name: 'Budget' }))

test('Banking shows how much of each limit is spent, what is over first', async () => {
  backend.budget = budget()
  open('/banking')
  const shown = await panel()

  expect(shown.getByText(/10 Dec – 9 Jan · 21 days left · 3,030.50 of 3,700.00 PLN spent/)).toBeInTheDocument()
  expect(shown.getAllByRole('button').map((button) => button.textContent)).toEqual([
    'Eating out 30.50 over 230.50 of 200.00',
    'Housing 0.00 left 2,500.00 of 2,500.00',
    'Groceries 700.00 left 300.00 of 1,000.00',
  ])
})

test('a limit opens to its payments in the budget\'s own period', async () => {
  backend.budget = budget()
  backend.bankTransactions = [
    bankTransaction({ id: 'in', payee: 'Lidl', bookingDate: '2026-12-10', categoryId: 'cat-GROCERIES' }),
    bankTransaction({ id: 'before', payee: 'Aldi', bookingDate: '2026-12-09', categoryId: 'cat-GROCERIES' }),
  ]
  open('/banking')
  const shown = await panel()
  await userEvent.click(shown.getByRole('button', { name: /Groceries/ }))

  expect(await shown.findByText('Lidl')).toBeInTheDocument()
  expect(shown.queryByText('Aldi')).not.toBeInTheDocument()
})

const pressing = () =>
  budget({
    limits: [
      ...budget().limits.slice(1),
      { categoryId: 'cat-GROCERIES', limit: '1000.00', spent: '700.00', usuallyLeft: '400.00' },
      { categoryId: 'cat-FEES', limit: '10.00', spent: '9.00', usuallyLeft: null },
    ],
  })

test('Banking warns about limits that are used up or will be', async () => {
  backend.budget = pressing()
  open('/banking')

  expect(await screen.findByText('Eating out is over its limit by 30.50 PLN.')).toBeInTheDocument()
  expect(screen.getByText('Groceries has 300.00 PLN left until 9 Jan, and usually about 400.00 PLN more is spent by then.')).toBeInTheDocument()
  expect(screen.getByText('Bank fees has 1.00 PLN left until 9 Jan.')).toBeInTheDocument()
  expect(screen.queryByText(/^Housing has/)).not.toBeInTheDocument()
})

test('the Dashboard warns about them too, and leads to the budget', async () => {
  backend.budget = pressing()
  open('/')

  expect(await screen.findByText('Eating out is over its limit by 30.50 PLN.')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'See the budget' })).toHaveAttribute('href', '/banking')
})

test('an earlier month asks for the budget that has most of its days in it', async () => {
  backend.budget = budget()
  open('/banking?month=2026-10')
  await panel()

  // Notices are about today, whatever the page shows
  await waitFor(() => expect(new Set(backend.budgetDays)).toEqual(new Set([null, '2026-10-16'])))
})

test.each([
  ['a weekly budget', 'an earlier month', '/banking?month=2026-10', 'WEEK' as const],
  ['a budget', 'a year', '/banking?year=2026', 'MONTH' as const],
])('%s isn\'t shown for %s', async (_, _when, address, period) => {
  backend.budget = budget({ period })
  open(address)
  await screen.findByRole('region', { name: 'Where it went' })
  expect(screen.queryByRole('region', { name: 'Budget' })).not.toBeInTheDocument()
})

test('a first budget is offered, set for a week and saved', async () => {
  open('/banking')
  await userEvent.click((await panel()).getByRole('link', { name: 'Set a budget' }))
  const dialog = within(await screen.findByRole('dialog', { name: 'Budget' }))
  await userEvent.click(await dialog.findByRole('button', { name: 'Week' }))
  await userEvent.selectOptions(dialog.getByRole('combobox', { name: 'Starts on' }), 'Friday')
  await userEvent.type(dialog.getByRole('spinbutton', { name: 'Groceries' }), '250.50')
  // Income can't have a limit
  expect(dialog.queryByRole('spinbutton', { name: 'Salary' })).not.toBeInTheDocument()
  await userEvent.click(dialog.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.budgetChanges).toEqual([
    { period: 'WEEK', startDay: 5, currency: 'PLN', limits: [{ categoryId: 'cat-GROCERIES', amount: 250.5 }] },
  ])
})

test('a limit that is emptied is removed, and the others stay', async () => {
  backend.budget = budget()
  open('/banking/budget')
  const dialog = within(await screen.findByRole('dialog', { name: 'Budget' }))
  await userEvent.clear(await dialog.findByRole('spinbutton', { name: 'Eating out' }))
  await userEvent.click(dialog.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(backend.budgetChanges).toHaveLength(1))
  expect(backend.budgetChanges[0]).toMatchObject({
    startDay: 10,
    limits: [{ categoryId: 'cat-GROCERIES', amount: 1000 }, { categoryId: 'cat-HOUSING', amount: 2500 }],
  })
})

test('limits without an exchange rate can\'t be saved over', async () => {
  backend.budget = budget({ limits: [{ categoryId: 'cat-GROCERIES', limit: null, spent: null, usuallyLeft: null }] })
  open('/banking/budget')
  const dialog = within(await screen.findByRole('dialog', { name: 'Budget' }))

  expect(await dialog.findByRole('alert')).toHaveTextContent(/Exchange rates can't be read/)
  expect(dialog.getByRole('button', { name: 'Save' })).toBeDisabled()
})

test('the household has its own budget, in its own currency, that both can change', async () => {
  backend.people = [person({ userId: 'a', handle: 'adam', displayName: 'Adam', partner: 'PARTNER' })]
  backend.householdCosts = {
    currency: 'PLN',
    payers: [{ owner: 'ME', sharing: true, spent: '300.00' }, { owner: 'PARTNER', sharing: true, spent: '100.00' }],
    categories: [{ key: 'own:dog', code: null, name: 'Dog', amount: '100.00', count: 1 }],
  }
  backend.householdBudget = {
    period: 'MONTH', startDay: 1, from: '2026-12-01', to: '2026-12-31', currency: 'EUR',
    limits: [{ key: 'GROCERIES', code: 'GROCERIES', name: null, limit: '400.00', spent: '420.00', usuallyLeft: '10.00' }],
  } satisfies HouseholdBudget
  open('/banking?view=household')

  expect(await screen.findByText('Groceries is over its limit by 20.00 EUR.')).toBeInTheDocument()
  await userEvent.click((await panel()).getByRole('link', { name: 'Change' }))
  const dialog = within(await screen.findByRole('dialog', { name: 'Household budget' }))
  // A category only the partner has
  await userEvent.type(await dialog.findByRole('spinbutton', { name: 'Dog' }), '80')
  await userEvent.click(dialog.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(backend.budgetChanges).toHaveLength(1))
  expect(backend.budgetChanges[0]).toEqual({
    period: 'MONTH', startDay: 1, currency: 'EUR', limits: [{ code: 'GROCERIES', amount: 400 }, { name: 'Dog', amount: 80 }],
  })
})
