import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { backend, offeredTrade, person, post, profile } from '@/test/backend'

test('without a profile, Social asks for one first', async () => {
  open('/social')

  expect(await screen.findByText(/Make your profile first/)).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Make your profile' })).toHaveAttribute('href', '/profile')
})

test('the feed shows what a trade did to the author\'s portfolio, in percent, and their words', async () => {
  backend.profile = profile()
  backend.posts = [
    post({
      body: 'Small **on purpose**.',
      split: [
        { instrumentId: 'v', name: 'Vanguard', ticker: 'VWCE', percentBefore: '90.0', percentAfter: '88.0' },
        { instrumentId: 'n', name: 'Novo Nordisk', ticker: 'NVO', percentBefore: null, percentAfter: '3.0' },
        { instrumentId: null, name: '', ticker: null, percentBefore: '10.0', percentAfter: '9.0' },
      ],
    }),
  ]
  open('/social')

  const feed = await screen.findByRole('feed', { name: 'Posts from you and the people you follow' })
  const card = within(feed).getByRole('article', { name: 'Ola' })
  expect(within(card).getByText('New position')).toBeInTheDocument()
  expect(within(card).getByText('Novo Nordisk')).toBeInTheDocument()
  expect(within(card).getByText("of Ola's portfolio")).toBeInTheDocument()
  expect(within(card).getByText('on purpose', { selector: 'strong' })).toBeInTheDocument()
  const split = within(card).getByRole('list', { name: 'Portfolio before and after' })
  expect(within(split).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'VWCE90.0% → 88.0%',
    'NVO0.0% → 3.0%',
    'Cash10.0% → 9.0%',
  ])
  expect(within(card).queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument()
})

test('a recent trade is offered, written about and published to the feed', async () => {
  backend.profile = profile()
  backend.offeredTrades = [offeredTrade()]
  open('/social')

  const prompt = await screen.findByRole('region', { name: 'Trades to write about' })
  expect(within(prompt).getByText('You bought 1 ASML on 19 Dec 2026')).toBeInTheDocument()
  await userEvent.click(within(prompt).getByRole('link', { name: 'Write a post' }))

  const window = await screen.findByRole('dialog', { name: 'Write a post' })
  expect(within(window).getByRole('radio', { name: /You bought 1 ASML/ })).toBeChecked()
  const text = within(window).getByRole('textbox', { name: 'Why did you do it?' })
  await userEvent.type(text, 'Chips')
  await userEvent.click(within(window).getByRole('button', { name: 'Bold' }))
  expect(text).toHaveValue('Chips****')
  await userEvent.clear(text)
  await userEvent.type(text, 'Chips are the new oil.')
  await userEvent.click(within(window).getByRole('button', { name: 'Publish' }))

  const feed = await screen.findByRole('feed')
  expect(await within(feed).findByText('Chips are the new oil.')).toBeInTheDocument()
  expect(within(feed).getByText('of your portfolio')).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(screen.queryByRole('region', { name: 'Trades to write about' })).not.toBeInTheDocument()
})

test('"Not now" stops offering the trades', async () => {
  backend.profile = profile()
  backend.offeredTrades = [offeredTrade(), offeredTrade({ tradeId: 'trade-2', side: 'SELL', instrumentName: 'Meta' })]
  open('/social')

  const prompt = await screen.findByRole('region', { name: 'Trades to write about' })
  expect(within(prompt).getByText('2 trades are waiting for a post')).toBeInTheDocument()
  await userEvent.click(within(prompt).getByRole('button', { name: 'Not now' }))

  await expect.poll(() => screen.queryByRole('region', { name: 'Trades to write about' })).toBeNull()
  expect(backend.dismissedTrades).toEqual(['trade-1', 'trade-2'])
})

test('the user changes their own post, which then shows as edited, and deletes it', async () => {
  backend.profile = profile()
  backend.posts = [post({ mine: true, author: { userId: 'me', handle: 'marcin', displayName: 'Marcin' } })]
  open('/social')

  const card = await screen.findByRole('article', { name: 'Marcin' })
  await userEvent.click(within(card).getByRole('link', { name: 'Edit' }))
  const window = await screen.findByRole('dialog', { name: 'Edit the post' })
  const text = within(window).getByRole('textbox', { name: 'Why did you do it?' })
  await userEvent.clear(text)
  await userEvent.type(text, 'Still small.')
  await userEvent.click(within(window).getByRole('button', { name: 'Save' }))

  const changed = await screen.findByRole('article', { name: 'Marcin' })
  expect(await within(changed).findByText('Still small.')).toBeInTheDocument()
  expect(within(changed).getByText(/edited/)).toBeInTheDocument()

  await userEvent.click(within(changed).getByRole('link', { name: 'Delete' }))
  const confirm = await screen.findByRole('dialog', { name: 'Delete this post?' })
  await userEvent.click(within(confirm).getByRole('button', { name: 'Delete' }))

  expect(await screen.findByText('The post was deleted.')).toBeInTheDocument()
  expect(await screen.findByText(/No posts yet/)).toBeInTheDocument()
})

test('people followed by those the user follows are suggested, and requests are answered beside the feed', async () => {
  backend.profile = profile()
  backend.people = [person({ userId: 'k', handle: 'kasia', displayName: 'Kasia', requestedYou: true })]
  backend.suggestions = [
    {
      person: person({ userId: 'a', handle: 'adam', displayName: 'Adam' }),
      followedBy: ['Ola', 'Kasia'],
      followedByCount: 3,
    },
  ]
  open('/social')

  const people = await screen.findByRole('complementary', { name: 'People' })
  expect(await within(people).findByText('Followed by Ola, Kasia and 1 other')).toBeInTheDocument()
  await userEvent.click(within(people).getByRole('button', { name: 'Accept: Kasia' }))

  expect(backend.personActions).toEqual(['accept kasia'])
})
