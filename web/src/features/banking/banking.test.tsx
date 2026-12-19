import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { setLanguage } from '@/i18n'
import { open } from '@/test/app'
import { backend, bankAccount, bankTransaction, statementImport } from '@/test/backend'

const csv = new File(['made up'], 'historia.csv')

test('without accounts, the page offers importing a statement', async () => {
  open('/banking')

  expect(await screen.findByRole('heading', { name: 'No bank accounts yet' })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('link', { name: 'Import statement' }))
  expect(await screen.findByRole('dialog', { name: 'Import a bank statement' })).toBeInTheDocument()
})

test('the accounts are listed with their balances, and the first one is shown', async () => {
  backend.bankAccounts = [
    bankAccount(),
    bankAccount({ id: 'bank-2', name: 'Savings', displayName: 'Savings', currency: 'EUR', currentBalance: '20.50' }),
  ]
  backend.bankTransactions = [
    bankTransaction({ id: 'bt-1', merchantName: 'Firma Testowa', description: 'Przelew przychodzący', direction: 'INBOUND', amount: '200.00', bookingDate: '2026-02-05' }),
    bankTransaction({ id: 'bt-2' }),
  ]
  open('/banking')

  const accounts = await screen.findByRole('region', { name: 'Accounts' })
  expect(within(accounts).getByRole('link', { name: /Erste PLN ··2874.*1,150\.00/ })).toHaveAttribute('aria-current', 'true')
  expect(within(accounts).getByRole('link', { name: /Savings.*Current account, EUR.*20\.50/ })).toBeInTheDocument()

  expect(screen.getByText('Balance at the end of 5 Feb 2026')).toBeInTheDocument()
  const transactions = screen.getByRole('region', { name: 'Transactions' })
  const rows = await within(transactions).findAllByRole('listitem')
  expect(rows[0]).toHaveTextContent('Firma Testowa5 Feb 2026 · Przelew przychodzący+200.00 PLN')
  expect(rows[1]).toHaveTextContent('DOP. VISA PŁATNOŚĆ KARTĄ4 Feb 2026−50.00 PLN')
})

test('choosing another account shows its own transactions', async () => {
  backend.bankAccounts = [bankAccount(), bankAccount({ id: 'bank-2', name: 'Savings', displayName: 'Savings' })]
  backend.bankTransactions = [bankTransaction(), bankTransaction({ id: 'bt-9', accountId: 'bank-2', description: 'Odsetki' })]
  open('/banking')

  await userEvent.click(await screen.findByRole('link', { name: /Savings/ }))

  expect(await screen.findByText('Odsetki')).toBeInTheDocument()
  expect(screen.queryByText('DOP. VISA PŁATNOŚĆ KARTĄ')).not.toBeInTheDocument()
})

test('a long list loads more on request', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = Array.from({ length: 60 }, (_, i) => bankTransaction({ id: `bt-${i}`, description: `Wpis ${i}` }))
  open('/banking')
  const transactions = await screen.findByRole('region', { name: 'Transactions' })
  expect(await within(transactions).findAllByRole('listitem')).toHaveLength(50)

  await userEvent.click(within(transactions).getByRole('button', { name: 'Show more' }))

  expect(await within(transactions).findByText('Wpis 59')).toBeInTheDocument()
  expect(within(transactions).queryByRole('button', { name: 'Show more' })).not.toBeInTheDocument()
})

test("a card comes last, and its unknown balance says why", async () => {
  backend.bankAccounts = [
    bankAccount({ id: 'card', name: 'A card', displayName: 'A card', accountType: 'CREDIT', currentBalance: null, balanceUpdatedAt: null }),
    bankAccount({ name: 'Zloty', displayName: 'Zloty' }),
  ]
  open('/banking')

  const links = within(await screen.findByRole('region', { name: 'Accounts' })).getAllByRole('link')
  expect(links.map((link) => link.textContent)).toEqual([expect.stringMatching(/^Zloty/), expect.stringMatching(/^A card.*Credit card, PLN–$/)])
  await userEvent.click(links[1]!)
  expect(await screen.findByText(/A card's statement doesn't say how much it owes/)).toBeInTheDocument()
})

test('an imported statement says what it added, and leads to its account', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.statementResult = statementImport({ newCount: 3, duplicateCount: 2 })
  open('/banking/import')

  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  const result = await screen.findByRole('region', { name: 'What was imported' })
  expect(result).toHaveTextContent('historia.csv, added to Erste PLN ··2874')
  expect(result).toHaveTextContent('New3')
  expect(result).toHaveTextContent('Already there2')
  expect(result).toHaveTextContent('All follow from the amounts')
  expect(backend.statementUploads).toEqual(['ERSTE_CSV'])

  await userEvent.click(screen.getByRole('button', { name: 'Done' }))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(await screen.findByRole('link', { name: /Erste PLN ··2874/ })).toHaveAttribute('aria-current', 'true')
})

test('rows whose balance doesn\'t fit are listed', async () => {
  backend.statementResult = statementImport({ mismatchCount: 2 })
  backend.statementIssues = [
    { rowNumber: 12, kind: 'MISMATCH', reason: "Its balance doesn't follow from the other rows, so a transaction may be missing or misread" },
    { rowNumber: 40, kind: 'MISMATCH', reason: "Its balance doesn't follow from the other rows, so a transaction may be missing or misread" },
  ]
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  expect(await screen.findByText("2 rows don't fit")).toBeInTheDocument()
  const issues = await screen.findByRole('list', { name: 'Rows to look at' })
  expect(within(issues).getAllByRole('listitem')[0]).toHaveTextContent("Row 12: Its balance doesn't follow")
})

test("a file that isn't a statement says why, and another can be chosen", async () => {
  backend.statementResult = statementImport({
    status: 'FAILED',
    accountId: null,
    accountName: null,
    newCount: null,
    duplicateCount: null,
    failedCount: null,
    mismatchCount: null,
    failureReason: "This isn't an Erste statement: its first line doesn't name an account",
  })
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  expect(await screen.findByRole('alert')).toHaveTextContent(
    "historia.csv wasn't imported. This isn't an Erste statement: its first line doesn't name an account",
  )
  await userEvent.click(screen.getByRole('button', { name: 'Import another file' }))
  expect(screen.getByLabelText('Choose a file', { selector: 'input' })).toBeInTheDocument()
})

test('a refused file shows the reason bank-account-service gives, in Polish too', async () => {
  setLanguage('pl')
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Wybierz plik', { selector: 'input' }), csv)

  expect(await screen.findByRole('alert')).toHaveTextContent('Plik jest pusty')
})
