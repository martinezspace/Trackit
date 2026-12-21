import { screen, within } from '@testing-library/react'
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
  expect(screen.getByText(/@marcin, on TrackIt since December 2026/)).toBeInTheDocument()
})

test('each number on the profile says whether followers see it', async () => {
  backend.profile = profile()
  open('/profile')
  const numbers = await screen.findByRole('list', { name: 'Your numbers' })

  const card = (name: string) => within(numbers).getByText(name).closest('li')!
  expect(within(card('Savings rate')).getByRole('link', { name: 'Followers' })).toHaveAttribute(
    'href',
    '/settings#sharing',
  )
  expect(within(card('Performance')).getByRole('link', { name: 'Followers' })).toBeInTheDocument()
  expect(within(card('Net worth')).getByRole('link', { name: 'Only you' })).toBeInTheDocument()
  expect(within(card('Amount saved')).getByRole('link', { name: 'Only you' })).toBeInTheDocument()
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
  expect(within(mine).getByText('Followers see it as Long term')).toBeInTheDocument()
  expect(within(mine).getByRole('link', { name: 'Followers' })).toBeInTheDocument()
  const trading = screen.getByRole('region', { name: 'Trading' })
  expect(within(trading).getByRole('link', { name: 'Only you' })).toBeInTheDocument()

  await userEvent.click(await screen.findByRole('link', { name: 'View as follower' }))

  expect(await screen.findByText('This is what the people who follow you see.')).toBeInTheDocument()
  const numbers = screen.getByRole('list', { name: 'Numbers' })
  expect(within(numbers).getByText('Performance')).toBeInTheDocument()
  expect(within(numbers).queryByText('Savings rate')).not.toBeInTheDocument()
  expect(within(numbers).queryByText('Net worth')).not.toBeInTheDocument()
  expect(within(numbers).queryByRole('link', { name: 'Followers' })).not.toBeInTheDocument()
  expect(screen.queryByRole('region', { name: 'Trading' })).not.toBeInTheDocument()
  expect(screen.queryByRole('region', { name: 'My XTB' })).not.toBeInTheDocument()
  const owned = screen.getByRole('region', { name: 'Long term' })
  const list = within(owned).getByRole('list', { name: 'Long term' })
  expect(within(list).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'AppleSOME75.0%',
    'Vanguard FTSE All-WorldSOME25.0%',
  ])
  expect(within(owned).queryByText(/3[\s,.]?000/)).not.toBeInTheDocument()

  await userEvent.click(screen.getByRole('link', { name: 'Back to your view' }))
  expect(await screen.findByRole('link', { name: 'View as follower' })).toBeInTheDocument()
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
  expect(screen.getByText('Mostly ETFs.')).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})
