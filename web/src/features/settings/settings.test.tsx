import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, bankAccount, categories, person, profile } from '@/test/backend'

test('Settings lists every account, closed ones too, and each opens the window to edit it', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Old one', active: false, closedOn: '2026-02-10' })]
  open('/settings/accounts')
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
  open('/settings/display')
  await userEvent.click(await screen.findByRole('button', { name: 'EUR' }))

  await userEvent.click(screen.getAllByRole('link', { name: 'Investments' })[0]!)

  expect(await screen.findByRole('heading', { name: 'Investments, EUR' })).toBeInTheDocument()
  expect(backend.portfolioRequests.at(-1)?.currency).toBe('EUR')
})

test('without accounts, Settings leads to adding the first ones', async () => {
  open('/settings/accounts')

  expect(await screen.findByRole('link', { name: 'Add an investment account' })).toHaveAttribute('href', '/investments/accounts/new')
  expect(await screen.findByRole('link', { name: 'Connect a bank' })).toHaveAttribute('href', '/banking/connect')
})

test('Settings is a list of topics, and each keeps the others next to it', async () => {
  open('/settings')
  const list = within(await screen.findByRole('navigation', { name: 'Topics in Settings' }))
  expect(list.getAllByRole('link')).toHaveLength(6)
  await userEvent.click(list.getByRole('link', { name: /Look and currency/ }))

  expect(await screen.findByRole('heading', { name: 'Look and currency', level: 1 })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Dark' })).toBeInTheDocument()
  const others = within(screen.getByRole('navigation', { name: 'Topics in Settings' }))
  expect(others.getByRole('link', { name: 'Look and currency' })).toHaveAttribute('aria-current', 'page')
  await userEvent.click(others.getByRole('link', { name: 'Login and data' }))

  expect(await screen.findByRole('region', { name: 'Your data' })).toBeInTheDocument()
  await userEvent.click(within(screen.getByRole('main')).getByRole('link', { name: 'Settings' }))
  expect(await screen.findByRole('heading', { name: 'Settings', level: 1 })).toBeInTheDocument()
})

test('a closed bank account is in Settings, and reopening it leads back to its topic', async () => {
  backend.bankAccounts = [bankAccount(), bankAccount({ id: 'old', name: 'Old', displayName: 'Old', active: false, closedOn: '2026-02-10' })]
  open('/settings/accounts')
  const accounts = await screen.findByRole('region', { name: 'Bank accounts' })

  await userEvent.click(within(accounts).getByRole('link', { name: /Old.*Closed on 10 Feb 2026/ }))
  await userEvent.click(await screen.findByRole('button', { name: 'Reopen' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(backend.accountActions).toEqual(['reopen old'])
  expect(await screen.findByRole('heading', { name: 'Accounts', level: 1 })).toBeInTheDocument()
})

test('your own categories can be renamed and deleted in Settings', async () => {
  backend.bankAccounts = [bankAccount()]
  backend.ownCategories = [{ ...categories[0]!, id: 'own-1', userId: 'user-1', name: 'Parents', type: 'CREDIT', code: null, system: false }]
  open('/settings/categories')
  const panel = await screen.findByRole('region', { name: 'Your categories' })

  const name = await within(panel).findByRole('textbox', { name: 'Rename Parents' })
  await userEvent.clear(name)
  await userEvent.type(name, 'Family')
  await userEvent.click(within(panel).getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(backend.ownCategories[0]!.name).toBe('Family'))

  await userEvent.click(within(panel).getByRole('button', { name: /^Delete/ }))
  expect(await within(panel).findByText(/You haven't made any yet/)).toBeInTheDocument()
})

test('a switch in Settings changes what followers see, and the profile says so', async () => {
  backend.profile = profile()
  open('/settings/sharing')
  const sharing = await screen.findByRole('region', { name: 'What followers see' })

  const netWorth = await within(sharing).findByRole('switch', { name: 'Net worth' })
  expect(netWorth).toHaveAttribute('aria-checked', 'false')
  expect(within(sharing).getByRole('switch', { name: 'Savings rate' })).toHaveAttribute('aria-checked', 'true')
  await userEvent.click(netWorth)

  await waitFor(() => expect(netWorth).toHaveAttribute('aria-checked', 'true'))
  expect(backend.sharingChanges).toEqual([{ netWorth: true }])

  await userEvent.click(screen.getAllByRole('link', { name: 'Profile' })[0]!)
  const numbers = await screen.findByRole('list', { name: 'Your numbers' })
  const card = within(numbers).getByText('Net worth').closest('li')!
  expect(within(card).getByRole('link', { name: 'Followers' })).toBeInTheDocument()
})

test('an account is shared on its own, under the public name given it, and stops being shared', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Mum\'s IKE', accountType: 'IKE' })]
  backend.profile = profile()
  open('/settings/sharing')
  const shared = await screen.findByRole('list', { name: 'Accounts followers see' })

  const ike = await within(shared).findByRole('switch', { name: 'Share Mum\'s IKE' })
  expect(ike).toHaveAttribute('aria-checked', 'false')
  expect(within(shared).getAllByText('Only you see it')).toHaveLength(2)
  await userEvent.click(ike)

  expect(await within(shared).findByText('Followers see it as IKE · XTB')).toBeInTheDocument()
  const name = within(shared).getByRole('textbox', { name: 'Public name of Mum\'s IKE' })
  expect(name).toHaveAttribute('placeholder', 'IKE · XTB')
  await userEvent.type(name, 'Retirement')
  await userEvent.click(within(shared).getByRole('button', { name: 'Save' }))

  expect(await within(shared).findByText('Followers see it as Retirement')).toBeInTheDocument()
  expect(backend.profile?.accounts).toEqual([{ accountId: 'a2', publicName: 'Retirement' }])
  await userEvent.click(ike)
  await waitFor(() => expect(backend.profile?.accounts).toEqual([]))
})

test('without a profile, Settings asks for one before anything can be shared', async () => {
  open('/settings/sharing')
  const sharing = await screen.findByRole('region', { name: 'What followers see' })

  expect(await within(sharing).findByRole('link', { name: 'Make your profile' })).toHaveAttribute('href', '/profile')
  expect(within(sharing).queryByRole('switch')).not.toBeInTheDocument()
})

test('without a profile, the household says to make one first', async () => {
  open('/settings/household')

  expect(await within(screen.getByRole('main')).findByRole('link', { name: 'Make your profile' })).toHaveAttribute('href', '/profile')
})

test('amounts can be hidden from Settings', async () => {
  open('/settings/display')
  const hide = await screen.findByRole('switch', { name: 'Hide amounts' })

  await userEvent.click(hide)

  expect(hide).toHaveAttribute('aria-checked', 'true')
})

test('blocked people are listed in Settings, and unblocking one removes them from the list', async () => {
  backend.profile = profile()
  backend.blocked = [person({ userId: 'k', handle: 'kasia', displayName: 'Kasia' })]
  open('/settings/sharing')
  const blocked = await screen.findByRole('region', { name: 'Blocked people' })

  await userEvent.click(within(blocked).getByRole('button', { name: 'Unblock Kasia' }))

  await waitFor(() => expect(screen.queryByRole('region', { name: 'Blocked people' })).not.toBeInTheDocument())
  expect(backend.personActions).toEqual(['unblock kasia'])
})
