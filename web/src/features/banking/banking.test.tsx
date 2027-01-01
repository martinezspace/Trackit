import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { setLanguage } from '@/i18n'
import { open } from '@/test/app'
import { backend, bankAccount, bankTransaction, categorised, statementImport } from '@/test/backend'
import { fact } from '@/test/facts'

const csv = new File(['made up'], 'historia.csv')

test('without accounts, the page offers importing a statement', async () => {
  open('/banking')

  expect(await screen.findByRole('heading', { name: 'No bank accounts yet' })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('link', { name: 'Import statement' }))
  expect(await screen.findByRole('dialog', { name: 'Import a bank statement' })).toBeInTheDocument()
})

const month = '/banking?month=2026-02'
const transactions = '/banking/transactions?month=2026-02'
const main = () => within(screen.getByRole('main'))

const februaryAndJanuary = () => [
  categorised('SALARY', { id: 'salary', direction: 'INBOUND', amount: '5000.00', bookingDate: '2026-02-10', merchantName: 'Firma Testowa' }),
  categorised('GROCERIES', { id: 'shop', amount: '300.00', bookingDate: '2026-02-12', merchantName: 'Sklep Testowy' }),
  categorised('EATING_OUT', { id: 'cafe', amount: '200.00', bookingDate: '2026-02-14', merchantName: 'Kawiarnia' }),
  categorised('INVESTING', { id: 'broker', amount: '1000.00', bookingDate: '2026-02-15', merchantName: 'Dom Maklerski' }),
  categorised('OWN_TRANSFER', { id: 'own', amount: '700.00', bookingDate: '2026-02-16' }),
  categorised('GROCERIES', { id: 'january', amount: '300.00', bookingDate: '2026-01-20', merchantName: 'Piekarnia' }),
]

test("the month's totals leave out investing and moving between own accounts", async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = februaryAndJanuary()
  open(month)

  expect(await main().findByText('+66.7%')).toBeInTheDocument()
  expect(main().getByRole('heading', { level: 1 }).nextElementSibling).toHaveTextContent('500.00')
  expect(fact('Income')).toHaveTextContent('5,000.00')
  expect(fact('Saved')).toHaveTextContent('4,500.00 90.0% of income')
  expect(fact('Invested')).toHaveTextContent('1,000.00')
  expect(backend.summaryRequests).toContainEqual({ accountIds: [], from: '2026-02-01', to: '2026-02-28', currency: 'PLN' })
  // And the month before, to compare with
  expect(backend.summaryRequests).toContainEqual({ accountIds: [], from: '2026-01-01', to: '2026-01-31', currency: 'PLN' })
})

test('spending is split into categories, and each opens its transactions', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = februaryAndJanuary()
  open(month)

  const categories = within(await screen.findByRole('region', { name: 'Categories' }))
  expect(await categories.findByRole('link', { name: 'Eating out 200.00 40.0%' })).toBeInTheDocument()
  await userEvent.click(categories.getByRole('link', { name: 'Groceries 300.00 60.0%' }))

  expect(await main().findByRole('link', { name: /^Sklep Testowy/ })).toBeInTheDocument()
  expect(main().queryByRole('link', { name: /^Kawiarnia/ })).not.toBeInTheDocument()
  await userEvent.click(main().getByRole('button', { name: 'Groceries: show every category' }))
  expect(await main().findByRole('link', { name: /^Kawiarnia/ })).toBeInTheDocument()
})

test('the circle and the categories can show where the income came from', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = februaryAndJanuary()
  open(month)
  const spending = within(await screen.findByRole('region', { name: 'Where it went' }))
  await userEvent.click(spending.getByRole('button', { name: 'Income' }))

  expect(await screen.findByRole('region', { name: 'Where it came from' })).toHaveTextContent('Salary')
  const categories = within(screen.getByRole('region', { name: 'Categories' }))
  expect(categories.getByRole('link', { name: 'Salary 5,000.00 100.0%' })).toBeInTheDocument()
  expect(categories.queryByRole('link', { name: /^Groceries/ })).not.toBeInTheDocument()
})

