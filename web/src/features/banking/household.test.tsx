import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import type { HouseholdPayment } from '@/api/household'
import { open } from '@/test/app'
import { backend, bankAccount, bankTransaction, person } from '@/test/backend'
import { fact } from '@/test/facts'

const adam = () => person({ userId: 'a', handle: 'adam', displayName: 'Adam', partner: 'PARTNER' })

const payment = (changes: Partial<HouseholdPayment>): HouseholdPayment => ({
  id: 'p1',
  paidBy: 'PARTNER',
  mine: false,
  title: 'Lidl',
  date: '2026-12-02',
  amount: '100.00',
  currency: 'PLN',
  categoryCode: 'GROCERIES',
  categoryName: null,
  paidBack: [],
  ...changes,
})

const together = () => {
  backend.people = [adam()]
  backend.bankAccounts = [bankAccount()]
  backend.householdCosts = {
    currency: 'PLN',
    payers: [
      { owner: 'ME', sharing: true, spent: '350.00' },
      { owner: 'PARTNER', sharing: true, spent: '150.00' },
    ],
    categories: [
      { key: 'GROCERIES', code: 'GROCERIES', name: null, amount: '400.00', count: 2 },
      { key: 'own:dog', code: null, name: 'Dog', amount: '100.00', count: 1 },
    ],
  }
  backend.householdPayments = [
    payment({}),
    payment({ id: 'bt-1', paidBy: 'ME', mine: true, title: 'Biedronka', amount: '300.00', date: '2026-12-01' }),
    payment({ id: 'p3', title: 'Vet', categoryCode: null, categoryName: 'Dog', date: '2026-12-01' }),
  ]
}

test('without a partner there is no household view', async () => {
  backend.bankAccounts = [bankAccount()]
  open('/banking?view=household')

  expect(await screen.findByRole('link', { name: 'Import' })).toBeInTheDocument()
  expect(screen.queryByRole('group', { name: 'Whose finances' })).not.toBeInTheDocument()
})

test('the household view shows what both spent, who paid and on what', async () => {
  together()
  open('/banking')

  const [view] = (await screen.findAllByRole('group', { name: 'Whose finances' })).map((group) => within(group))
  await userEvent.click(view!.getByRole('button', { name: 'Household' }))

  expect((await screen.findByRole('heading', { name: /^Spent together in/ })).nextElementSibling).toHaveTextContent('500.00')
  expect(fact('You')).toHaveTextContent('350.00')
  expect(fact('Adam')).toHaveTextContent('150.00')
  const paid = within(screen.getByRole('region', { name: 'Who paid' }))
  expect(paid.getAllByRole('listitem').map((item) => item.textContent)).toEqual(['You 350.00 70.0%', 'Adam 150.00 30.0%'])
  expect(paid.getByText('You paid 200.00 more than Adam.')).toBeInTheDocument()

  const categories = within(screen.getByRole('region', { name: 'Categories' }))
  await userEvent.click(categories.getByRole('link', { name: /^Groceries/ }))
  expect(await within(screen.getByRole('main')).findByText('Lidl')).toBeInTheDocument()
  expect(screen.queryByText('Vet')).not.toBeInTheDocument()
})

test('money back is shown as received, and an expense says what others paid back', async () => {
  together()
  backend.householdPayments = [
    payment({ title: 'Jan', amount: '-40.00' }),
    payment({ id: 'p2', title: 'Booking', amount: '4000.00', currency: 'EUR', paidBack: [{ currency: 'PLN', amount: '1750.00' }] }),
  ]
  open('/banking?view=household')

  const payments = within(await screen.findByRole('region', { name: 'Payments of both' }))
  expect((await payments.findByText('Jan')).closest('li')).toHaveTextContent('+40.00')
  expect(payments.getByText('Booking').closest('li')).toHaveTextContent('1,750.00 PLN paid back')
})

test("only the user's own payments open, where they are kept from the partner", async () => {
  together()
  backend.bankTransactions = [bankTransaction({ id: 'bt-1', merchantName: 'Biedronka' })]
  open('/banking?view=household')

  const payments = within(await screen.findByRole('region', { name: 'Payments of both' }))
  expect(await payments.findByText('Lidl')).toBeInTheDocument()
  expect(payments.queryByRole('link', { name: /Lidl/ })).not.toBeInTheDocument()
  await userEvent.click(payments.getByRole('link', { name: /Biedronka/ }))

  const window = within(await screen.findByRole('dialog', { name: 'Biedronka' }))
  await userEvent.click(await window.findByRole('switch', { name: 'Personal' }))
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(backend.transactionChanges).toEqual([{ id: 'bt-1', body: { notes: '', personal: true } }]))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  // Still the payments of both
  expect(await within(screen.getByRole('main')).findByText('Lidl')).toBeInTheDocument()
})

test('without a partner a transaction has nobody to be kept from', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = [bankTransaction({ id: 'bt-1', merchantName: 'Biedronka' })]
  open('/banking/transactions/bt-1')

  const window = within(await screen.findByRole('dialog', { name: 'Biedronka' }))
  expect(await window.findByRole('button', { name: 'Save' })).toBeInTheDocument()
  expect(window.queryByRole('switch', { name: 'Personal' })).not.toBeInTheDocument()
})

test('it says so when only one of the two shares payments', async () => {
  together()
  backend.householdCosts!.payers[1] = { owner: 'PARTNER', sharing: false, spent: '0.00' }
  open('/banking?view=household')

  expect(await screen.findByText(/Adam doesn't share any payments yet/)).toBeInTheDocument()
  expect(screen.queryByText(/more than Adam/)).not.toBeInTheDocument()
})

test('with no payments shared it leads to choosing what to share', async () => {
  backend.people = [adam()]
  open('/banking?view=household')

  expect(await screen.findByText('Nothing shared here yet')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Choose what you share' })).toHaveAttribute('href', '/settings/household')
})
