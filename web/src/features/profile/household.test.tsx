import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, bankAccount, notification, person, profile } from '@/test/backend'

const ola = (partner: 'NONE' | 'INVITED' | 'INVITED_YOU' | 'PARTNER' = 'NONE') =>
  person({ userId: 'o', handle: 'ola', displayName: 'Ola', partner })

beforeEach(() => {
  backend.profile = profile()
})

const shareable = () => {
  backend.accounts = [account({ id: 'ike', displayName: 'My IKE' })]
  backend.bankAccounts = [
    bankAccount({ id: 'home', displayName: 'Home costs' }),
    bankAccount({ id: 'mine', displayName: 'Mine' }),
    bankAccount({ id: 'old', displayName: 'Closed one', active: false }),
  ]
}

test('what to share is chosen before inviting, and nothing is on at the start', async () => {
  shareable()
  backend.people = [ola()]
  open('/people/ola')

  await userEvent.click(await screen.findByRole('button', { name: 'More' }))
  await userEvent.click(await screen.findByRole('menuitem', { name: 'Share a household' }))
  const window = within(await screen.findByRole('dialog', { name: 'Share a household with Ola?' }))
  const home = await window.findByRole('combobox', { name: 'Home costs' })
  expect(window.getByRole('switch', { name: 'Your page, as followers see it' })).not.toBeChecked()
  expect(await window.findByRole('switch', { name: 'My IKE' })).not.toBeChecked()
  expect(home).toHaveDisplayValue('Nothing')
  expect(window.queryByText('Closed one')).not.toBeInTheDocument()
  expect(window.getByText(/Nothing is shared yet/)).toBeInTheDocument()

  await userEvent.selectOptions(home, 'Balance and payments')
  expect(window.getByText(/Ola sees only this/)).toBeInTheDocument()
  await userEvent.click(window.getByRole('button', { name: 'Invite' }))

  expect(await screen.findByText('Ola is invited.')).toBeInTheDocument()
  expect(backend.personActions).toEqual(['invite ola'])
  expect(backend.householdSharing).toEqual({ followerView: false, accounts: [{ accountId: 'home', level: 'PAYMENTS' }] })
})

test('a household can be started without sharing anything', async () => {
  shareable()
  backend.people = [ola('INVITED_YOU')]
  open('/people/ola/household')

  await userEvent.click(await screen.findByRole('button', { name: 'Accept' }))

  expect(await screen.findByText('Your household')).toBeInTheDocument()
  expect(backend.householdSharing).toEqual({ followerView: false, accounts: [] })
})

test('what the partner sees is changed in Settings, and holds right away', async () => {
  shareable()
  backend.people = [ola('PARTNER')]
  backend.householdSharing = { followerView: true, accounts: [{ accountId: 'home', level: 'PAYMENTS' }] }
  open('/settings/household')

  const panel = within(await screen.findByRole('region', { name: 'What Ola sees of yours' }))
  await userEvent.click(await panel.findByRole('switch', { name: 'My IKE' }))
  await waitFor(() =>
    expect(backend.householdSharing.accounts).toEqual([
      { accountId: 'home', level: 'PAYMENTS' },
      { accountId: 'ike', level: 'HOLDINGS' },
    ]),
  )
  await waitFor(() => expect(panel.getByRole('switch', { name: 'My IKE' })).toBeEnabled())
  await userEvent.selectOptions(panel.getByRole('combobox', { name: 'Home costs' }), 'Nothing')

  await waitFor(() =>
    expect(backend.householdSharing).toEqual({ followerView: true, accounts: [{ accountId: 'ike', level: 'HOLDINGS' }] }),
  )
})

test('a refused invitation says why', async () => {
  backend.people = [ola(), person({ userId: 'k', handle: 'kasia', displayName: 'Kasia', partner: 'INVITED' })]
  open('/people/ola/household')

  await userEvent.click(await screen.findByRole('button', { name: 'Invite' }))

  expect(await screen.findByText('Withdraw your other invitation first')).toBeInTheDocument()
})

