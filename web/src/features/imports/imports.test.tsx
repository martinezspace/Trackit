import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { expect, test } from 'vitest'
import { setLanguage } from '@/i18n'
import { open } from '@/test/app'
import { account, api, backend, finishedImport, server } from '@/test/backend'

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

test("a file of the wrong kind isn't sent", async () => {
  backend.accounts = [account()]
  open('/investments/import')
  const input = await screen.findByLabelText('Choose a file', { selector: 'input' })
  await userEvent.upload(input, new File(['made up'], 'photo.png'), { applyAccept: false })

  expect(screen.getByRole('alert')).toHaveTextContent("This broker's file should end in .xlsx, .xls.")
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

test('rows with the same reason are listed together, in the chosen language', async () => {
  setLanguage('pl')
  backend.accounts = [account()]
  backend.imports = [finishedImport({ skippedCount: 12, failedCount: 1 })]
  backend.issues = [
    ...Array.from({ length: 12 }, (_, index) => ({
      rowNumber: index + 2,
      kind: 'SKIPPED' as const,
      reason: "'Stock lending' isn't supported yet",
    })),
    { rowNumber: 41, kind: 'FAILED', reason: 'A reason nobody translated' },
  ]
  open(result)

  expect(await screen.findByText('„Stock lending” nie jest jeszcze obsługiwane')).toBeInTheDocument()
  expect(screen.getByText('Wiersze 2, 3, 4, 5, 6, 7, 8, 9, 10, 11 i jeszcze 2')).toBeInTheDocument()
  expect(screen.getByText('A reason nobody translated')).toBeInTheDocument()
  expect(screen.getByText('Wiersz 41')).toBeInTheDocument()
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

test("an import that doesn't exist says so", async () => {
  open(result)

  expect(await screen.findByText("This import doesn't exist.")).toBeInTheDocument()
})