test.each(['OUTBOUND', 'INBOUND'])('family and friends is among the first categories for money going %s', async (direction) => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = [bankTransaction({ id: 'one', direction, bookingDate: '2026-02-12' })]
  open('/banking/transactions/one?month=2026-02')

  const picker = within(await screen.findByRole('group', { name: 'Category' }))
  expect(await picker.findByRole('radio', { name: 'Family and friends' })).toBeInTheDocument()
  // The unlikely ones wait until they're asked for
  expect(picker.queryByRole('radio', { name: 'Bank fees' })).not.toBeInTheDocument()
  await userEvent.click(picker.getByRole('button', { name: 'More' }))
  expect(picker.getByRole('radio', { name: 'Bank fees' })).toBeInTheDocument()
})

test('a transaction can get another category, remembered for its shop', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = februaryAndJanuary()
  open(month)

  const latest = within(await screen.findByRole('region', { name: 'Latest' }))
  await userEvent.click(await latest.findByRole('link', { name: /^Kawiarnia/ }))
  const panel = within(await screen.findByRole('dialog', { name: 'Kawiarnia' }))
  await userEvent.click(await panel.findByRole('radio', { name: 'Groceries' }))
  expect(panel.getByRole('switch', { name: 'Do the same for Kawiarnia from now on' })).toBeChecked()
  await userEvent.click(panel.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.transactionChanges).toEqual([
    { id: 'cafe', body: { categoryId: 'cat-GROCERIES', rememberForMerchant: true, notes: '' } },
  ])
})

test('transactions without a category, from any month, are sorted a group at a time, the largest first', async () => {
  backend.bankAccounts = [bankAccount()]
  const card = 'DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 9.99 PLN SKLEP MERKUS Gdynia'
  backend.bankTransactions = [
    ...februaryAndJanuary(),
    bankTransaction({ id: 'jan', bookingDate: '2026-02-20', merchantName: 'Jan Testowy', counterpartyAccount: "'99 1090 0000 0000 0000 0000 0001" }),
    ...['2026-02-18', '2026-01-11', '2025-12-02', '2025-06-01'].map((bookingDate, i) =>
      bankTransaction({ id: `shop-${i}`, bookingDate, description: card, payee: 'SKLEP MERKUS' }),
    ),
  ]
  open(month)

  await userEvent.click(await within(await screen.findByRole('region', { name: 'Categories' })).findByRole('link', { name: /^No category/ }))
  const window = within(await screen.findByRole('dialog', { name: 'Sort 5 transactions' }))
  expect(await window.findByText('Group 1 of 2')).toBeInTheDocument()
  expect(window.getByText('SKLEP MERKUS')).toBeInTheDocument()
  expect(window.getByText('4 transactions')).toBeInTheDocument()
  expect(window.getByText(card)).toBeInTheDocument()
  expect(window.getByText('and 1 more')).toBeInTheDocument()
  // A group is always remembered, so there's nothing to switch
  expect(window.getByText('This sorts all 4, and every new one with SKLEP MERKUS.')).toBeInTheDocument()
  expect(window.queryByRole('switch')).not.toBeInTheDocument()

  await userEvent.click(window.getByRole('radio', { name: 'Groceries' }))
  await userEvent.click(window.getByRole('button', { name: 'Next group' }))

  expect(await window.findByText('Jan Testowy')).toBeInTheDocument()
  expect(window.getByText('Group 2 of 2')).toBeInTheDocument()
  expect(backend.transactionChanges).toEqual([
    { id: 'shop-0', body: { categoryId: 'cat-GROCERIES', rememberForMerchant: true } },
  ])
  expect(window.getByRole('switch', { name: 'Do the same for account ·· 0001 from now on' })).toBeChecked()
  await userEvent.click(window.getByRole('button', { name: 'Skip' }))
  expect(window.getByText("You've skipped the rest. They stay here for later.")).toBeInTheDocument()
})

