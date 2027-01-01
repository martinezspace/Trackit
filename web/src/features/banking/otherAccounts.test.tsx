import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, bankAccount, otherAccount } from '@/test/backend'

beforeEach(() => {
  backend.bankAccounts = [bankAccount()]
})

const openWindow = async () => {
  open('/')
  const need = within(await screen.findByRole('listitem', { name: /your money moves through/ }))
  await userEvent.click(need.getByRole('link', { name: 'Look' }))
  return within(await screen.findByRole('dialog', { name: 'Accounts not in TrackOwn' }))
}

test('Home says when money moves through an account that is missing, with what is known about it', async () => {
  backend.otherAccounts = [otherAccount()]
  const dialog = await openWindow()

  const item = within(dialog.getByRole('listitem', { name: 'PKO BP ·· 1111' }))
  expect(item.getByText('PKO BP ·· 1111, Jan Testowy')).toBeInTheDocument()
  expect(item.getByText('Newest payment: Na wakacje')).toBeInTheDocument()
  expect(item.getByText('3 payments, 2 Nov 2025 to 10 Dec 2025. Sent 3,500.00, received 400.50 PLN')).toBeInTheDocument()
  expect(item.getByRole('link', { name: 'Connect the bank' })).toHaveAttribute('href', '/banking/connect')
})

test('answering about each one leaves nothing to ask', async () => {
  backend.otherAccounts = [
    otherAccount(),
    otherAccount({ number: '50102055581111133333444442', bank: null, name: null }),
  ]
  const dialog = await openWindow()
  await userEvent.click(within(dialog.getByRole('listitem', { name: 'PKO BP ·· 1111' })).getByRole('button', { name: "Mine, but don't add it" }))
  await waitFor(() => expect(dialog.queryByRole('listitem', { name: 'PKO BP ·· 1111' })).not.toBeInTheDocument())
  await userEvent.click(within(dialog.getByRole('listitem', { name: 'Account ·· 4442' })).getByRole('button', { name: 'Not mine' }))

  expect(await dialog.findByText('Nothing left to answer.')).toBeInTheDocument()
  expect(backend.otherAccountAnswers).toEqual([
    { number: '10102010260000042270201111', answer: 'MINE' },
    { number: '50102055581111133333444442', answer: 'NOT_MINE' },
  ])
  await userEvent.click(dialog.getByRole('button', { name: 'Done' }))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test('a broker is asked about only when the user has no account there', async () => {
  backend.accounts = [account(), account({ id: 'a2', brokerName: 'mBank' }), account({ id: 'a3', brokerName: 'Trading 212' })]
  backend.otherAccounts = [
    otherAccount({ number: '1'.repeat(26), kind: 'INVESTING', name: 'XTB SPOLKA AKCYJNA', bank: 'Bank Pekao' }),
    otherAccount({ number: '2'.repeat(26), kind: 'INVESTING', name: 'Jan Testowy', bank: 'mBank' }),
    otherAccount({ number: '5'.repeat(26), kind: 'INVESTING', name: 'Trading Markets Limited', bank: null }),
    otherAccount({ number: '3'.repeat(26), kind: 'INVESTING', name: 'Dom Maklerski BOSSA', bank: null }),
    // The bank is the same as a broker, but this isn't an investment
    otherAccount({ number: '4'.repeat(26), bank: 'mBank' }),
  ]
  const dialog = await openWindow()

  expect(dialog.getAllByRole('listitem').map((item) => item.getAttribute('aria-label'))).toEqual([
    'Account ·· 3333',
    'mBank ·· 4444',
  ])
  const broker = within(dialog.getByRole('listitem', { name: 'Account ·· 3333' }))
  expect(broker.getByRole('link', { name: 'Add the account' })).toHaveAttribute('href', '/investments/accounts/new')
  expect(broker.queryByRole('button', { name: 'Not mine' })).not.toBeInTheDocument()
})
