import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import { open } from '@/test/app'
import { backend, person, post, profile } from '@/test/backend'

const ola = () => person({ userId: 'o', handle: 'ola', displayName: 'Ola' })
const kasia = () => person({ userId: 'k', handle: 'kasia', displayName: 'Kasia' })

test('someone found by name is asked to be followed, and stays "Requested" until they accept', async () => {
  backend.profile = profile()
  backend.people = [ola(), kasia()]
  open('/social/people')

  await userEvent.type(await screen.findByRole('searchbox', { name: 'Name or handle' }), 'ol')
  const found = await screen.findByRole('list', { name: 'People found' })
  expect(within(found).getAllByRole('listitem')).toHaveLength(1)

  await userEvent.click(within(found).getByRole('button', { name: 'Follow: Ola' }))

  expect(await within(found).findByRole('button', { name: 'Requested: Ola' })).toBeInTheDocument()
  expect(backend.personActions).toEqual(['follow ola'])
})

test('a request is accepted from the profile, and the person then counts as a follower', async () => {
  backend.profile = profile()
  backend.people = [person({ ...kasia(), requestedYou: true })]
  open('/profile')

  await userEvent.click(await screen.findByRole('link', { name: '1 follow request' }))
  const window = await screen.findByRole('dialog', { name: 'Followers and following' })
  await userEvent.click(within(window).getByRole('button', { name: 'Accept: Kasia' }))

  expect(await within(window).findByText('No requests wait for an answer.')).toBeInTheDocument()
  await userEvent.keyboard('{Escape}')
  expect(await screen.findByRole('link', { name: '1 follower' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /follow request/ })).not.toBeInTheDocument()
})

test('a follower is marked as one and can be removed from the list of followers', async () => {
  backend.profile = profile()
  backend.people = [person({ ...ola(), followsYou: true })]
  open('/profile/followers')
  const window = await screen.findByRole('dialog', { name: 'Followers and following' })

  expect(await within(window).findByRole('list', { name: 'Followers' })).toBeInTheDocument()
  await userEvent.click(within(window).getByRole('button', { name: 'Remove: Ola' }))

  expect(await within(window).findByText(/Nobody follows you yet/)).toBeInTheDocument()
  expect(backend.personActions).toEqual(['remove ola'])
})

test('on the page of a friend, unfollowing leaves them following the user', async () => {
  backend.profile = profile()
  backend.people = [person({ ...ola(), bio: 'Index funds.', following: 'FOLLOWING', followsYou: true })]
  backend.personCounts = { ola: { followers: 3, following: 1 } }
  open('/people/ola')

  expect(await screen.findByRole('heading', { level: 1, name: 'Ola' })).toBeInTheDocument()
  expect(screen.getByText('follows you')).toBeInTheDocument()
  expect(screen.getByText('3 followers')).toBeInTheDocument()
  expect(screen.getByText('@ola, Index funds.')).toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: 'Following' }))
  await userEvent.click(await screen.findByRole('menuitem', { name: 'Unfollow' }))

  expect(await screen.findByRole('button', { name: 'Follow back: Ola' })).toBeInTheDocument()
  expect(screen.getByText('follows you')).toBeInTheDocument()
})

test('a request can be answered on the page of the person who sent it', async () => {
  backend.profile = profile()
  backend.people = [person({ ...kasia(), requestedYou: true })]
  open('/people/kasia')

  expect(await screen.findByText('Kasia wants to follow you.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Decline: Kasia' }))

  await waitFor(() => expect(screen.queryByText('Kasia wants to follow you.')).not.toBeInTheDocument())
  expect(backend.personActions).toEqual(['decline kasia'])
})

test('blocking someone is asked first, then leads to People, where it can be taken back', async () => {
  backend.profile = profile()
  backend.people = [ola()]
  open('/people/ola')

  await userEvent.click(await screen.findByRole('button', { name: 'More' }))
  await userEvent.click(await screen.findByRole('menuitem', { name: 'Block' }))
  const window = await screen.findByRole('dialog', { name: 'Block Ola?' })
  await userEvent.click(within(window).getByRole('button', { name: 'Block' }))

  expect(await screen.findByText('Ola is blocked. You can unblock them here at any time.')).toBeInTheDocument()
  expect(backend.blocked.map(({ handle }) => handle)).toEqual(['ola'])
  await userEvent.click(await screen.findByRole('button', { name: 'Unblock: Ola' }))

  await waitFor(() => expect(screen.queryByRole('region', { name: 'Blocked people' })).not.toBeInTheDocument())
  expect(backend.personActions).toEqual(['block ola', 'unblock ola'])
})

