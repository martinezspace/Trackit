import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { backend, bankAccount, categorised, bankTransaction } from '@/test/backend'
import { fact } from '@/test/facts'

const month = '?month=2026-06'
const main = () => within(screen.getByRole('main'))
const openOverview = async () =>
  userEvent.click(within(screen.getByRole('navigation', { name: 'Banking' })).getByRole('link', { name: 'Overview' }))
const spent = () => main().getByRole('heading', { level: 1 }).nextElementSibling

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
  await userEvent.click(await screen.findByRole('link', { name: 'Others paid a part of this' }))

  const window = within(await screen.findByRole('dialog', { name: 'Who paid you back?' }))
  await userEvent.click(await window.findByRole('checkbox', { name: /Jan .*na domek/ }))
  await userEvent.click(window.getByRole('checkbox', { name: /Ewa/ }))
  expect(window.getByText('2,800.00')).toBeInTheDocument()
  expect(window.queryByRole('checkbox', { name: /Firma/ })).not.toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(await main().findByRole('link', { name: /^Domek .*3,200.00 PLN paid back/ })).toBeInTheDocument()
  await userEvent.click(main().getByRole('link', { name: /^Domek/ }))
  expect(await within(await screen.findByRole('dialog', { name: 'Domek' })).findByText('Your part: 2,800.00 PLN')).toBeInTheDocument()
  await userEvent.keyboard('{Escape}')

  await openOverview()
  await waitFor(() => expect(spent()).toHaveTextContent('2,800.00'))
  expect(fact('Income')).toHaveTextContent('8,000.00')
  expect(fact('Saved')).toHaveTextContent('65.0% of income')
})

test('unticking makes the money count by itself again', async () => {
  const house = backend.bankTransactions.find(({ id }) => id === 'house')!
  const jan = backend.bankTransactions.find(({ id }) => id === 'jan')!
  Object.assign(jan, { repays: { id: 'house', title: 'Domek', bookingDate: '2026-06-12' }, kind: 'SPENDING' })
  house.paidBack = [{ currency: 'PLN', amount: '1500.00' }]
  open(`/banking/transactions/house/paid-back${month}`)

  const window = within(await screen.findByRole('dialog', { name: 'Who paid you back?' }))
  const ticked = await window.findByRole('checkbox', { name: /Jan/ })
  expect(ticked).toBeChecked()
  await userEvent.click(ticked)
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(jan.repays).toBeNull()
})

test('money that pays back an expense leads to it, instead of having a category', async () => {
  const jan = backend.bankTransactions.find(({ id }) => id === 'jan')!
  Object.assign(jan, { repays: { id: 'house', title: 'Domek', bookingDate: '2026-06-12' }, kind: 'SPENDING' })
  open('/banking/transactions/jan?month=2026-05')

  const panel = within(await screen.findByRole('dialog', { name: 'Jan' }))
  expect(await panel.findByText(/Pays back a part of Domek/)).toBeInTheDocument()
  expect(panel.queryByRole('group', { name: 'Category' })).not.toBeInTheDocument()
  await userEvent.click(panel.getByRole('link', { name: 'See the expense' }))
  expect(await screen.findByRole('dialog', { name: 'Domek' })).toBeInTheDocument()
})

test('money received in a spending category lowers it, and what is above what was spent there is income', async () => {
  backend.bankTransactions = [
    categorised('SALARY', { id: 'salary', direction: 'INBOUND', amount: '1000.00', bookingDate: '2026-06-10', merchantName: 'Firma' }),
    categorised('EATING_OUT', { id: 'pizza', amount: '100.00', bookingDate: '2026-06-03', merchantName: 'Pizza' }),
    categorised('EATING_OUT', { id: 'ola', direction: 'INBOUND', amount: '30.00', bookingDate: '2026-06-04', merchantName: 'Ola' }),
    categorised('HOUSING', { id: 'gift', amount: '50.00', bookingDate: '2026-06-04', merchantName: 'Kwiaty' }),
    categorised('HOUSING', { id: 'share', direction: 'INBOUND', amount: '3000.00', bookingDate: '2026-06-05', merchantName: 'Jan' }),
  ]
  open(`/banking${month}`)

  await waitFor(() => expect(spent()).toHaveTextContent('70.00'))
  expect(fact('Income')).toHaveTextContent('3,950.00')
  expect(fact('Saved')).toHaveTextContent('98.2% of income')

  await userEvent.click(main().getByRole('button', { name: 'Income' }))
  const housing = within(screen.getByRole('region', { name: 'Categories' })).getByRole('link', { name: /^Housing/ })
  expect(housing).toHaveTextContent('More came back than you spent')
  await userEvent.click(housing)
  await userEvent.click(await main().findByRole('link', { name: /^Jan/ }))
  expect(await screen.findByText(/lowers what you spent in this category/)).toBeInTheDocument()
})

const shared = { id: 'house', title: 'Domek', bookingDate: '2026-06-12', people: 2, currency: 'PLN', amount: '3200.00' }

test('an expense others seem to have paid a part of is asked about, with the likely payments ticked', async () => {
  backend.sharedExpenses = [shared]
  backend.suggestedPayments = ['jan', 'ewa']
  open('/')

  const need = await screen.findByRole('listitem', { name: 'It looks like 2 people paid a part of Domek' })
  expect(need).toHaveTextContent('3,200.00 PLN, 12 Jun 2026')
  await userEvent.click(within(need).getByRole('link', { name: 'Answer' }))

  const window = within(await screen.findByRole('dialog', { name: 'Who paid you back?' }))
  expect(await window.findByRole('checkbox', { name: /Jan/ })).toBeChecked()
  expect(window.getByRole('checkbox', { name: /Ewa/ })).toBeChecked()
  expect(window.getByText('2,800.00')).toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.bankTransactions.filter(({ repays }) => repays?.id === 'house').map(({ id }) => id)).toEqual(['jan', 'ewa'])
  expect(backend.sharedExpenses).toEqual([])
})

test('saying nobody paid ends the question and changes nothing', async () => {
  backend.sharedExpenses = [shared]
  backend.suggestedPayments = ['jan']
  open('/banking/transactions/house/paid-back')
  await userEvent.click(await screen.findByRole('button', { name: 'Nobody did' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.sharedExpenses).toEqual([])
  expect(backend.bankTransactions.every(({ repays }) => repays === null)).toBe(true)
})