test('a category of your own can be made while choosing one', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = [bankTransaction({ id: 'gift', direction: 'INBOUND', amount: '500.00', bookingDate: '2026-02-03', merchantName: 'Mama' })]
  open('/banking/transactions/gift?month=2026-02')

  const panel = within(await screen.findByRole('dialog', { name: 'Mama' }))
  await userEvent.click(await panel.findByRole('button', { name: 'New one' }))
  await userEvent.type(panel.getByLabelText('Name of the new category'), 'Parents')
  expect(panel.getByRole('checkbox', { name: "It's for income" })).toBeChecked()
  await userEvent.click(panel.getByRole('button', { name: 'Add category' }))

  await waitFor(() => expect(panel.getByRole('radio', { name: 'Parents' })).toBeChecked())
  await userEvent.click(panel.getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(backend.transactionChanges).toHaveLength(1))
  expect(backend.transactionChanges[0]!.body).toMatchObject({ categoryId: 'own-1' })
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(await main().findByRole('link', { name: /^Mama Parents/ })).toHaveTextContent('+500.00')
})

test('the transactions of the month are grouped by day, and a long list loads more on request', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = Array.from({ length: 60 }, (_, i) =>
    bankTransaction({ id: `bt-${i}`, description: `Wpis ${i}`, bookingDate: i < 30 ? '2026-02-04' : '2026-02-03' }),
  )
  open(transactions)
  expect(await main().findByRole('region', { name: /4 Feb/ })).toBeInTheDocument()
  expect(main().getAllByRole('link', { name: /^Wpis/ })).toHaveLength(50)

  await userEvent.click(main().getByRole('button', { name: 'Show more (10 left)' }))

  expect(await main().findByRole('link', { name: /^Wpis 59/ })).toBeInTheDocument()
  expect(main().queryByRole('button', { name: /Show more/ })).not.toBeInTheDocument()
})

test('the list can be only what came in, and the choice stays while one is open', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = februaryAndJanuary()
  open(transactions)
  await main().findByRole('link', { name: /^Kawiarnia/ })
  await userEvent.click(main().getByRole('button', { name: 'Income' }))

  await waitFor(() => expect(main().queryByRole('link', { name: /^Kawiarnia/ })).not.toBeInTheDocument())
  await userEvent.click(main().getByRole('link', { name: /^Firma Testowa/ }))
  await userEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Close' }))
  expect(await main().findByRole('button', { name: 'Income' })).toHaveAttribute('aria-pressed', 'true')
  expect(main().queryByRole('link', { name: /^Kawiarnia/ })).not.toBeInTheDocument()
})

test('searching looks through every month', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = februaryAndJanuary()
  open(transactions)
  await main().findByRole('link', { name: /^Kawiarnia/ })

  await userEvent.type(main().getByRole('searchbox', { name: 'Search transactions' }), 'piekarnia')

  expect(await main().findByRole('link', { name: /^Piekarnia/ })).toBeInTheDocument()
  expect(main().queryByRole('link', { name: /^Kawiarnia/ })).not.toBeInTheDocument()
  expect(main().getByText('From any time')).toBeInTheDocument()
})

test('the arrows move a month at a time, and a whole year can be shown', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.bankTransactions = februaryAndJanuary()
  open(month)
  const spent = () => main().getByRole('heading', { level: 1 }).nextElementSibling
  expect(await main().findByRole('heading', { name: /^Spent in February/ })).toBeInTheDocument()

  await userEvent.click(main().getByRole('link', { name: 'Month before' }))

  expect(await main().findByRole('heading', { name: /^Spent in January/ })).toBeInTheDocument()
  await waitFor(() => expect(spent()).toHaveTextContent('300.00'))
  await userEvent.click(main().getByRole('button', { name: 'Year' }))

  expect(await main().findByRole('heading', { name: 'Spent in 2026, PLN' })).toBeInTheDocument()
  await waitFor(() => expect(spent()).toHaveTextContent('800.00'))
  expect(backend.summaryRequests).toContainEqual({ accountIds: [], from: '2026-01-01', to: '2026-12-31', currency: 'PLN' })
})

