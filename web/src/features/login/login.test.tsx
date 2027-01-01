import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { leaveFor } from '@/lib/leave'
import { open } from '@/test/app'
import { account, backend, server } from '@/test/backend'

vi.mock('@/lib/leave', () => ({ leaveFor: vi.fn<(url: string) => void>() }))

const issuer = 'https://login.example/pool'
const page = 'https://pages.login.example'

// What the services were sent, and what the login service was asked for
let tokensSent: (string | null)[] = []
let asked: Record<string, string>[] = []
let revoked: string[] = []
let lifetime = 900
let refuseRenewing = false

const part = (value: object) => btoa(JSON.stringify(value)).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '')
const idToken = () => {
  const now = Math.floor(Date.now() / 1000)
  return `${part({ alg: 'RS256' })}.${part({ iss: issuer, aud: 'web', sub: 'u1', email: 'someone@example.com', iat: now, exp: now + 900 })}.x`
}

const remember = ({ request }: { request: Request }) => {
  if (new URL(request.url).pathname.startsWith('/api/')) tokensSent.push(request.headers.get('Authorization'))
}

beforeEach(() => {
  vi.stubEnv('VITE_LOGIN_ISSUER', issuer)
  vi.stubEnv('VITE_LOGIN_CLIENT_ID', 'web')
  tokensSent = []
  asked = []
  revoked = []
  lifetime = 900
  refuseRenewing = false
  backend.accounts = [account()]
  server.events.on('request:start', remember)
  server.use(
    http.get(`${issuer}/.well-known/openid-configuration`, () =>
      HttpResponse.json({
        issuer,
        authorization_endpoint: `${page}/authorize`,
        token_endpoint: `${page}/token`,
        revocation_endpoint: `${page}/revoke`,
        end_session_endpoint: `${page}/logout`,
      }),
    ),
    http.post(`${page}/token`, async ({ request }) => {
      const body = Object.fromEntries(new URLSearchParams(await request.text()))
      asked.push(body)
      if (body.grant_type === 'refresh_token' && refuseRenewing) {
        return HttpResponse.json({ error: 'invalid_grant' }, { status: 400 })
      }
      return HttpResponse.json({
        access_token: `token-${asked.length}`,
        refresh_token: `renew-${asked.length}`,
        id_token: idToken(),
        token_type: 'Bearer',
        // Only the first one can be short
        expires_in: asked.length === 1 ? lifetime : 900,
      })
    }),
    http.post(`${page}/revoke`, async ({ request }) => {
      revoked.push(new URLSearchParams(await request.text()).get('token') ?? '')
      return new HttpResponse(null, { status: 200 })
    }),
  )
})

afterEach(() => {
  server.events.removeListener('request:start', remember)
  vi.mocked(leaveFor).mockClear()
  vi.unstubAllEnvs()
})

const leftFor = async () => {
  await waitFor(() => expect(leaveFor).toHaveBeenCalled())
  return new URL(vi.mocked(leaveFor).mock.lastCall![0])
}

/** Presses the button, and comes back from the login page as someone who typed the right password */
const logIn = async (address = '/settings/data') => {
  open(address)
  await userEvent.click(await screen.findByRole('button', { name: 'Continue' }))
  const { searchParams } = await leftFor()
  // The app starts afresh after leaving
  cleanup()
  open(`/login/finished?code=once&state=${searchParams.get('state')}`)
}

test('nobody sees a page before logging in, and nothing is asked for', async () => {
  open('/investments')
  expect(await screen.findByRole('heading', { name: 'Log in to TrackOwn' })).toBeInTheDocument()
  expect(screen.queryByRole('navigation', { name: 'Main menu' })).not.toBeInTheDocument()
  expect(tokensSent).toEqual([])
})

test('the landing page says what TrackOwn is, and leads to the demo and the login', async () => {
  open('/')
  expect(await screen.findByRole('heading', { level: 1, name: 'See what your money really does' })).toBeInTheDocument()
  expect(screen.getAllByRole('link', { name: 'Try the demo' })[0]).toHaveAttribute('href', '/demo')
  expect(screen.getByRole('heading', { name: 'Payments sort themselves' })).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: "It looks at your money. It can't touch it." })).toBeInTheDocument()
  expect(tokensSent).toEqual([])

  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  expect((await leftFor()).origin).toBe(new URL(page).origin)
})

test('every feature, the banks and the questions have a page each, for anyone', async () => {
  open('/')
  await userEvent.click(await screen.findByRole('link', { name: 'See all 12 features' }))
  expect(await screen.findByRole('heading', { level: 1, name: 'Everything TrackOwn does' })).toBeInTheDocument()
  expect(screen.getAllByRole('article')).toHaveLength(12)

  const menu = () => within(screen.getByRole('banner'))
  expect(menu().getByRole('link', { name: 'Features' })).toHaveAttribute('aria-current', 'page')
  await userEvent.click(menu().getByRole('link', { name: 'Questions' }))
  expect(await screen.findByRole('heading', { level: 1, name: 'Questions' })).toBeInTheDocument()
  expect(screen.getByText('Can TrackOwn move my money?')).toBeInTheDocument()

  await userEvent.click(menu().getByRole('link', { name: 'Banks and brokers' }))
  expect(await screen.findByText('Interactive Brokers')).toBeInTheDocument()
  expect(screen.queryByText('Can TrackOwn move my money?')).not.toBeInTheDocument()
  // The logos are free only with this link, and asking for the user's own instruments would need a login
  expect(screen.getByRole('link', { name: 'Logos by Elbstream' })).toHaveAttribute('href', 'https://elbstream.com')
  expect(tokensSent).toEqual([])
})

