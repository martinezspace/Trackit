import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend } from '@/test/backend'

test('closed accounts are listed in Settings, where they can be reopened', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Old one', active: false, closedOn: '2026-02-10' })]
  open('/settings')
  const closed = await screen.findByRole('region', { name: 'Closed accounts' })

  expect(within(closed).getByRole('link', { name: /Old one.*Closed on 10 Feb 2026/ })).toHaveAttribute(
    'href',
    '/investments/accounts/a2',
  )
  await userEvent.click(within(closed).getByRole('button', { name: 'Reopen Old one' }))

  await waitFor(() => expect(screen.queryByRole('region', { name: 'Closed accounts' })).not.toBeInTheDocument())
  expect(backend.accounts[1]?.active).toBe(true)
})

test('without closed accounts, Settings says nothing about them', async () => {
  backend.accounts = [account()]
  open('/settings')

  expect(await screen.findByRole('heading', { name: 'Returns' })).toBeInTheDocument()
  expect(screen.queryByRole('heading', { name: 'Closed accounts' })).not.toBeInTheDocument()
})
