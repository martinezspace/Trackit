import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { open } from '@/test/app'
import { account, backend, bankAccount, goal, performance, portfolioAccount } from '@/test/backend'
import { chooseDay } from '@/test/day'

beforeEach(() => {
  backend.accounts = [account()]
  backend.portfolio = [portfolioAccount({ performance: performance({ value: '9000.00' }) })]
  backend.bankAccounts = [bankAccount({ id: 'savings', name: 'Savings', displayName: 'Savings', currentBalance: '5000.00' })]
  vi.useFakeTimers({ toFake: ['Date'], now: new Date('2026-12-20T12:00:00') })
})

afterEach(() => {
  vi.useRealTimers()
})

const page = '/banking/budget'

const row = async (name: string) => {
  const item = await screen.findByRole('listitem', { name })
  await waitFor(() => expect(item).not.toHaveTextContent('Loading'))
  return item
}

test('a goal shows how far along it is and what it still takes', async () => {
  backend.goals = [goal({ dueOn: '2027-06-20' })]
  open(page)

  const japan = await row('Japan')
  expect(japan).toHaveTextContent('3,000 of 12,000.')
  expect(japan).toHaveTextContent('25%')
  expect(japan).toHaveTextContent('Put aside 1,505 PLN a month to have it by 20 Jun 2027.')
})

test('a goal in an account follows its balance, at a bank or a broker', async () => {
  backend.goals = [
    goal({ id: 'bank', name: 'Car', accountId: 'savings', accountSource: 'BANK', saved: null }),
    goal({ id: 'broker', name: 'Flat', accountId: account().id, accountSource: 'INVESTMENT', saved: null }),
    goal({ id: 'gone', name: 'Boat', accountId: 'sold', accountSource: 'INVESTMENT', saved: null }),
  ]
  open(page)

  await waitFor(async () => expect(await row('Car')).toHaveTextContent('5,000 of 12,000.'))
  await waitFor(async () => expect(await row('Flat')).toHaveTextContent('9,000 of 12,000.'))
  expect(await row('Boat')).toHaveTextContent('The account it was in is gone.')
})

test('a first goal is offered and added', async () => {
  open(page)
  await userEvent.click(within(await screen.findByRole('region', { name: 'Goals' })).getByRole('link', { name: 'Add a goal' }))
  const dialog = within(await screen.findByRole('dialog', { name: 'Add a goal' }))
  await userEvent.type(await dialog.findByRole('textbox', { name: 'What for?' }), 'Bike')
  await userEvent.type(dialog.getByRole('spinbutton', { name: 'How much it costs, PLN' }), '4000')
  await userEvent.selectOptions(dialog.getByRole('combobox', { name: 'Where is the money for it?' }), 'Savings')
  await userEvent.click(dialog.getByRole('button', { name: 'Add a goal' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.goalChanges).toEqual([
    { action: 'POST', body: { kind: 'NAMED', currency: 'PLN', name: 'Bike', dueOn: null, target: 4000, accountId: 'savings', accountSource: 'BANK' } },
  ])
})

test('a goal can get a day', async () => {
  backend.goals = [goal()]
  open(`${page}/goals/japan`)
  const dialog = within(await screen.findByRole('dialog', { name: 'Japan' }))
  await chooseDay(await dialog.findByLabelText('By when (optional)'), '2027-03-01')
  await userEvent.click(dialog.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(backend.goalChanges.at(-1)?.body).toMatchObject({ dueOn: '2027-03-01', saved: 3000 }))
  // Finding one day among a whole calendar's takes long while other tests run
}, 20_000)

test('there can be only one emergency fund', async () => {
  backend.goals = [goal({ id: 'fund', kind: 'EMERGENCY_FUND', name: null, target: null, months: 6 })]
  open(`${page}/goals/new`)
  const dialog = within(await screen.findByRole('dialog', { name: 'Add a goal' }))

  expect(await dialog.findByRole('radio', { name: /Savings every month/ })).toBeInTheDocument()
  expect(dialog.queryByRole('radio', { name: /Emergency fund/ })).not.toBeInTheDocument()
})

test('what is saved can be typed in again', async () => {
  backend.goals = [goal()]
  open(page)
  await userEvent.click(within(await row('Japan')).getByRole('link'))
  const dialog = within(await screen.findByRole('dialog', { name: 'Japan' }))
  const saved = await dialog.findByRole('spinbutton', { name: 'Saved so far, PLN' })
  await userEvent.clear(saved)
  await userEvent.type(saved, '3500')
  await userEvent.click(dialog.getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(backend.goalChanges.at(-1)).toEqual({
    action: 'PUT japan', body: { kind: 'NAMED', currency: 'PLN', name: 'Japan', dueOn: null, target: 12000, saved: 3500 },
  }))
})

test('a goal can be removed', async () => {
  backend.goals = [goal()]
  open(`${page}/goals/japan`)
  await userEvent.click(await screen.findByRole('button', { name: 'Remove goal' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.goals).toEqual([])
})
