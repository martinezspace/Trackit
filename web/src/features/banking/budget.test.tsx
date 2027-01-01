import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import type { Budget, HouseholdBudget } from '@/api/budget'
import { open } from '@/test/app'
import { backend, bankAccount, bankTransaction, person } from '@/test/backend'
import { fact } from '@/test/facts'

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

const page = '/banking/budget'
const panel = async (name: string) => within(await screen.findByRole('region', { name }))

const spent = (id: string, categoryId: string, amount: string, bookingDate = '2026-12-12') =>
  bankTransaction({ id, categoryId, amount, bookingDate })

test("each category shows what's left of its limit, and nothing is listed that wasn't spent on", async () => {
  backend.budget = budget({ startDay: 1, from: '2026-12-01', to: '2026-12-31' })
  backend.bankTransactions = [spent('1', 'cat-GROCERIES', '300.00'), spent('2', 'cat-EATING_OUT', '230.50'), spent('3', 'cat-FEES', '5.00')]
  open('/banking')
  const shown = await panel('Categories')

  expect(await shown.findByText('700.00 left')).toBeInTheDocument()
  const [groceries, eatingOut, fees, ...others] = shown.getAllByRole('listitem')
  expect(groceries).toHaveTextContent(/^Groceries 700.00 left 300.00/)
  expect(eatingOut).toHaveTextContent(/^Eating out 30.50 over 230.50/)
  // Without a limit
  expect(fees).toHaveTextContent(/^Bank fees 5.00/)
  expect(others).toEqual([])
})

test("a budget that doesn't follow the calendar has its own days, and isn't mixed with a month's spending", async () => {
  backend.budget = budget()
  backend.bankTransactions = [spent('1', 'cat-GROCERIES', '450.00'), spent('2', 'cat-FEES', '5.00')]
  open('/banking')
  const [groceries] = await (await panel('Categories')).findAllByRole('listitem')
  await waitFor(() => expect(backend.budgetDays.length).toBeGreaterThan(0))
  expect(groceries).not.toHaveTextContent('left')

  await userEvent.click(within(screen.getByRole('navigation', { name: 'Banking' })).getByRole('link', { name: 'Budget' }))
  const limits = await panel('Limits')
  expect(await limits.findByRole('listitem', { name: 'Groceries' })).toHaveTextContent('700.00 of 1,000 left')
  expect(screen.getByText('10 Dec 2026 – 9 Jan 2027')).toBeInTheDocument()
  expect(fact('Limits')).toHaveTextContent('3,700.00')
  expect(fact('Used')).toHaveTextContent('3,030.50')
  expect(fact('Left')).toHaveTextContent('669.50')
  expect(fact('Days left')).toHaveTextContent('21')
  expect(await (await panel('Without a limit')).findByRole('listitem')).toHaveTextContent(/^Bank fees.*5.00/)
})

const pressing = () =>
  budget({
    limits: [
      ...budget().limits.slice(1),
      { categoryId: 'cat-GROCERIES', limit: '1000.00', spent: '700.00', usuallyLeft: '400.00' },
      { categoryId: 'cat-FEES', limit: '10.00', spent: '9.00', usuallyLeft: null },
    ],
  })

test('Home names the limits that are used up or will be, and leads to the budget', async () => {
  backend.budget = pressing()
  open('/')
  const needs = await panel('Needs you')

  const over = await needs.findByRole('listitem', { name: 'Eating out: over the limit' })
  expect(over).toHaveTextContent('Over by 30.50 PLN')
  expect(needs.getByRole('listitem', { name: 'Groceries: likely over the limit' })).toHaveTextContent(
    '300.00 PLN left until 9 Jan, and about 400.00 PLN more is usually spent',
  )
  expect(needs.getByRole('listitem', { name: 'Bank fees: close to the limit' })).toHaveTextContent('1.00 PLN left until 9 Jan')
  expect(needs.queryByRole('listitem', { name: /^Housing/ })).not.toBeInTheDocument()

  await userEvent.click(within(over).getByRole('link', { name: 'See' }))
  const limits = await panel('Limits')
  expect(limits.getByRole('listitem', { name: 'Groceries' })).toHaveTextContent('300.00 of 1,000 left, usually 400 more by the end')
  expect(limits.getByRole('listitem', { name: 'Eating out' })).toHaveTextContent('30.50 over 200')
})

test.each(['/banking', page])('%s asks for the budget that has most of its days in an earlier month', async (address) => {
  backend.budget = budget()
  open(`${address}?month=2026-10`)

  await waitFor(() => expect(new Set(backend.budgetDays)).toEqual(new Set(['2026-10-16'])))
})

test.each([
  ['a weekly budget', 'an earlier month', '/banking?month=2026-10', 'WEEK' as const],
  ['a budget', 'a year', '/banking?year=2026', 'MONTH' as const],
])('%s isn\'t shown for %s', async (_, _when, address, period) => {
  backend.budget = budget({ period, startDay: 1 })
  backend.bankTransactions = [spent('1', 'cat-GROCERIES', '450.00', '2026-10-12')]
  open(address)
  const shown = await (await panel('Categories')).findByRole('listitem')
  await waitFor(() => expect(backend.budgetDays.length).toBeGreaterThan(0))
  expect(shown).not.toHaveTextContent('left')
})

test('a first budget is offered, set for a week and saved', async () => {
  open(page)
  await userEvent.click(await (await panel('Limits')).findByRole('link', { name: 'Set a budget' }))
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
  open(`${page}/edit`)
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
  open(`${page}/edit`)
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
  open(`${page}?view=household`)

  expect(await (await panel('Limits')).findByRole('listitem', { name: 'Groceries' })).toHaveTextContent('20.00 over 400')
  await userEvent.click(screen.getByRole('link', { name: 'Change the limits' }))
  const dialog = within(await screen.findByRole('dialog', { name: 'Household budget' }))
  // A category only the partner has
  await userEvent.type(await dialog.findByRole('spinbutton', { name: 'Dog' }), '80')
  await userEvent.click(dialog.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(backend.budgetChanges).toHaveLength(1))
  expect(backend.budgetChanges[0]).toEqual({
    period: 'MONTH', startDay: 1, currency: 'EUR', limits: [{ code: 'GROCERIES', amount: 400 }, { name: 'Dog', amount: 80 }],
  })
})
