import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, bankAccount, categories } from '@/test/backend'

test('Settings lists every account, closed ones too, and each opens the window to edit it', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Old one', active: false, closedOn: '2026-02-10' })]
  open('/settings')
  const accounts = await screen.findByRole('region', { name: 'Investment accounts' })

  expect(within(accounts).getByRole('link', { name: /My XTB.*XTB, Regular account/ })).toHaveAttribute(
    'href',
    '/investments/accounts/a1/edit',
  )
  await userEvent.click(within(accounts).getByRole('link', { name: /Old one.*Closed on 10 Feb 2026/ }))

  expect(await screen.findByRole('dialog', { name: 'Edit account' })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Reopen' })).toBeInTheDocument()
})

test('the main currency chosen in Settings is what Investments asks for and shows', async () => {
  backend.accounts = [account()]
  open('/settings')
  await userEvent.click(await screen.findByRole('button', { name: 'EUR' }))

  await userEvent.click(screen.getAllByRole('link', { name: 'Investments' })[0]!)

  expect(await screen.findByRole('heading', { name: 'Investments, EUR' })).toBeInTheDocument()
  expect(backend.portfolioRequests.at(-1)?.currency).toBe('EUR')
})

test('without accounts, Settings says nothing about them', async () => {
  open('/settings')

  expect(await screen.findByRole('heading', { name: 'Returns' })).toBeInTheDocument()
  expect(screen.queryByRole('heading', { name: 'Investment accounts' })).not.toBeInTheDocument()
})

test('a closed bank account is in Settings, and reopening it brings it back to Settings', async () => {
  backend.bankAccounts = [bankAccount(), bankAccount({ id: 'old', name: 'Old', displayName: 'Old', active: false, closedOn: '2026-02-10' })]
  open('/settings')
  const accounts = await screen.findByRole('region', { name: 'Bank accounts' })

  await userEvent.click(within(accounts).getByRole('link', { name: /Old.*Closed on 10 Feb 2026/ }))
  await userEvent.click(await screen.findByRole('button', { name: 'Reopen' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.accountActions).toEqual(['reopen old'])
  expect(await screen.findByRole('heading', { name: 'Settings', level: 1 })).toBeInTheDocument()
})

test('your own categories can be renamed and deleted in Settings', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.ownCategories = [{ ...categories[0]!, id: 'own-1', userId: 'user-1', name: 'Parents', type: 'CREDIT', code: null, system: false }]
  open('/settings')
  const panel = await screen.findByRole('region', { name: 'Your categories' })

  const name = await within(panel).findByRole('textbox', { name: 'Rename Parents' })
  await userEvent.clear(name)
  await userEvent.type(name, 'Family')
  await userEvent.click(within(panel).getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(backend.ownCategories[0]!.name).toBe('Family'))

  await userEvent.click(within(panel).getByRole('button', { name: /^Delete/ }))
  expect(await within(panel).findByText(/You haven't made any yet/)).toBeInTheDocument()
})
