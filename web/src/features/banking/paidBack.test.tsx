import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { backend, bankAccount, categorised, bankTransaction } from '@/test/backend'

const month = '?month=2026-06'

// A house in June, with friends' shares in May and July
beforeEach(() => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = [
    categorised('SALARY', { id: 'salary', direction: 'INBOUND', amount: '8000.00', bookingDate: '2026-06-10', merchantName: 'Firma' }),
    categorised('HOUSING', { id: 'house', amount: '6000.00', bookingDate: '2026-06-12', merchantName: 'Domek' }),
    bankTransaction({ id: 'jan', direction: 'INBOUND', amount: '1500.00', bookingDate: '2026-05-20', merchantName: 'Jan', description: 'na domek' }),
    bankTransaction({ id: 'ewa', direction: 'INBOUND', amount: '1700.00', bookingDate: '2026-07-02', merchantName: 'Ewa' }),
  ]
})

test('ticking who paid a part of an expense lowers it in its own month, and leaves nothing as income', async () => {
  open(`/banking/transactions/house${month}`)
  await userEvent.click(await screen.findByRole('link', { name: 'Choose who' }))

  const window = within(await screen.findByRole('dialog', { name: 'Others paid part of this' }))
  await userEvent.click(await window.findByRole('checkbox', { name: /Jan .*na domek/ }))
  await userEvent.click(window.getByRole('checkbox', { name: /Ewa/ }))
  expect(window.getByText('2,800.00 PLN')).toBeInTheDocument()
  expect(window.queryByRole('checkbox', { name: /Firma/ })).not.toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  const transaction = within(await screen.findByRole('dialog', { name: 'Transaction' }))
  expect(await transaction.findByText('3,200.00 PLN paid back')).toBeInTheDocument()
  expect(await transaction.findByText('Your part: 2,800.00 PLN')).toBeInTheDocument()
  const totals = screen.getByLabelText('The month in numbers')
  await waitFor(() => expect(totals).toHaveTextContent('Spent2,800.00'))
  expect(totals).toHaveTextContent('Income8,000.00')
  expect(totals).toHaveTextContent('65.0% of income')
})

test('unticking makes the money count by itself again', async () => {
  const house = backend.bankTransactions.find(({ id }) => id === 'house')!
  const jan = backend.bankTransactions.find(({ id }) => id === 'jan')!
  Object.assign(jan, { repays: { id: 'house', title: 'Domek', bookingDate: '2026-06-12' }, kind: 'SPENDING' })
  house.paidBack = [{ currency: 'PLN', amount: '1500.00' }]
  open(`/banking/transactions/house/paid-back${month}`)

  const window = within(await screen.findByRole('dialog', { name: 'Others paid part of this' }))
  const ticked = await window.findByRole('checkbox', { name: /Jan/ })
  expect(ticked).toBeChecked()
  await userEvent.click(ticked)
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  expect(await screen.findByRole('link', { name: 'Choose who' })).toBeInTheDocument()
  expect(jan.repays).toBeNull()
})

test('money that pays back an expense leads to it, instead of having a category', async () => {
  const jan = backend.bankTransactions.find(({ id }) => id === 'jan')!
  Object.assign(jan, { repays: { id: 'house', title: 'Domek', bookingDate: '2026-06-12' }, kind: 'SPENDING' })
  open('/banking/transactions/jan?month=2026-05')

  const window = within(await screen.findByRole('dialog', { name: 'Transaction' }))
  expect(await window.findByText(/Pays back a part of Domek/)).toBeInTheDocument()
  expect(window.queryByLabelText('Category')).not.toBeInTheDocument()
  await userEvent.click(window.getByRole('link', { name: 'See the expense' }))
  expect(await window.findByText('Others paid part of this')).toBeInTheDocument()
})

test('money received in a spending category lowers it, also below zero, and the window says so', async () => {
  backend.bankTransactions = [
    categorised('EATING_OUT', { id: 'pizza', amount: '100.00', bookingDate: '2026-06-03', merchantName: 'Pizza' }),
    categorised('FAMILY_FRIENDS', { id: 'ola', direction: 'INBOUND', amount: '30.00', bookingDate: '2026-06-04', merchantName: 'Ola' }),
  ]
  open(`/banking${month}`)

  const spending = await screen.findByRole('region', { name: 'Where it went' })
  expect(await within(spending).findByRole('button', { name: /Family and friends/ })).toHaveTextContent('−30.00')
  expect(screen.getByLabelText('The month in numbers')).toHaveTextContent('Spent70.00')
  expect(screen.getByText('No income this month.')).toBeInTheDocument()

  await userEvent.click(await screen.findByRole('link', { name: /Ola/ }))
  expect(await screen.findByText(/lowers what you spent in this category/)).toBeInTheDocument()
})
