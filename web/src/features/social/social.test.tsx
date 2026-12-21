import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { backend, comment, offeredTrade, person, post, profile } from '@/test/backend'

test('without a profile, Social asks for one first', async () => {
  open('/social')

  expect(await screen.findByText(/Make your profile first/)).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Make your profile' })).toHaveAttribute('href', '/profile')
})

test('the feed shows what a trade did to the author\'s portfolio, in percent, and their words', async () => {
  backend.profile = profile()
  backend.posts = [
    post({
      instrumentId: 'n',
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
  expect(within(card).getByText("of Ola's IKE · XTB")).toBeInTheDocument()
  expect(within(card).getByText('on purpose', { selector: 'strong' })).toBeInTheDocument()
  const split = within(card).getByRole('list', { name: 'Portfolio before and after' })
  expect(within(split).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'NVO0.0% → 3.0%',
    'VWCE90.0% → 88.0%',
    'Cash10.0% → 9.0%',
  ])
  expect(within(card).queryByRole('button', { name: /All .* holdings/ })).not.toBeInTheDocument()
  expect(within(card).queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument()
})

test('a post shows the biggest holdings, and all of them in a window', async () => {
  backend.profile = profile()
  const others = ['AAPL', 'MSFT', 'GOOGL', 'AMZN', 'META', 'NVDA'].map((ticker, index) => ({
    instrumentId: ticker,
    name: ticker,
    ticker,
    percentBefore: String(20 - index),
    percentAfter: String(20 - index),
  }))
  backend.posts = [
    post({
      instrumentId: 'n',
      split: [
        ...others,
        { instrumentId: 'n', name: 'Novo Nordisk', ticker: 'NVO', percentBefore: null, percentAfter: '3.0' },
      ],
    }),
  ]
  open('/social')

  const card = await screen.findByRole('article', { name: 'Ola' })
  const split = within(card).getByRole('list', { name: 'Portfolio before and after' })
  expect(within(split).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'NVO0.0% → 3.0%',
    'AAPL20.0%',
    'MSFT19.0%',
    'GOOGL18.0%',
    'AMZN17.0%',
  ])
  await userEvent.click(within(card).getByRole('button', { name: 'All 7 holdings' }))

  const window = await screen.findByRole('dialog', { name: 'Portfolio before and after' })
  expect(within(window).getAllByRole('listitem')).toHaveLength(7)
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
  expect(within(feed).getByText('of your IKE · XTB')).toBeInTheDocument()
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

test('a post from before accounts were shared one by one is of the whole portfolio', async () => {
  backend.profile = profile()
  backend.posts = [post({ accountType: null, broker: null })]
  open('/social')

  expect(await screen.findByText("of Ola's portfolio")).toBeInTheDocument()
})

test('without trades in shared accounts, writing a post points to choosing them', async () => {
  backend.profile = profile()
  open('/social/write')

  const window = await screen.findByRole('dialog', { name: 'Write a post' })
  expect(await within(window).findByText('Only trades in accounts you share can be posted about.')).toBeInTheDocument()
  expect(within(window).getByRole('link', { name: 'Choose accounts' })).toHaveAttribute('href', '/settings#sharing')
})

test('a post\'s comments are on its page, where the user adds one, and changes and deletes their own', async () => {
  backend.profile = profile()
  backend.posts = [post({ comments: 1 })]
  backend.comments = { 'post-1': [comment()] }
  open('/social')

  await userEvent.click(await screen.findByRole('link', { name: '1 comment' }))

  const list = await screen.findByRole('list', { name: 'Comments' })
  expect(within(list).getByText('Good call.')).toBeInTheDocument()
  expect(within(list).queryByRole('button', { name: /Delete/ })).not.toBeInTheDocument()
  await userEvent.type(screen.getByRole('textbox', { name: 'Your comment' }), 'Agreed, **small** is fine.')
  await userEvent.click(screen.getByRole('button', { name: 'Comment' }))

  expect(await within(list).findByText('small', { selector: 'strong' })).toBeInTheDocument()
  expect(screen.getByRole('textbox', { name: 'Your comment' })).toHaveValue('')
  await userEvent.click(within(list).getByRole('button', { name: 'Edit' }))
  const change = within(list).getByRole('textbox', { name: 'Change your comment' })
  await userEvent.clear(change)
  await userEvent.type(change, 'Agreed.')
  await userEvent.click(within(list).getByRole('button', { name: 'Save' }))
  expect(await within(list).findByText('Agreed.')).toBeInTheDocument()
  expect(within(list).getByText(/edited/)).toBeInTheDocument()

  await userEvent.click(within(list).getByRole('button', { name: 'Delete the comment of Marcin' }))
  const confirm = await screen.findByRole('dialog', { name: 'Delete this comment?' })
  await userEvent.click(within(confirm).getByRole('button', { name: 'Delete' }))

  await expect.poll(() => within(list).queryByText('Agreed.')).toBeNull()
  expect(backend.comments['post-1']).toHaveLength(1)
})

test('the author of a post can delete someone else\'s comment on it', async () => {
  backend.profile = profile()
  backend.posts = [post({ mine: true, comments: 1 })]
  backend.comments = { 'post-1': [comment({ canDelete: true })] }
  open('/social/posts/post-1')

  const list = await screen.findByRole('list', { name: 'Comments' })
  expect(within(list).queryByRole('button', { name: 'Edit' })).not.toBeInTheDocument()
  await userEvent.click(within(list).getByRole('button', { name: 'Delete the comment of Adam' }))
  const confirm = await screen.findByRole('dialog', { name: 'Delete this comment?' })
  expect(confirm).toHaveTextContent("They won't be told.")
  await userEvent.click(within(confirm).getByRole('button', { name: 'Delete' }))

  expect(await screen.findByText('No comments yet.')).toBeInTheDocument()
})