test('following without a profile says to make one first', async () => {
  backend.people = [ola()]
  open('/people/ola')

  await userEvent.click(await screen.findByRole('button', { name: 'Follow: Ola' }))

  expect(await screen.findByText('Make your profile first')).toBeInTheDocument()
})

test('a handle nobody has, or someone hidden by blocking, shows nobody', async () => {
  open('/people/nobody')

  expect(await screen.findByRole('heading', { level: 1, name: 'Nobody here' })).toBeInTheDocument()
})

test('the user’s own handle opens their profile', async () => {
  backend.profile = profile()
  open('/people/marcin')

  expect(await screen.findByRole('link', { name: 'Edit profile' })).toBeInTheDocument()
})

test('followers see how many follow and are followed, without the lists', async () => {
  backend.profile = profile()
  backend.people = [person({ ...ola(), followsYou: true, following: 'FOLLOWING' })]
  open('/profile?view=follower')

  expect(await screen.findByText('1 follower')).toBeInTheDocument()
  expect(screen.getByText('1 following')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: '1 follower' })).not.toBeInTheDocument()
})

test('the page of someone the user follows shows only what they share, in the main currency', async () => {
  localStorage.setItem('mainCurrency', 'EUR')
  backend.profile = profile()
  backend.people = [person({ ...ola(), following: 'FOLLOWING' })]
  backend.personNumbers = {
    ola: {
      sharing: { ...profile().sharing, netWorthGrowth: false },
      savingsRate: '0.250',
      performance: { returnPct: '8.00', priceReturnPct: '6.50', putInReturnPct: '7.10', pricePutInReturnPct: '5.90', investedDays: 300 },
      accounts: [
        {
          accountType: 'IKE',
          broker: 'XTB',
          accountName: null,
          performance: { returnPct: '12.00', priceReturnPct: '10.00', putInReturnPct: '11.00', pricePutInReturnPct: '9.00', investedDays: 300 },
          holdings: [
            { instrumentId: 'i1', name: 'Apple', ticker: 'AAPL', share: '0.700' },
            { instrumentId: 'i2', name: 'Vanguard FTSE All-World', ticker: 'VWCE', share: '0.250' },
            { instrumentId: null, name: '', ticker: null, share: '0.050' },
          ],
        },
      ],
    },
  }
  open('/people/ola')

  const numbers = await screen.findByRole('list', { name: 'What Ola shares' })
  expect(within(numbers).getByText('25.0%')).toBeInTheDocument()
  expect(within(numbers).getByText('+5.9%')).toBeInTheDocument()
  expect(within(numbers).queryByText('Net worth')).not.toBeInTheDocument()
  expect(within(numbers).queryByText('Net worth grew')).not.toBeInTheDocument()
  expect(within(numbers).queryByRole('button')).not.toBeInTheDocument()
  const owned = within(screen.getByRole('region', { name: 'IKE · XTB' }))
  expect(owned.getByText('+9.0%')).toBeInTheDocument()
  expect(owned.getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'Apple 70.0%',
    'Vanguard FTSE All-World 25.0%',
    'Cash 5.0%',
  ])
  expect(backend.numbersRequests.at(-1)?.currency).toBe('EUR')
})

test('someone who shares nothing says so', async () => {
  backend.profile = profile()
  backend.people = [person({ ...ola(), following: 'FOLLOWING' })]
  open('/people/ola')

  expect(await screen.findByText('Ola shares no numbers.')).toBeInTheDocument()
})

test('numbers aren’t asked for before the person accepts', async () => {
  backend.profile = profile()
  backend.people = [person({ ...ola(), following: 'REQUESTED' }), person({ ...kasia() })]
  open('/people/ola')

  expect(await screen.findByText("You'll see what Ola shares once they accept your request.")).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Requested: Ola' }))
  expect(await screen.findByText('Follow Ola to see the numbers they share.')).toBeInTheDocument()
  expect(backend.numbersRequests).toEqual([])
})

test('a followed person\'s posts are on their page', async () => {
  backend.profile = profile()
  backend.people = [person({ ...ola(), following: 'FOLLOWING' })]
  backend.posts = [post({ body: 'Why I bought Novo.' })]
  open('/people/ola')

  const posts = await screen.findByRole('feed', { name: 'Posts' })
  expect(within(posts).getByText('Why I bought Novo.')).toBeInTheDocument()
})
