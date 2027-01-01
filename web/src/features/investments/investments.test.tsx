import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, api, backend, finishedImport, performance, portfolioAccount, server } from '@/test/backend'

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

test('an IKE can be at every broker whose IKE files can be read', async () => {
  open('/investments/accounts/new')
  await userEvent.click(screen.getByRole('radio', { name: /^IKE/ }))

  const brokers = within(screen.getByRole('group', { name: 'Where is it?' })).getAllByRole('radio')
  expect(brokers.map((each) => each.closest('label')?.textContent)).toEqual([
    'XTB',
    'mBank',
    'BOSSA',
    'PKO',
    'ING',
    expect.stringMatching(/Treasury bonds/),
    'Another broker',
  ])
  expect(screen.getByRole('link', { name: 'Logos by Elbstream' })).toBeInTheDocument()
})

test('an account at another broker goes on to an import, where its columns are matched', async () => {
  open('/investments/accounts/new')
  await userEvent.click(screen.getByRole('radio', { name: /^Regular account/ }))
  await userEvent.click(screen.getByRole('radio', { name: 'Another broker' }))
  await userEvent.type(screen.getByLabelText("Broker's name"), 'Small Broker')
  await userEvent.click(screen.getByRole('button', { name: 'Add account' }))

  expect(await screen.findByRole('dialog', { name: 'Import investments' })).toBeInTheDocument()
  expect(await screen.findByText(/Any history of transactions from this broker/)).toBeInTheDocument()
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

test('an account can be renamed from its page', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Second' })]
  open('/investments/accounts/a1')
  await userEvent.click(await within(screen.getByRole('main')).findByRole('link', { name: 'Edit account' }))
  const window = await screen.findByRole('dialog', { name: 'Edit account' })
  await userEvent.clear(within(window).getByLabelText('Name'))
  await userEvent.type(within(window).getByLabelText('Name'), '  Long term ')
  await userEvent.click(within(window).getByRole('button', { name: 'Save' }))

  expect(await screen.findByRole('heading', { name: 'Long term' })).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(backend.accounts[0]?.displayName).toBe('Long term')
})

test('a closed account leaves the menu, says when it was closed, and can be reopened', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Second' })]
  backend.portfolio = [portfolioAccount({ accountId: 'a1', performance: performance({ value: '1500.00' }) })]
  open('/investments/accounts/a1')
  await userEvent.click(await within(screen.getByRole('main')).findByRole('link', { name: 'Edit account' }))
  const window = await screen.findByRole('dialog', { name: 'Edit account' })

  expect(await within(window).findByText(/It still holds 1,500\.00/)).toBeInTheDocument()
  await userEvent.click(within(window).getByRole('button', { name: 'Close account' }))

  expect(await screen.findByText(/Closed on 5 Mar 2026\. Its past still counts/)).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /My XTB/ })).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Import' })).not.toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: 'Reopen' }))

  expect(await screen.findByRole('link', { name: /My XTB/ })).toBeInTheDocument()
  expect(screen.queryByText(/Closed on/)).not.toBeInTheDocument()
})

test('a closed account still shows in a period it counts in, leading to its page', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Old one', active: false, closedOn: '2026-02-10' })]
  open('/investments')
  const row = await screen.findByRole('link', { name: 'Old one' })

  expect(row).toHaveAttribute('href', '/investments/accounts/a2')
  expect(screen.getByText('Closed on 10 Feb 2026')).toBeInTheDocument()
  // What it had counts, so the page isn't only about the open one
  expect(screen.getByRole('heading', { name: 'Investments, PLN' })).toBeInTheDocument()
})

test('an account is deleted for good only after typing its name', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Second' })]
  open('/investments/accounts/a1/edit')
  const window = await screen.findByRole('dialog', { name: 'Edit account' })
  await userEvent.click(await within(window).findByRole('button', { name: 'Delete account' }))
  const remove = within(window).getByRole('button', { name: 'Delete account' })

  expect(remove).toBeDisabled()
  await userEvent.type(within(window).getByLabelText('Type My XTB to confirm'), 'My XT')
  expect(remove).toBeDisabled()
  await userEvent.type(within(window).getByLabelText('Type My XTB to confirm'), 'B')
  await userEvent.click(remove)

  expect(await screen.findByRole('heading', { name: 'Second, PLN' })).toBeInTheDocument()
  expect(backend.accounts.map(({ id }) => id)).toEqual(['a2'])
})

test('a closed account can be reopened or deleted from the same window', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Old one', active: false, closedOn: '2026-02-10' })]
  open('/investments/accounts/a2/edit')
  const window = await screen.findByRole('dialog', { name: 'Edit account' })

  expect(await within(window).findByRole('button', { name: 'Delete account' })).toBeInTheDocument()
  expect(within(window).queryByRole('button', { name: 'Close account' })).not.toBeInTheDocument()
  await userEvent.click(within(window).getByRole('button', { name: 'Reopen' }))

  await waitFor(() => expect(backend.accounts[1]?.active).toBe(true))
})

test('with one account chosen, Investments leads to editing it', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Second' })]
  open('/investments?accounts=a1')

  const about = within(await screen.findByRole('region', { name: 'This account' }))
  expect(about.getByRole('link', { name: 'Edit' })).toHaveAttribute('href', '/investments/accounts/a1/edit')
})
