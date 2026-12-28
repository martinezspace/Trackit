import { cleanup, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import { rememberDemoTour } from '@/lib/introduced'
import { open } from '@/test/app'
import { account, backend, profile } from '@/test/backend'

beforeEach(() => {
  vi.spyOn(window, 'matchMedia').mockImplementation(
    (query) => Object.assign(new EventTarget(), { matches: query.includes('reduced-motion') }) as MediaQueryList,
  )
  localStorage.clear()
  backend.accounts = []
  backend.bankAccounts = []
  backend.profile = undefined
  return () => vi.restoreAllMocks()
})

const press = async (step: string, button: string) => {
  const card = await screen.findByRole('dialog', { name: step })
  await waitFor(() => expect(card).toHaveAttribute('aria-busy', 'false'))
  await userEvent.click(within(card).getByRole('button', { name: button }))
}

test('someone new is shown where to begin, once', async () => {
  open('/')
  const welcome = within(await screen.findByRole('dialog', { name: 'Welcome to TrackIt' }))
  expect(welcome.getByRole('link', { name: 'See the demo' })).toHaveAttribute('href', '/demo')
  await userEvent.click(welcome.getByRole('button', { name: 'Show me around' }))

  await press('Your investments go here', 'Next')
  await press('Your bank accounts go here', 'Next')
  await press('Other people, only if you want', 'Next')
  await press('This is where it all comes together', 'Start')
  expect(screen.getByRole('link', { name: 'Add investments' })).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

  cleanup()
  open('/')
  expect(await screen.findByRole('heading', { name: 'Add your first account' })).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test('someone who saw the demo here is only shown where to add their money', async () => {
  rememberDemoTour()
  open('/')
  await userEvent.click(await screen.findByRole('button', { name: 'Show me where' }))
  await press('Your investments go here', 'Next')
  await press('Your bank accounts go here', 'Start')
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test.each([
  ['an account', () => (backend.accounts = [account()])],
  ['a profile', () => (backend.profile = profile())],
])('someone with %s is not new', async (_, prepare) => {
  prepare()
  open('/')
  await waitFor(() => expect(document.querySelector('main h1, main h2')).not.toBeNull())
  await new Promise((resolve) => setTimeout(resolve, 100))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test('it can be skipped', async () => {
  open('/')
  await userEvent.click(await screen.findByRole('button', { name: 'Skip' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(Object.keys(localStorage).filter((key) => key.startsWith('introduced-'))).toHaveLength(1)
})