test('the menu lists open bank accounts, and one chosen there is the only one counted', async () => {
  backend.bankAccounts = [
    bankAccount(),
    bankAccount({ id: 'bank-2', name: 'Savings', displayName: 'Savings', currentBalance: '20.50' }),
    bankAccount({ id: 'old', name: 'Old', displayName: 'Old', active: false, closedOn: '2025-01-01' }),
  ]
  open(month)

  expect(await screen.findByRole('checkbox', { name: 'Include Savings' })).toBeChecked()
  expect(screen.queryByRole('checkbox', { name: 'Include Old' })).not.toBeInTheDocument()
  expect(await screen.findByRole('link', { name: /All accounts.*1,171/ })).toHaveAttribute('aria-current', 'true')

  await userEvent.click(screen.getByRole('link', { name: /^Savings/ }))

  // An account on its own has more to say
  expect(await screen.findByRole('region', { name: 'Balance' })).toHaveTextContent('20.50 PLN')
  expect(screen.getByRole('region', { name: 'This account' })).toBeInTheDocument()
  await waitFor(() => expect(backend.summaryRequests.at(-1)?.accountIds).toEqual(['bank-2']))
  expect(screen.getByRole('checkbox', { name: 'Include Erste PLN ··2874' })).not.toBeChecked()
})

test("a card comes last, and its unknown balance says why", async () => {
  backend.bankAccounts = [
    bankAccount({ id: 'card', name: 'A card', displayName: 'A card', accountType: 'CREDIT', currentBalance: null, balanceUpdatedAt: null }),
    bankAccount({ name: 'Zloty', displayName: 'Zloty' }),
  ]
  open('/banking')

  const boxes = await screen.findAllByRole('checkbox', { name: /^Include/ })
  expect(boxes.map((box) => box.getAttribute('aria-label'))).toEqual(['Include Zloty', 'Include A card'])
  await userEvent.click(screen.getByRole('link', { name: /^A card/ }))
  expect(await screen.findByText(/A card's statement doesn't say how much it owes/)).toBeInTheDocument()
})

test('a closed account leaves the menu, and deleting one needs its name typed', async () => {
  backend.bankAccounts = [bankAccount(), bankAccount({ id: 'bank-2', name: 'Savings', displayName: 'Savings' })]
  open('/banking/accounts/bank-2/edit')

  const window = await screen.findByRole('dialog', { name: 'Edit account' })
  await userEvent.click(await within(window).findByRole('button', { name: 'Delete account' }))
  const remove = within(window).getByRole('button', { name: 'Delete account' })
  expect(remove).toBeDisabled()
  await userEvent.type(within(window).getByLabelText('Type Savings to confirm'), 'Savings')
  expect(remove).toBeEnabled()

  await userEvent.click(within(window).getByRole('button', { name: 'Close account' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.accountActions).toEqual(['close bank-2'])
  expect(screen.getByRole('status')).toHaveTextContent('Savings was closed.')
  await waitFor(() => expect(screen.queryByRole('checkbox', { name: 'Include Savings' })).not.toBeInTheDocument())
})

test('an imported statement says what it added, and leads to its account', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.statementResult = statementImport({ newCount: 3, duplicateCount: 2 })
  open('/banking/import')

  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  const result = await screen.findByRole('region', { name: 'What was imported' })
  expect(result).toHaveTextContent('historia.csv, added to Erste PLN ··2874')
  expect(result).toHaveTextContent('Added3')
  expect(result).toHaveTextContent('Already there2')
  expect(result).toHaveTextContent('All follow from the amounts')
  expect(backend.statementUploads).toEqual([''])

  await userEvent.click(screen.getByRole('button', { name: 'Done' }))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(await screen.findByRole('link', { name: /Erste PLN ··2874/ })).toHaveAttribute('aria-current', 'true')
})

test('a file with several accounts says what each one got', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.statementResult = [
    statementImport({ accountName: 'mBank PLN ··5387', pendingCount: 2 }),
    statementImport({ id: 'statement-2', accountId: 'bank-2', accountName: 'mBank EUR ··9999', newCount: 1 }),
  ]
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  const [first, second] = await screen.findAllByRole('region', { name: 'What was imported' })
  expect(first).toHaveTextContent('added to mBank PLN ··5387')
  expect(first).toHaveTextContent('Not settled yet')
  expect(second).toHaveTextContent('added to mBank EUR ··9999')
  expect(second).not.toHaveTextContent('Not settled yet')
})