test('an invitation is answered from notifications, after choosing what to share', async () => {
  backend.people = [ola('INVITED_YOU')]
  backend.notifications = [notification({ id: 'p', type: 'PARTNER_INVITATION', person: ola(), comment: undefined })]
  open('/social/notifications')

  const item = within(await screen.findByRole('list', { name: 'New' }))
  expect(item.getByText('Ola invites you to share a household.')).toBeInTheDocument()
  await userEvent.click(item.getByRole('link', { name: 'Answer' }))
  const window = await screen.findByRole('dialog', { name: 'Share a household with Ola?' })
  await userEvent.click(within(window).getByRole('switch', { name: 'Your page, as followers see it' }))
  await userEvent.click(within(window).getByRole('button', { name: 'Accept' }))

  expect(await screen.findByText('You and Ola share a household.')).toBeInTheDocument()
  // Back where it was answered
  expect(screen.getByRole('link', { name: 'Notifications' })).toHaveAttribute('aria-current', 'page')
  expect(backend.householdSharing.followerView).toBe(true)
})

test('a partner shows their numbers without being followed, once they let it', async () => {
  backend.people = [ola('PARTNER')]
  backend.partnerShowsFollowerView = true
  open('/people/ola')

  expect(await screen.findByText('Ola shares no numbers.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'More' }))
  expect(await screen.findByRole('menuitem', { name: 'Choose what you share' })).toHaveAttribute('href', '/settings/household')
})

test('a partner who keeps their numbers to themselves can still be followed', async () => {
  backend.people = [ola('PARTNER')]
  open('/people/ola')

  expect(await screen.findByRole('button', { name: 'Follow: Ola' })).toBeInTheDocument()
  expect(screen.getByText('Follow Ola to see the numbers they share.')).toBeInTheDocument()
})

test('someone with a partner is not offered to invite anybody else', async () => {
  backend.people = [ola('PARTNER'), person({ userId: 'k', handle: 'kasia', displayName: 'Kasia' })]
  open('/people/kasia')

  expect(await screen.findByRole('button', { name: 'Follow: Kasia' })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'More' }))
  expect(await screen.findByRole('menuitem', { name: 'Block' })).toBeInTheDocument()
  expect(screen.queryByRole('menuitem', { name: 'Share a household' })).not.toBeInTheDocument()
})

test('the household is on the profile and in Settings, where it is ended', async () => {
  backend.people = [ola('PARTNER')]
  open('/profile')

  await userEvent.click(await screen.findByRole('link', { name: 'Household with Ola' }))
  expect(await screen.findByText(/You and Ola, since 21 Dec 2026/)).toBeInTheDocument()
  await userEvent.click(screen.getByRole('link', { name: 'End household' }))
  const window = await screen.findByRole('dialog', { name: 'End the household with Ola?' })
  await userEvent.click(within(window).getByRole('button', { name: 'End household' }))

  expect(await screen.findByText('You and Ola no longer share a household.')).toBeInTheDocument()
  expect(await screen.findByRole('link', { name: 'Find people' })).toBeInTheDocument()
  expect(backend.personActions).toEqual(['end ola'])
})

test('an invitation nobody answered is withdrawn in Settings', async () => {
  backend.people = [ola('INVITED')]
  open('/settings/household')

  const panel = within(screen.getByRole('main'))
  await userEvent.click(await panel.findByRole('button', { name: 'Withdraw: Ola' }))

  expect(await panel.findByRole('link', { name: 'Find people' })).toBeInTheDocument()
  await waitFor(() => expect(backend.personActions).toEqual(['remove invitation ola']))
})

test('blocking a partner says that the household ends too', async () => {
  backend.people = [ola('PARTNER')]
  open('/people/ola/block')

  expect(await screen.findByText(/Your household ends/)).toBeInTheDocument()
})
