import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { open } from '@/test/app'
import { backend, comment, notification, person, post, profile } from '@/test/backend'

const sidebar = () => within(screen.getAllByRole('complementary')[0]!)
const list = (name = 'New') => screen.findByRole('list', { name })

const adam = person({ userId: 'adam', handle: 'adam', displayName: 'Adam' })

beforeEach(() => {
  backend.profile = profile()
})

test('Social says how many are new in both menus, and leads to them', async () => {
  backend.notifications = [notification(), notification({ id: 'c2', at: '2026-12-19T10:00:00Z' })]
  backend.seenUntil = '2026-12-19T12:00:00Z'
  open('/settings/data')

  const social = await sidebar().findByRole('link', { name: 'Social, 1 new' })
  expect(screen.getAllByRole('link', { name: 'Social, 1 new' })).toHaveLength(2)
  await userEvent.click(social)
  await userEvent.click(await screen.findByRole('link', { name: 'Notifications, 1 new' }))

  expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('Notifications')
  expect(sidebar().getByRole('link', { name: /Social/ })).toHaveAttribute('aria-current', 'page')
  expect(within(await list()).getAllByRole('listitem')).toHaveLength(1)
  expect(within(await list('Earlier')).getAllByRole('listitem')).toHaveLength(1)
})

test('opening the page marks everything as seen, and what was new stays marked until leaving', async () => {
  backend.notifications = [notification(), notification({ id: 'c2', at: '2026-12-19T10:00:00Z' })]
  backend.seenUntil = '2026-12-19T12:00:00Z'
  open('/social/notifications')

  expect(within(await list()).getAllByRole('listitem')).toHaveLength(1)
  expect(within(await list('Earlier')).getAllByRole('listitem')).toHaveLength(1)
  await waitFor(() => expect(backend.seenUntil).toBe('2026-12-20T10:00:00Z'))
  expect(await sidebar().findByRole('link', { name: 'Social' })).toBeInTheDocument()
  expect(screen.getByRole('list', { name: 'New' })).toBeInTheDocument()

  await userEvent.click(sidebar().getByRole('link', { name: 'Social' }))
  await userEvent.click(await screen.findByRole('link', { name: 'Notifications' }))
  expect(within(await list('Earlier')).getAllByRole('listitem')).toHaveLength(2)
  expect(screen.queryByRole('list', { name: 'New' })).not.toBeInTheDocument()
})

test('a request is answered right there, and offers to follow back', async () => {
  backend.people = [{ ...adam, requestedYou: true }]
  backend.notifications = [notification({ id: 'r', type: 'FOLLOW_REQUEST', person: adam, comment: undefined })]
  open('/social/notifications')

  const item = within(await list())
  expect(item.getByRole('link', { name: /Adam wants to follow you/ })).toHaveAttribute('href', '/people/adam')
  await userEvent.click(item.getByRole('button', { name: 'Accept: Adam' }))

  expect(await item.findByText('Adam follows you.')).toBeInTheDocument()
  expect(item.queryByRole('button', { name: 'Accept: Adam' })).not.toBeInTheDocument()
  await userEvent.click(item.getByRole('button', { name: 'Follow back: Adam' }))
  expect(await item.findByRole('button', { name: 'Requested: Adam' })).toBeInTheDocument()
  expect(backend.personActions).toEqual(['accept adam', 'follow adam'])
})

test('an accepted request and comments say what happened, without the formatting', async () => {
  backend.notifications = [
    notification({
      comment: {
        id: 'c1',
        body: '- Good **call**, see [this](https://example.com)',
        postId: 'post-1',
        instrumentName: 'ASML',
        onOwnPost: true,
      },
    }),
    notification({
      id: 'c2',
      person: adam,
      comment: { id: 'c2', body: 'Why?', postId: 'post-2', instrumentName: 'Netflix', onOwnPost: false },
    }),
    notification({ id: 'a', type: 'REQUEST_ACCEPTED', person: adam, comment: undefined }),
  ]
  open('/social/notifications')

  const items = within(await list())
  expect(items.getByText('Ola commented on your post about ASML.')).toBeInTheDocument()
  expect(items.getByText(/“Good call, see this”/)).toBeInTheDocument()
  expect(items.getByText('Adam also commented on the post about Netflix.')).toBeInTheDocument()
  expect(items.getByText('Adam accepted your request. You can see what they share now.')).toBeInTheDocument()
})

test('a comment\'s notification leads to the comment under its post', async () => {
  backend.posts = [post({ id: 'post-1' })]
  backend.comments = { 'post-1': [comment({ id: 'comment-1', body: 'Good call.' })] }
  backend.notifications = [notification()]
  const scrolledTo: string[] = []
  const original = Element.prototype.scrollIntoView
  Element.prototype.scrollIntoView = function (this: Element) {
    scrolledTo.push(this.id)
  }
  open('/social/notifications')
  await userEvent.click(within(await list()).getByRole('link', { name: /Ola commented/ }))

  expect(await screen.findByRole('list', { name: 'Comments' })).toBeInTheDocument()
  expect(scrolledTo).toContain('comment-comment-1')
  Element.prototype.scrollIntoView = original
})

test('older ones are loaded when asked for', async () => {
  backend.notifications = Array.from({ length: 25 }, (_, index) =>
    notification({ id: `c${index}`, at: `2026-12-${String(28 - index).padStart(2, '0')}T10:00:00Z` }),
  )
  open('/social/notifications')
  expect(within(await list()).getAllByRole('listitem')).toHaveLength(20)

  await userEvent.click(screen.getByRole('button', { name: 'Show older' }))

  await waitFor(() => expect(screen.getByRole('list', { name: 'New' }).children).toHaveLength(25))
  expect(screen.queryByRole('button', { name: 'Show older' })).not.toBeInTheDocument()
})

test('with nothing to tell, it says so', async () => {
  open('/social/notifications')
  expect(await screen.findByText(/Nothing yet/)).toBeInTheDocument()
})

test('without a profile, it asks for one first', async () => {
  backend.profile = undefined
  open('/social/notifications')
  expect(await screen.findByRole('link', { name: 'Make profile' })).toHaveAttribute('href', '/profile')
})