test("which account it is, is asked only when the file doesn't say", async () => {
  backend.whichAccount = [{ id: 'bank-1', name: 'PKO PLN' }]
  backend.statementResult = statementImport({ accountName: 'PKO PLN' })
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  const question = await screen.findByRole('group', { name: 'Which account is it?' })
  expect(screen.getByRole('button', { name: 'Import here' })).toBeDisabled()
  await userEvent.click(within(question).getByRole('radio', { name: 'PKO PLN' }))
  await userEvent.click(screen.getByRole('button', { name: 'Import here' }))

  expect(await screen.findByRole('region', { name: 'What was imported' })).toHaveTextContent('added to PKO PLN')
  expect(backend.statementUploads).toEqual(['', '?accountId=bank-1'])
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

test("a file from a bank TrackOwn doesn't know is imported into a new account by its columns", async () => {
  backend.unknownBank = true
  backend.statementResult = statementImport({ format: 'OTHER', accountName: 'Sparkasse', newCount: 1 })
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  const result = await screen.findByRole('region', { name: 'What will be added' })
  expect(result).toHaveTextContent('Shop')
  expect(result).toHaveTextContent('−50.00 EUR')
  expect(screen.getByRole('button', { name: 'Import 1 transaction' })).toBeDisabled()
  await userEvent.type(screen.getByLabelText('Name of the new account'), 'Sparkasse')
  await userEvent.click(screen.getByRole('button', { name: 'Import 1 transaction' }))

  expect(await screen.findByText(/added to Sparkasse/)).toBeInTheDocument()
  expect(backend.matches.at(-1)).toMatchObject({ path: 'bank import', query: '?currency=EUR', accountName: 'Sparkasse' })
})

test('a matched file can go into an account the user already has', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.unknownBank = true
  backend.statementResult = statementImport({ format: 'OTHER' })
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)
  await userEvent.click(within(await screen.findByRole('group', { name: 'Which account is it from?' })).getAllByRole('radio')[0]!)

  // What fits the account's currency can differ, so it's tried again for that account
  await waitFor(() => expect(backend.matches.at(-1)?.query).toBe('?accountId=bank-1'))
  await userEvent.click(await screen.findByRole('button', { name: 'Import 1 transaction' }))
  await waitFor(() => expect(backend.matches.at(-1)).toMatchObject({ path: 'bank import', query: '?accountId=bank-1', accountName: null }))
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
    failureReason: "None of the file's rows could be read",
  })
  open('/banking/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), csv)

  expect(await screen.findByRole('alert')).toHaveTextContent(
    "historia.csv wasn't imported. None of the file's rows could be read",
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

test('deleting an account says so on the page it leads back to', async () => {
  backend.bankAccounts = [bankAccount(), bankAccount({ id: 'bank-2', name: 'Savings', displayName: 'Savings' })]
  open('/banking/accounts/bank-2/edit')

  const window = await screen.findByRole('dialog', { name: 'Edit account' })
  await userEvent.click(await within(window).findByRole('button', { name: 'Delete account' }))
  await userEvent.type(within(window).getByLabelText('Type Savings to confirm'), 'Savings')
  await userEvent.click(within(window).getByRole('button', { name: 'Delete account' }))

  expect(await screen.findByRole('status')).toHaveTextContent('Savings was deleted, with its transactions.')
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(screen.queryByText("This account doesn't exist.")).not.toBeInTheDocument()
})

test('the savings rate shows the whole year of the month chosen, and choosing another month only moves the highlight', async () => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-03-15T12:00:00'))
  try {
    backend.bankAccounts = [bankAccount()]
    backend.bankTransactions = februaryAndJanuary()
    open('/banking/budget?month=2026-02')

    const bars = await screen.findByRole('list', { name: 'Savings rate' })
    expect(within(bars).getAllByRole('link').map((link) => link.getAttribute('aria-label')?.split(':')[0])).toEqual([
      'January 2026',
      'February 2026',
      'March 2026',
    ])
    // The rest of the year has its place, but nothing to open yet
    expect(within(bars).getAllByRole('listitem', { hidden: true })).toHaveLength(12)
    expect(within(bars).getByRole('link', { name: /^February 2026/ })).toHaveAttribute('aria-current', 'true')

    await userEvent.click(within(bars).getByRole('link', { name: /^January 2026/ }))

    expect(await within(bars).findByRole('link', { name: /^January 2026/, current: true })).toBeInTheDocument()
    expect(within(bars).getAllByRole('link')).toHaveLength(3)
  } finally {
    vi.useRealTimers()
  }
})
