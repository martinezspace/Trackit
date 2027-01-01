import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { account, backend, holding, performance, portfolioAccount, profile } from '@/test/backend'

test('without a profile, the page asks for one, refuses a taken handle and then shows the profile', async () => {
  backend.takenHandles = ['ola']
  open('/profile')

  await userEvent.type(await screen.findByRole('textbox', { name: 'Name' }), 'Marcin')
  await userEvent.type(screen.getByRole('textbox', { name: 'Handle' }), 'Ola')
  await userEvent.click(screen.getByRole('button', { name: 'Make profile' }))

  expect(await screen.findByText('That handle is already taken')).toBeInTheDocument()

  await userEvent.clear(screen.getByRole('textbox', { name: 'Handle' }))
  await userEvent.type(screen.getByRole('textbox', { name: 'Handle' }), '@Marcin')
  await userEvent.click(screen.getByRole('button', { name: 'Make profile' }))

  expect(await screen.findByRole('heading', { level: 1, name: 'Marcin' })).toBeInTheDocument()
  expect(screen.getByText('@marcin')).toBeInTheDocument()
})

test('each number on the profile says whether followers see it, and can be changed there', async () => {
  backend.profile = profile()
  open('/profile')
  const numbers = await screen.findByRole('list', { name: 'Your numbers' })

  expect(within(numbers).getByRole('button', { name: 'Savings rate: Followers. Change who sees it' })).toBeInTheDocument()
  expect(within(numbers).getByRole('button', { name: 'Return: Followers. Change who sees it' })).toBeInTheDocument()
  expect(within(numbers).getByRole('button', { name: 'Saved: Only you. Change who sees it' })).toBeInTheDocument()
  await userEvent.click(within(numbers).getByRole('button', { name: 'Net worth: Only you. Change who sees it' }))

  const window = within(await screen.findByRole('dialog', { name: 'Who sees your net worth?' }))
  expect(window.getByText('This one is an amount in PLN, not a percentage.')).toBeInTheDocument()
  expect(window.getByRole('radio', { name: /Only you/ })).toBeChecked()
  await userEvent.click(window.getByRole('radio', { name: /Followers/ }))
  await waitFor(() => expect(window.getByRole('radio', { name: /Followers/ })).toBeChecked())
  await userEvent.click(window.getByRole('button', { name: 'Done' }))

  expect(backend.sharingChanges).toEqual([{ netWorth: true }])
  expect(await within(numbers).findByRole('button', { name: 'Net worth: Followers. Change who sees it' })).toBeInTheDocument()
})

test('an account is shared on its own, under the public name given it, and stops being shared', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: "Mum's IKE", accountType: 'IKE' })]
  backend.profile = profile()
  open('/profile')

  const ike = within(await screen.findByRole('region', { name: "Mum's IKE" }))
  await userEvent.click(ike.getByRole('button', { name: "Mum's IKE: Only you. Change who sees it" }))
  const window = within(await screen.findByRole('dialog', { name: "Who sees Mum's IKE?" }))
  expect(window.queryByRole('textbox')).not.toBeInTheDocument()
  await userEvent.click(window.getByRole('radio', { name: /Followers/ }))
  const name = window.getByRole('textbox', { name: 'What followers call it' })
  expect(name).toHaveAttribute('placeholder', 'IKE · XTB')
  await userEvent.type(name, 'Retirement')
  await userEvent.click(window.getByRole('button', { name: 'Save' }))

  expect(await ike.findByText(/shown as "Retirement"/)).toBeInTheDocument()
  expect(backend.profile?.accounts).toEqual([{ accountId: 'a2', publicName: 'Retirement' }])

  await userEvent.click(ike.getByRole('button', { name: "Mum's IKE: Followers. Change who sees it" }))
  await userEvent.click(await screen.findByRole('radio', { name: /Only you/ }))
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(backend.profile?.accounts).toEqual([]))
})

test('viewing as a follower leaves out what isn’t shared, and shows shared accounts by their public names', async () => {
  backend.accounts = [account(), account({ id: 'a2', displayName: 'Trading' })]
  backend.portfolio = [
    portfolioAccount({ accountId: 'a2' }),
    portfolioAccount({
      holdings: [
        holding({
          instrumentId: 'i1',
          name: 'Apple',
          performance: performance({ value: '3000' }),
        }),
        holding({
          instrumentId: 'i2',
          name: 'Vanguard FTSE All-World',
          performance: performance({ value: '1000' }),
        }),
      ],
    }),
  ]
  backend.profile = profile({
    sharing: { ...profile().sharing, savingsRate: false },
    accounts: [{ accountId: 'a1', publicName: 'Long term' }],
  })
  open('/profile')

  const mine = await screen.findByRole('region', { name: 'My XTB' })
  expect(within(mine).getByText(/shown as "Long term"/)).toBeInTheDocument()
  expect(within(mine).getByRole('button', { name: /My XTB: Followers/ })).toBeInTheDocument()
  expect(within(screen.getByRole('region', { name: 'Trading' })).getByRole('button', { name: /Trading: Only you/ })).toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: 'As followers see it' }))

  expect(await screen.findByText('This is what the people who follow you see.')).toBeInTheDocument()
  const numbers = screen.getByRole('list', { name: 'Numbers' })
  expect(within(numbers).getByText('Return')).toBeInTheDocument()
  expect(within(numbers).queryByText('Savings rate')).not.toBeInTheDocument()
  expect(within(numbers).queryByText('Net worth')).not.toBeInTheDocument()
  expect(within(numbers).queryByRole('button')).not.toBeInTheDocument()
  expect(screen.queryByRole('region', { name: 'Trading' })).not.toBeInTheDocument()
  expect(screen.queryByRole('region', { name: 'My XTB' })).not.toBeInTheDocument()
  const owned = within(screen.getByRole('region', { name: 'Long term' }))
  expect(owned.getAllByRole('listitem').map((item) => item.textContent)).toEqual(['Apple 75.0%', 'Vanguard FTSE All-World 25.0%'])
  expect(owned.queryByText(/3[\s,.]?000/)).not.toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: 'Mine' }))
  expect(await screen.findByRole('region', { name: 'Trading' })).toBeInTheDocument()
})

test('editing the profile changes its name and few words', async () => {
  backend.profile = profile()
  open('/profile')

  await userEvent.click(await screen.findByRole('link', { name: 'Edit profile' }))
  const window = await screen.findByRole('dialog', { name: 'Edit profile' })
  await userEvent.clear(within(window).getByRole('textbox', { name: 'Name' }))
  await userEvent.type(within(window).getByRole('textbox', { name: 'Name' }), 'Marcin P.')
  await userEvent.type(within(window).getByRole('textbox', { name: 'About you' }), 'Mostly ETFs.')
  await userEvent.click(within(window).getByRole('button', { name: 'Save' }))

  expect(await screen.findByRole('heading', { level: 1, name: 'Marcin P.' })).toBeInTheDocument()
  expect(screen.getByText('@marcin, Mostly ETFs.')).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})
