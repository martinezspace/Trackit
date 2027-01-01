import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { backend, comment, offeredTrade, person, post, profile } from '@/test/backend'

test('without a profile, Social asks for one first', async () => {
  open('/social')

  expect(await screen.findByText(/Make your profile first/)).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Make profile' })).toHaveAttribute('href', '/profile')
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
  const card = within(feed).getByRole('article', { name: 'New: Novo Nordisk' })
  expect(within(card).getByRole('link', { name: 'Ola' })).toHaveAttribute('href', '/people/ola')
  expect(within(card).getByText('New position')).toBeInTheDocument()
  expect(within(card).getByText(/in IKE · XTB$/)).toBeInTheDocument()
  expect(within(card).getByText('on purpose', { selector: 'strong' })).toBeInTheDocument()
  expect(within(card).getByText('From 0.0% to 3.0% of the account')).toBeInTheDocument()
  expect(within(card).queryByRole('link', { name: 'Edit' })).not.toBeInTheDocument()
})

test('a post says on its page what the whole account looks like after the trade, when the author shows it', async () => {
  backend.profile = profile()
  const others = Object.entries({ Apple: '22', Microsoft: '20', Google: '17', Amazon: '14', Meta: '13', Nvidia: '11' }).map(
    ([name, percent]) => ({ instrumentId: name, name, ticker: name.slice(0, 4), percentBefore: percent, percentAfter: percent }),
  )
  backend.posts = [
    post({
      instrumentId: 'n',
      split: [
        { instrumentId: 'n', name: 'Novo Nordisk', ticker: 'NVO', percentBefore: null, percentAfter: '3.0' },
        ...others,
        { instrumentId: 'gone', name: 'Sold before', ticker: 'GONE', percentBefore: '2.0', percentAfter: null },
      ],
    }),
  ]
  open('/social')
  await userEvent.click(await screen.findByRole('link', { name: 'New: Novo Nordisk' }))

  const after = within(await screen.findByRole('region', { name: "Ola's IKE · XTB after it" }))
  expect(after.getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'Apple 22.0%',
    'Microsoft 20.0%',
    'Google 17.0%',
    'Amazon 14.0%',
    'Meta 13.0%',
    '2 others 14.0%',
  ])
  await userEvent.click(after.getByRole('button', { name: /2 others/ }))

  const window = await screen.findByRole('dialog', { name: "Ola's IKE · XTB after it" })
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
  expect(within(window).getByRole('combobox', { name: 'Which trade' })).toHaveDisplayValue('You bought 1 ASML on 19 Dec 2026')
  expect(within(window).getByText(/In percent only: never amounts or how many shares/)).toBeInTheDocument()
  await userEvent.click(within(window).getByRole('switch', { name: 'Show the whole circle' }))
  await waitFor(() => expect(within(window).getByRole('switch', { name: 'Show the whole circle' })).toBeChecked())
  expect(backend.sharingChanges).toEqual([{ portfolioInPosts: true }])
  const text = within(window).getByRole('textbox', { name: 'Why did you do it?' })
  await userEvent.type(text, 'Chips')
  await userEvent.click(within(window).getByRole('button', { name: 'Bold' }))
  expect(text).toHaveValue('Chips****')
  await userEvent.clear(text)
  await userEvent.type(text, 'Chips are the new oil.')
  await userEvent.click(within(window).getByRole('button', { name: 'Publish' }))

  const feed = await screen.findByRole('feed')
  expect(await within(feed).findByText('Chips are the new oil.')).toBeInTheDocument()
  expect(within(feed).getByText(/in IKE · XTB$/)).toBeInTheDocument()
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
  open('/social/posts/post-1')

  const card = await screen.findByRole('article', { name: 'New: Novo Nordisk' })
  await userEvent.click(within(card).getByRole('link', { name: 'Edit' }))
  const window = await screen.findByRole('dialog', { name: 'Edit the post' })
  const text = within(window).getByRole('textbox', { name: 'Why did you do it?' })
  await userEvent.clear(text)
  await userEvent.type(text, 'Still small.')
  await userEvent.click(within(window).getByRole('button', { name: 'Save' }))

  const changed = await screen.findByRole('article', { name: 'New: Novo Nordisk' })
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

  expect(await screen.findByText(/in the whole portfolio$/)).toBeInTheDocument()
})

test('without trades in shared accounts, writing a post points to choosing them', async () => {
  backend.profile = profile()
  open('/social/write')

  const window = await screen.findByRole('dialog', { name: 'Write a post' })
  expect(await within(window).findByText(/Only trades in accounts you share can be posted about/)).toBeInTheDocument()
  expect(within(window).getByRole('link', { name: 'Go to Profile' })).toHaveAttribute('href', '/profile')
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
