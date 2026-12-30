import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { expect, test } from 'vitest'
import { setLanguage } from '@/i18n'
import { open } from '@/test/app'
import { account, api, backend, fileMatch, finishedImport, importIssue, importPreview, offeredTrade, performance, portfolioAccount, profile, server } from '@/test/backend'

const result = '/investments/accounts/a1/imports/i1'
const excel = new File(['made up'], 'history.xlsx')

test('a chosen file is sent for the only account, and its result is shown', async () => {
  backend.accounts = [account()]
  open('/investments/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), excel)

  expect(await screen.findByRole('heading', { name: '12 new transactions' })).toBeInTheDocument()
  expect(backend.uploads).toEqual([{ accountId: 'a1', format: 'XTB_STANDARD' }])
})

test('with several accounts, one has to be chosen first', async () => {
  backend.accounts = [account(), account({ id: 'a2', brokerName: 'Trading 212', displayName: 'My Trading' })]
  open('/investments/import')
  expect(await screen.findByText('Choose an account first.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('radio', { name: /My Trading/ }))

  expect(screen.getByText(/The CSV export from Trading 212/)).toBeInTheDocument()
})

test('an IKE at mBank takes both eMakler files, each sent as mBank', async () => {
  backend.accounts = [account({ brokerName: 'mBank', accountType: 'IKE' })]
  open('/investments/import')
  expect(await screen.findByText(/transaction history and its financial history/)).toBeInTheDocument()
  await userEvent.upload(screen.getByLabelText('Choose a file', { selector: 'input' }), new File(['made up'], 'trades.Csv'))

  await screen.findByRole('heading', { name: '12 new transactions' })
  expect(backend.uploads).toEqual([{ accountId: 'a1', format: 'MBANK_STANDARD' }])
})

test.each([
  ['Interactive Brokers', 'INTERACTIVE_BROKERS_STANDARD', /activity statement/],
  ['Revolut', 'REVOLUT_STANDARD', /account statement of your investments/],
  ['DEGIRO', 'DEGIRO_STANDARD', /Account\.csv/],
  ['BOSSA', 'BOSSA_STANDARD', /Import the trades first/],
  ['PKO', 'PKO_STANDARD', /has only trades/],
  ['ING', 'ING_STANDARD', /historiaFinansowa/],
])('a file from %s is sent as its own, and says which file to take', async (brokerName, format, hint) => {
  backend.accounts = [account({ brokerName })]
  open('/investments/import')

  expect(await screen.findByText(hint)).toBeInTheDocument()
  await userEvent.upload(screen.getByLabelText('Choose a file', { selector: 'input' }), new File(['x'], 'file.csv'))
  await waitFor(() => expect(backend.uploads).toEqual([{ accountId: 'a1', format }]))
})

test("another broker's file is imported by the columns the user matches", async () => {
  backend.accounts = [account({ brokerName: 'Small Broker' })]
  open('/investments/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), new File(['x'], 'trades.csv'))

  const result = await screen.findByRole('region', { name: 'What will be added' })
  expect(result).toHaveTextContent('Bought: AAPL')
  expect(result).toHaveTextContent("Row 4: This is a kind of row TrackIt doesn't know")
  expect(result).toHaveTextContent('The file has no deposits')
  expect(screen.getByLabelText('Operation')).toHaveValue('KIND')

  await userEvent.selectOptions(screen.getByLabelText('Total'), 'Amount')
  await waitFor(() => expect(backend.matches).toHaveLength(2))
  await userEvent.selectOptions(screen.getByLabelText('Rebate'), 'Interest')
  await waitFor(() => expect(backend.matches).toHaveLength(3))
  // Amounts are guessed again from the new column, and days stay as they were
  expect(backend.matches.map(({ match }) => match)).toEqual([
    null,
    { sheet: 0, headerRow: 1, columns: { 0: 'DATE', 1: 'KIND', 2: 'AMOUNT' }, words: { Buy: 'BUY' }, dateOrder: 'DAY_FIRST' },
    {
      sheet: 0,
      headerRow: 1,
      columns: { 0: 'DATE', 1: 'KIND' },
      words: { Buy: 'BUY', Rebate: 'INTEREST' },
      dateOrder: 'DAY_FIRST',
      decimalMark: 'COMMA',
    },
  ])

  await userEvent.click(await screen.findByRole('button', { name: 'Import 2 transactions' }))
  expect(await screen.findByRole('heading', { name: '12 new transactions' })).toBeInTheDocument()
  expect(backend.uploads).toEqual([{ accountId: 'a1', format: 'OTHER' }])
  expect(backend.matches.at(-1)).toMatchObject({ path: 'import', match: { columns: { 0: 'DATE', 1: 'KIND' } } })
})

test("a matched file can't be imported until every needed column is chosen", async () => {
  backend.accounts = [account({ brokerName: 'Small Broker' })]
  backend.importPreview = importPreview({ file: fileMatch({ missing: ['DATE', 'AMOUNT'] }), count: 0, rows: [], issueCount: 0, issues: [] })
  open('/investments/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), new File(['x'], 'trades.csv'))

  expect(
    await screen.findByText('Still to choose: the date and the amount, or the number of shares and the price.'),
  ).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Import 0 transactions' })).toBeDisabled()
  await userEvent.click(screen.getByRole('button', { name: 'Choose another file' }))
  expect(screen.getByLabelText('Choose a file', { selector: 'input' })).toBeInTheDocument()
})

test('a file like one matched before shows only what it would add', async () => {
  backend.accounts = [account({ brokerName: 'Small Broker' })]
  backend.importPreview = importPreview({ file: fileMatch({ remembered: true }) })
  open('/investments/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), new File(['x'], 'trades.csv'))

  expect(await screen.findByRole('button', { name: 'Import 2 transactions' })).toBeEnabled()
  expect(screen.getByLabelText('Operation')).not.toBeVisible()
  await userEvent.click(screen.getByText('Change how the file is read'))
  expect(screen.getByLabelText('Operation')).toBeVisible()
})

test("a file of the wrong kind isn't sent", async () => {
  backend.accounts = [account()]
  open('/investments/import')
  const input = await screen.findByLabelText('Choose a file', { selector: 'input' })
  await userEvent.upload(input, new File(['made up'], 'photo.png'), { applyAccept: false })

  expect(screen.getByRole('alert')).toHaveTextContent('This file should end in .xlsx, .xls.')
  expect(backend.uploads).toEqual([])
})

test('a refused file shows why', async () => {
  backend.accounts = [account()]
  server.use(
    http.post(`${api}/import`, () =>
      HttpResponse.json({ error: 'An import is already in progress for this account' }, { status: 400 }),
    ),
  )
  open('/investments/import')
  await userEvent.upload(await screen.findByLabelText('Choose a file', { selector: 'input' }), excel)

  expect(await screen.findByRole('alert')).toHaveTextContent('An import is already in progress for this account')
})

test('a running import turns into its result', async () => {
  backend.accounts = [account()]
  backend.imports = [finishedImport({ status: 'PROCESSING', newCount: null })]
  open(result)
  expect(await screen.findByRole('heading', { name: 'Reading your file' })).toBeInTheDocument()
  backend.imports = [finishedImport({ newCount: 1 })]

  expect(await screen.findByRole('heading', { name: '1 new transaction' }, { timeout: 3000 })).toBeInTheDocument()
})

test('new trades from an import are offered for a post on Social', async () => {
  backend.accounts = [account()]
  backend.profile = profile()
  backend.offeredTrades = [offeredTrade()]
  backend.imports = [finishedImport({ newCount: 1 })]
  open(result)

  const prompt = await screen.findByRole('region', { name: 'Trades to write about' })
  expect(prompt).toHaveTextContent('You bought 1 ASML on 19 Dec 2026')
  await userEvent.click(within(prompt).getByRole('link', { name: 'Write a post' }))

  expect(await screen.findByRole('dialog', { name: 'Write a post' })).toBeInTheDocument()
})

test('an account with nothing left after an import can be closed right there', async () => {
  backend.accounts = [account({ displayName: 'Old one' }), account({ id: 'a2', displayName: 'Second' })]
  backend.portfolio = [portfolioAccount({ accountId: 'a1', performance: performance({ value: '0.00' }), holdings: [] })]
  backend.imports = [finishedImport()]
  open(result)

  expect(await screen.findByRole('heading', { name: 'Nothing is left on Old one' })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Close account' }))

  expect(await screen.findByText(/Closed on 5 Mar 2026\. Its past still counts/)).toBeInTheDocument()
  expect(screen.getByRole('heading', { level: 1, name: 'Old one' })).toBeInTheDocument()
  expect(backend.accounts[0]?.active).toBe(false)
})

test("closing isn't offered while something is left, or when that isn't known", async () => {
  backend.accounts = [account()]
  backend.portfolio = [portfolioAccount({ accountId: 'a1', performance: performance({ value: null }), cash: null, holdings: [] })]
  backend.imports = [finishedImport()]
  open(result)

  await screen.findByRole('heading', { name: '12 new transactions' })
  await waitFor(() => expect(backend.portfolioRequests.some(({ accountIds }) => accountIds.includes('a1'))).toBe(true))
  expect(screen.queryByRole('button', { name: 'Close account' })).not.toBeInTheDocument()
})

test('rows with the same reason are listed together, in the chosen language', async () => {
  setLanguage('pl')
  backend.accounts = [account()]
  backend.imports = [finishedImport({ skippedCount: 12, failedCount: 1 })]
  backend.issues = [
    ...Array.from({ length: 12 }, (_, index) =>
      importIssue({ rowNumber: index + 2, reason: "'Stock lending' isn't supported yet" }),
    ),
    importIssue({ rowNumber: 41, kind: 'FAILED', reason: 'A reason nobody translated' }),
  ]
  open(result)

  expect(await screen.findByText('„Stock lending” nie jest jeszcze obsługiwane')).toBeInTheDocument()
  expect(screen.getByText('Wiersze 2, 3, 4, 5, 6, 7, 8, 9, 10, 11 i jeszcze 2')).toBeInTheDocument()
  expect(screen.getByText('A reason nobody translated')).toBeInTheDocument()
  expect(screen.getByText('Wiersz 41')).toBeInTheDocument()
})

test('rows of an unknown kind and shares that differ from the broker are warned about', async () => {
  backend.accounts = [account()]
  backend.imports = [finishedImport({ unknownCount: 2, mismatchCount: 2 })]
  backend.issues = [
    importIssue({ rowNumber: 7, kind: 'UNKNOWN', reason: "'Stocks/ETF sale' is a kind of row TrackIt doesn't know" }),
    importIssue({ rowNumber: 9, kind: 'UNKNOWN', reason: "'Stocks/ETF sale' is a kind of row TrackIt doesn't know" }),
    importIssue({
      rowNumber: 4,
      kind: 'MISMATCH',
      reason: 'TrackIt holds a different number of these shares than the broker lists',
      instrumentId: 'n1',
      instrumentName: 'Meta',
    }),
    importIssue({ rowNumber: 5, kind: 'MISMATCH', reason: 'The broker lists shares that TrackIt has no record of' }),
  ]
  open(result)

  expect(await screen.findByText(/2 rows are of a kind TrackIt doesn't know\. XTB may have changed its file/))
    .toBeInTheDocument()
  expect(screen.getByText(/2 shares in this account don't match what XTB lists as held/)).toBeInTheDocument()
  expect(await screen.findByText("“Stocks/ETF sale” is a kind of row TrackIt doesn't know")).toBeInTheDocument()
  expect(screen.getByText('Rows 7, 9')).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: "Doesn't match what XTB lists" })).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Meta' })).toHaveAttribute('href', '/investments/instruments/n1?accounts=a1')
  expect(screen.getByText('Row 5 of the open positions')).toBeInTheDocument()
})

test('an import that needs a look says so in the history', async () => {
  backend.accounts = [account()]
  backend.imports = [finishedImport({ mismatchCount: 1 })]
  open('/investments/accounts/a1')

  expect(await screen.findByText('Needs a look')).toBeInTheDocument()
})

test('a file that could not be read shows the reason and no counts', async () => {
  backend.accounts = [account()]
  backend.imports = [
    finishedImport({ status: 'FAILED', newCount: null, failureReason: "This file isn't a valid Excel file" }),
  ]
  open(result)

  expect(await screen.findByText("This file isn't a valid Excel file")).toBeInTheDocument()
  expect(screen.queryByText('Already there')).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Undo this import' })).not.toBeInTheDocument()
})

test('an import is undone only after confirming', async () => {
  backend.accounts = [account()]
  backend.imports = [finishedImport()]
  open(result)
  await userEvent.click(await screen.findByRole('button', { name: 'Undo this import' }))
  await userEvent.click(screen.getByRole('button', { name: 'Keep it' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.imports[0]?.status).toBe('COMPLETED')

  await userEvent.click(screen.getByRole('button', { name: 'Undo this import' }))
  await userEvent.click(screen.getByRole('button', { name: 'Undo import' }))
  expect(await screen.findByRole('heading', { name: 'This import was undone' })).toBeInTheDocument()
})

test('a running import can be stopped, which undoes what it saved', async () => {
  backend.accounts = [account()]
  backend.imports = [finishedImport({ status: 'PROCESSING', newCount: null, savedSoFar: 40 })]
  open(result)
  await userEvent.click(await screen.findByRole('button', { name: 'Stop and undo' }))
  await userEvent.click(screen.getByRole('button', { name: 'Undo import' }))

  expect(await screen.findByRole('heading', { name: 'This import was undone' })).toBeInTheDocument()
  expect(backend.imports[0]?.status).toBe('CANCELLED')
})

test('an import that stopped halfway says what it saved, and can take it out', async () => {
  backend.accounts = [account()]
  backend.imports = [
    finishedImport({ status: 'FAILED', newCount: null, savedSoFar: 3, failureReason: 'Something went wrong on our side' }),
  ]
  open(result)

  expect(await screen.findByText('It had already saved 3 transactions, which count in your account.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Take them out' }))
  expect(screen.getByRole('dialog', { name: 'Take out what it saved?' })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Undo import' }))

  expect(await screen.findByRole('heading', { name: 'This import was undone' })).toBeInTheDocument()
})

test("an import that doesn't exist says so", async () => {
  open(result)

  expect(await screen.findByText("This import doesn't exist.")).toBeInTheDocument()
})