test('the index of features marks the one that was pressed, also when it cannot reach the top', async () => {
  open('/features')
  const index = within(await screen.findByRole('navigation', { name: 'Features' }))
  await userEvent.click(index.getByRole('link', { name: 'Show how, never how much' }))
  fireEvent.scroll(window)

  expect(index.getAllByRole('link').filter((link) => link.hasAttribute('aria-current')).map((link) => link.textContent)).toEqual([
    'Show how, never how much',
  ])
})

test('the login page is opened with a code challenge, without a secret', async () => {
  open('/investments')
  await userEvent.click(await screen.findByRole('button', { name: 'Continue' }))
  const { origin, pathname, searchParams } = await leftFor()
  expect(origin + pathname).toBe(`${page}/authorize`)
  expect(Object.fromEntries(searchParams)).toMatchObject({
    client_id: 'web',
    response_type: 'code',
    redirect_uri: `${window.location.origin}/login/finished`,
    code_challenge_method: 'S256',
  })
  expect(searchParams.has('client_secret')).toBe(false)
})

test('logging in leads back to the page that was opened, and every request carries the token', async () => {
  await logIn('/settings/data')
  expect(await screen.findByRole('button', { name: 'Log out' })).toBeInTheDocument()
  expect(screen.getByText('Logged in as someone@example.com')).toBeInTheDocument()
  expect(screen.queryByText('Test user')).not.toBeInTheDocument()
  expect(asked).toMatchObject([{ grant_type: 'authorization_code', code: 'once' }])
  expect(asked[0]!.code_verifier).toBeTruthy()
  await waitFor(() => expect(tokensSent.length).toBeGreaterThan(1))
  expect(new Set(tokensSent)).toEqual(new Set(['Bearer token-1']))
})

test('deleting everything logs out here and at Cognito', async () => {
  await logIn('/settings/data/delete')
  await userEvent.type(await screen.findByRole('textbox', { name: 'Type DELETE to confirm' }), 'DELETE')
  vi.mocked(leaveFor).mockClear()
  await userEvent.click(screen.getByRole('button', { name: 'Delete everything' }))

  expect((await leftFor()).pathname).toBe('/logout')
  expect(backend.deletedEverything).toBe(1)
  expect(await screen.findByRole('heading', { name: 'Log in to TrackOwn' })).toBeInTheDocument()
})

test('an answer that belongs to no login is refused', async () => {
  open('/login/finished?code=once&state=made-up')
  expect(await screen.findByRole('alert')).toHaveTextContent("Logging in didn't work")
  expect(asked).toEqual([])
})

test('a token about to expire is renewed once, however many requests need it', async () => {
  lifetime = 30
  await logIn()
  await screen.findByRole('button', { name: 'Log out' })
  await waitFor(() => expect(tokensSent.length).toBeGreaterThan(1))
  expect(new Set(tokensSent)).toEqual(new Set(['Bearer token-2']))
  expect(asked.map(({ grant_type }) => grant_type)).toEqual(['authorization_code', 'refresh_token'])
})

test('the login page comes back when the token can no longer be renewed', async () => {
  lifetime = 30
  refuseRenewing = true
  await logIn()
  expect(await screen.findByRole('heading', { name: 'Log in to TrackOwn' })).toBeInTheDocument()
  expect(await screen.findByRole('button', { name: 'Continue' })).toBeInTheDocument()
})

test('the login page comes back when a service refuses the token', async () => {
  server.use(
    http.get('*/api/investments/api/investment-accounts', () =>
      HttpResponse.json({ detail: 'Log in again' }, { status: 401 }),
    ),
  )
  await logIn()
  expect(await screen.findByRole('button', { name: 'Continue' })).toBeInTheDocument()
})

test('logging out also ends the login at the login service', async () => {
  await logIn()
  await userEvent.click(await screen.findByRole('button', { name: 'Log out' }))
  await waitFor(() => expect(vi.mocked(leaveFor).mock.lastCall![0]).toContain('/logout'))
  const { origin, pathname, searchParams } = await leftFor()
  expect(origin + pathname).toBe(`${page}/logout`)
  expect(Object.fromEntries(searchParams)).toEqual({ client_id: 'web', logout_uri: `${window.location.origin}/` })
  expect(revoked).toEqual(['renew-1'])
  expect(JSON.stringify(sessionStorage)).not.toContain('token-1')
})
