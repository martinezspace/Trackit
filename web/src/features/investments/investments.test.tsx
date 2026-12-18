import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, api, backend, finishedImport, server } from '@/test/backend'

test('without accounts, the page offers to add the first one', async () => {
  open('/investments')
  await userEvent.click(await screen.findByRole('link', { name: 'Add an account' }))

  expect(screen.getByRole('dialog', { name: 'Add an account' })).toBeInTheDocument()
})

test('only open accounts are listed', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Old one', active: false })]
  open('/investments')

  expect(await screen.findByRole('link', { name: /My XTB/ })).toBeInTheDocument()
  expect(screen.queryByText('Old one')).not.toBeInTheDocument()
})

test('a failed load says so and can be repeated', async () => {
  backend.accounts = [account()]
  server.use(http.get(`${api}/investment-accounts`, () => new HttpResponse(null, { status: 500 }), { once: true }))
  open('/investments')
  await userEvent.click(await screen.findByRole('button', { name: 'Try again' }))

  expect(await screen.findByRole('link', { name: /My XTB/ })).toBeInTheDocument()
})

test('a new account gets a name of its own and leads to its first import', async () => {
  open('/investments/accounts/new')
  await userEvent.click(screen.getByRole('radio', { name: /^IKE/ }))
  await userEvent.click(screen.getByRole('radio', { name: 'XTB' }))
  await userEvent.click(screen.getByRole('button', { name: 'Add account' }))

  expect(await screen.findByRole('dialog', { name: 'Import investments' })).toBeInTheDocument()
  expect(screen.getByRole('radio', { name: /XTB IKE/ })).toBeChecked()
  expect(backend.accounts).toMatchObject([{ brokerName: 'XTB', accountType: 'IKE', currency: 'PLN' }])
})

test('the kind of account comes first and decides which brokers can be read', async () => {
  open('/investments/accounts/new')
  expect(screen.queryByRole('radio', { name: 'XTB' })).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('radio', { name: /^PPK/ }))
  expect(screen.queryByRole('radio', { name: 'XTB' })).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('radio', { name: 'Nationale-Nederlanden' }))
  await userEvent.click(screen.getByRole('button', { name: 'Add account' }))

  await screen.findByRole('dialog', { name: 'Import investments' })
  expect(backend.accounts).toMatchObject([{ accountType: 'PPK' }])
})

test('an account at another broker can be added but not imported into', async () => {
  open('/investments/accounts/new')
  await userEvent.click(screen.getByRole('radio', { name: /^Regular account/ }))
  await userEvent.click(screen.getByRole('radio', { name: 'Another broker' }))
  await userEvent.type(screen.getByLabelText("Broker's name"), 'Small Broker')
  await userEvent.click(screen.getByRole('button', { name: 'Add account' }))
  await userEvent.click(await screen.findByRole('link', { name: 'Past imports' }))

  expect(await screen.findByText('Nothing imported yet.')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Import' })).not.toBeInTheDocument()
})

test("an account's page lists its imports and how they ended", async () => {
  backend.accounts = [account()]
  backend.imports = [
    finishedImport(),
    finishedImport({ id: 'i2', filename: 'wrong.xlsx', status: 'FAILED', newCount: null }),
  ]
  open('/investments/accounts/a1')

  expect(await screen.findByRole('link', { name: /xtb\.xlsx.*12 new transactions/ })).toBeInTheDocument()
  expect(screen.getByRole('link', { name: /wrong\.xlsx.*Not imported/ })).toBeInTheDocument()
})
