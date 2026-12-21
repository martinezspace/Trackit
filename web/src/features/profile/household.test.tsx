import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, notification, person, profile } from '@/test/backend'

const ola = (partner: 'NONE' | 'INVITED' | 'INVITED_YOU' | 'PARTNER' = 'NONE') =>
  person({ userId: 'o', handle: 'ola', displayName: 'Ola', partner })

beforeEach(() => {
  backend.profile = profile()
})

test('before inviting, it lists exactly what the partner will see', async () => {
  backend.accounts = [
    account({ id: 'a', displayName: 'Secret name', accountType: 'IKE', brokerName: 'XTB' }),
    account({ id: 'b', displayName: 'Other', accountType: 'IKZE', brokerName: 'XTB' }),
  ]
  backend.profile = profile({
    sharing: { ...profile().sharing, savingsRate: false },
    accounts: [{ accountId: 'a', publicName: null }],
  })
  backend.people = [ola()]
  open('/people/ola')

  await userEvent.click(await screen.findByRole('link', { name: 'Share a household' }))
  const window = await screen.findByRole('dialog', { name: 'Share a household with Ola?' })
  const list = await within(window).findByRole('list', { name: 'What Ola will see' })
  expect(within(list).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'Performance',
    'Net worth growth',
    'IKE · XTB: what it holds, in percent',
    'Your posts and their comments',
  ])

  await userEvent.click(within(window).getByRole('button', { name: 'Invite' }))

  expect(await screen.findByText('Ola is invited.')).toBeInTheDocument()
  expect(await screen.findByRole('link', { name: 'Invited' })).toBeInTheDocument()
  expect(screen.getByText('Follow Ola to see the numbers they share.')).toBeInTheDocument()
  expect(backend.personActions).toEqual(['invite ola'])
})

test('a refused invitation says why', async () => {
  backend.people = [ola(), person({ userId: 'k', handle: 'kasia', displayName: 'Kasia', partner: 'INVITED' })]
  open('/people/ola/household')

  await userEvent.click(await screen.findByRole('button', { name: 'Invite' }))

  expect(await screen.findByText('Withdraw your other invitation first')).toBeInTheDocument()
})

test('an invitation is answered from notifications, after seeing what is shared', async () => {
  backend.people = [ola('INVITED_YOU')]
  backend.notifications = [notification({ id: 'p', type: 'PARTNER_INVITATION', person: ola(), comment: undefined })]
  open('/social/notifications')

  const item = within(await screen.findByRole('list', { name: 'Notifications' }))
  expect(item.getByText('Ola invites you to share a household.')).toBeInTheDocument()
  expect(item.getByText(/New/)).toBeInTheDocument()
  await userEvent.click(item.getByRole('link', { name: 'Answer' }))
  const window = await screen.findByRole('dialog', { name: 'Share a household with Ola?' })
  expect(await within(window).findByRole('list', { name: 'What Ola will see' })).toBeInTheDocument()
  await userEvent.click(within(window).getByRole('button', { name: 'Accept' }))

  expect(await screen.findByText('You and Ola share a household.')).toBeInTheDocument()
  expect(await screen.findByText('Partner')).toBeInTheDocument()
})

test('a partner shows their numbers without being followed', async () => {
  backend.people = [ola('PARTNER')]
  open('/people/ola')

  expect(await screen.findByRole('heading', { name: 'What Ola shares' })).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Follow: Ola' })).not.toBeInTheDocument()
  expect(screen.queryByText('Follow Ola to see the numbers they share.')).not.toBeInTheDocument()
})

test('someone with a partner is not offered to invite anybody else', async () => {
  backend.people = [ola('PARTNER'), person({ userId: 'k', handle: 'kasia', displayName: 'Kasia' })]
  open('/people/kasia')

  expect(await screen.findByRole('button', { name: 'Follow: Kasia' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Share a household' })).not.toBeInTheDocument()
})

test('the household is on the profile and in Settings, where it is ended', async () => {
  backend.people = [ola('PARTNER')]
  open('/profile')

  await userEvent.click(await screen.findByRole('link', { name: 'Household with Ola' }))
  const panel = within(await screen.findByRole('region', { name: 'Household' }))
  expect(await panel.findByText('Since 21 Dec 2026')).toBeInTheDocument()
  await userEvent.click(panel.getByRole('link', { name: 'End household' }))
  const window = await screen.findByRole('dialog', { name: 'End the household with Ola?' })
  await userEvent.click(within(window).getByRole('button', { name: 'End household' }))

  expect(await screen.findByText('You and Ola no longer share a household.')).toBeInTheDocument()
  expect(await screen.findByText('Follow Ola to see the numbers they share.')).toBeInTheDocument()
  expect(backend.personActions).toEqual(['end ola'])
})

test('an invitation nobody answered is withdrawn in Settings', async () => {
  backend.people = [ola('INVITED')]
  open('/settings')

  const panel = within(await screen.findByRole('region', { name: 'Household' }))
  await userEvent.click(await panel.findByRole('button', { name: 'Withdraw: Ola' }))

  expect(await panel.findByRole('link', { name: 'Find people' })).toBeInTheDocument()
  await waitFor(() => expect(backend.personActions).toEqual(['remove invitation ola']))
})

test('blocking a partner says that the household ends too', async () => {
  backend.people = [ola('PARTNER')]
  open('/people/ola/block')

  expect(await screen.findByText(/Your household ends/)).toBeInTheDocument()
})
