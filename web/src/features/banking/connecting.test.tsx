import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { leaveFor } from '@/lib/leave'
import { open } from '@/test/app'
import { backend, bankAccount, bankConnection, server } from '@/test/backend'
import { fact } from '@/test/facts'

vi.mock('@/lib/leave', () => ({ leaveFor: vi.fn<(url: string) => void>() }))

const bankingApi = `${window.location.origin}/api/banking/api`

// Shortly after the made-up bank was last updated
beforeEach(() => {
  vi.mocked(leaveFor).mockClear()
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-12-19T18:30:00Z'))
})
afterEach(() => vi.useRealTimers())

test('a chosen bank is asked for, after saying what TrackOwn reads, and the user goes there', async () => {
  backend.banks = [
    { name: 'Genome', country: 'PL', logo: null },
    { name: 'Mock ASPSP', country: 'PL', logo: null },
  ]
  open('/banking')
  await userEvent.click(await screen.findByRole('link', { name: 'Connect a bank' }))

  const window = await screen.findByRole('dialog', { name: 'Add a bank' })
  expect(within(window).getByText(/never your password, and can't move money/)).toBeInTheDocument()
  expect(within(window).getByRole('button', { name: 'Go to the bank' })).toBeDisabled()
  await userEvent.click(await within(window).findByRole('radio', { name: 'Mock ASPSP' }))
  await userEvent.click(within(window).getByRole('button', { name: 'Go to Mock ASPSP' }))

  await vi.waitFor(() => expect(leaveFor).toHaveBeenCalledWith('https://bank.example/login'))
  expect(backend.connectionRequests).toEqual([{ path: 'connect', body: { bankName: 'Mock ASPSP', country: 'PL' } }])
})

test("when connecting isn't set up, the window says so", async () => {
  server.use(
    http.get(`${bankingApi}/bank-connections/banks`, () =>
      HttpResponse.json({ status: 503, detail: "Connecting a bank isn't set up on this server" }, { status: 503 }),
    ),
  )
  open('/banking/connect')

  expect(await screen.findByRole('dialog', { name: 'Add a bank' })).toBeInTheDocument()
  expect(await screen.findByText(/couldn't be loaded/i)).toBeInTheDocument()
})

test("someone it isn't open to yet is told so, and led to importing a file", async () => {
  server.use(
    http.get(`${bankingApi}/bank-connections/banks`, () =>
      HttpResponse.json({ status: 403, detail: "Connecting a bank isn't open to everyone yet" }, { status: 403 }),
    ),
  )
  open('/banking')
  await userEvent.click(await screen.findByRole('link', { name: 'Connect a bank' }))

  const window = await screen.findByRole('dialog', { name: 'Add a bank' })
  expect(await within(window).findByText(/isn't supported for everyone yet/)).toBeInTheDocument()
  await userEvent.click(within(window).getByRole('link', { name: 'Import statement' }))
  expect(await screen.findByRole('dialog', { name: 'Import a bank statement' })).toBeInTheDocument()
})

test("coming back from the bank finishes connecting with what it sent", async () => {
  backend.bankAccounts = [bankAccount({ connectionId: 'conn-1' }), bankAccount({ id: 'bank-2' })]
  open('/banking/connected?state=s-1&code=c-1')

  const window = within(await screen.findByRole('dialog', { name: 'Mock ASPSP is connected' }))
  expect(await window.findByText(/^1 account/)).toBeInTheDocument()
  expect(window.getByText(/New payments arrive every 6 hours/)).toBeInTheDocument()
  expect(backend.connectionRequests).toEqual([{ path: 'finish', body: { state: 's-1', code: 'c-1', error: null } }])
})

test('coming back without approval says nothing was connected', async () => {
  open('/banking/connected?state=s-2&error=access_denied')

  expect(await screen.findByRole('alert')).toHaveTextContent("The bank didn't give access, so nothing was connected")
})

test('a connected account says where it comes from, and can be updated now', async () => {
  backend.bankAccounts = [bankAccount({ connectionId: 'conn-1' })]
  backend.connections = [bankConnection()]
  open('/banking')

  const panel = within(await screen.findByRole('region', { name: 'This account' }))
  expect(await panel.findByText('Mock ASPSP')).toBeInTheDocument()
  expect(fact('Access until')).toHaveTextContent('17 Jun 2027')
  await userEvent.click(panel.getByRole('button', { name: 'Update now' }))

  await waitFor(() => expect(fact('Updated')).toHaveTextContent('30 minutes ago'))
  expect(backend.connectionRequests).toEqual([{ path: 'sync conn-1' }])
})

test("a failed update says why, and an ended connection offers to connect again", async () => {
  backend.bankAccounts = [bankAccount({ connectionId: 'conn-1' })]
  backend.connections = [
    bankConnection({ status: 'EXPIRED', lastError: "The bank's consent has ended. Connect the bank again." }),
  ]
  open('/banking')

  expect(await screen.findByRole('alert')).toHaveTextContent("The bank's consent has ended. Connect the bank again.")
  expect(fact('Access ended')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Update now' })).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Renew access' }))
  await waitFor(() => expect(leaveFor).toHaveBeenCalledWith('https://bank.example/login'))
})

test('an account can be renamed, and an empty name goes back to the bank\'s', async () => {
  backend.bankAccounts = [bankAccount()]
  open('/banking')
  await userEvent.click(await screen.findByRole('link', { name: 'Edit' }))

  const window = await screen.findByRole('dialog', { name: 'Edit account' })
  const name = await within(window).findByRole('textbox', { name: 'Name' })
  expect(within(window).getByText('Leave it empty to go back to Erste PLN ··2874.')).toBeInTheDocument()
  await userEvent.clear(name)
  await userEvent.type(name, 'Main account')
  await userEvent.click(within(window).getByRole('button', { name: 'Save' }))

  expect(await screen.findByRole('link', { name: /^Main account/ })).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(backend.renames).toEqual([{ id: 'bank-1', displayName: 'Main account' }])
})

test('a connected account can be disconnected, and keeps its history', async () => {
  backend.bankAccounts = [bankAccount({ connectionId: 'conn-1' })]
  backend.connections = [bankConnection()]
  open('/banking/accounts/bank-1/edit')

  const window = await screen.findByRole('dialog', { name: 'Edit account' })
  expect(await within(window).findByText(/The accounts and their history stay/)).toBeInTheDocument()
  await userEvent.click(within(window).getByRole('button', { name: 'Disconnect' }))

  expect(await screen.findByRole('link', { name: 'Connect again' })).toBeInTheDocument()
  expect(backend.connectionRequests).toEqual([{ path: 'disconnect conn-1' }])
})

const twoAccounts = () => {
  backend.bankAccounts = [bankAccount({ connectionId: 'conn-1' }), bankAccount({ id: 'bank-2', connectionId: 'conn-1' })]
}

test('Home says when a bank stopped updating, and why', async () => {
  twoAccounts()
  backend.connections = [bankConnection({ lastSyncedAt: '2026-12-16T10:00:00', lastError: "Enable Banking can't be reached. Try again later." })]
  open('/')

  const notice = within(await screen.findByRole('listitem', { name: "Mock ASPSP hasn't updated since 16 Dec 2026" }))
  expect(notice.getByText(/Last attempt: Enable Banking can't be reached/)).toBeInTheDocument()
  await userEvent.click(notice.getByRole('button', { name: 'Update now' }))

  await waitFor(() => expect(screen.queryByText(/hasn't updated since/)).not.toBeInTheDocument())
  expect(backend.connectionRequests).toEqual([{ path: 'sync conn-1' }])
})

test('two weeks before access ends, renewing it is offered, and goes straight to the bank', async () => {
  twoAccounts()
  backend.connections = [bankConnection({ consentExpiresAt: '2027-01-01T10:00:00' })]
  open('/')

  const notice = within(await screen.findByRole('listitem', { name: 'Access to Mock ASPSP ends on 1 Jan 2027' }))
  expect(notice.queryByRole('button', { name: 'Update now' })).not.toBeInTheDocument()
  await userEvent.click(notice.getByRole('button', { name: 'Renew' }))
  await waitFor(() => expect(leaveFor).toHaveBeenCalledWith('https://bank.example/login'))
  expect(backend.connectionRequests).toEqual([{ path: 'connect', body: { bankName: 'Mock ASPSP', country: 'PL' } }])
})

test('nothing is said about a bank that works, one the user disconnected, or one only a closed account used', async () => {
  backend.bankAccounts = [
    bankAccount({ connectionId: 'conn-1' }),
    bankAccount({ id: 'bank-2', connectionId: 'conn-2' }),
    bankAccount({ id: 'bank-3', connectionId: 'conn-3', active: false }),
  ]
  backend.connections = [
    bankConnection(),
    bankConnection({ id: 'conn-2', status: 'REVOKED', lastSyncedAt: '2026-10-01T10:00:00' }),
    bankConnection({ id: 'conn-3', status: 'EXPIRED' }),
  ]
  open('/')

  expect(await screen.findByText('All done. Nothing needs you now.')).toBeInTheDocument()
  expect(screen.queryByText(/Mock ASPSP/)).not.toBeInTheDocument()
})
