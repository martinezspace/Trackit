import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend } from '@/test/backend'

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

test('without accounts, Settings says nothing about them', async () => {
  open('/settings')

  expect(await screen.findByRole('heading', { name: 'Returns' })).toBeInTheDocument()
  expect(screen.queryByRole('heading', { name: 'Investment accounts' })).not.toBeInTheDocument()
})
