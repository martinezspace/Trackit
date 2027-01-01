import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { setPalette } from '@/lib/colours'
import { open } from '@/test/app'

// The tests don't load the styles, so the phone's bars are on the page as well
const sidebar = () => within(screen.getByRole('complementary'))

beforeEach(() => setPalette('dusk'))

test('the menu opens a page and marks it as current', async () => {
  open('/')
  await userEvent.click(sidebar().getByRole('link', { name: 'Investments' }))

  expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('Investments')
  expect(sidebar().getByRole('link', { name: 'Investments' })).toHaveAttribute('aria-current', 'page')
  expect(sidebar().getByRole('link', { name: 'Home' })).not.toHaveAttribute('aria-current')
  expect(document.title).toBe('Investments | TrackOwn')
})

test('an unknown address says so and leads back', async () => {
  open('/nothing-here')
  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent("There's nothing at this address")
  await userEvent.click(screen.getByRole('link', { name: 'Go to Home' }))

  expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('Welcome')
})

test('the language changes everywhere and is remembered', async () => {
  open('/settings/language')
  await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Language' }), 'Polski')

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Język i waluta')
  expect(sidebar().getByRole('link', { name: 'Inwestycje' })).toBeInTheDocument()
  expect(document.documentElement.lang).toBe('pl')
  expect(localStorage.getItem('language')).toBe('pl')
})

test('the colours change from the menu and from settings, and are remembered', async () => {
  open('/settings/colours')
  await userEvent.click(sidebar().getByRole('button', { name: 'Colours' }))
  await userEvent.click(within(await screen.findByRole('dialog', { name: 'Colours' })).getByRole('radio', { name: /Day/ }))

  expect(document.documentElement.dataset).toMatchObject({ palette: 'day', theme: 'light' })
  expect(localStorage.getItem('palette')).toBe('day')

  await userEvent.keyboard('{Escape}')
  const settings = within(screen.getByRole('main'))
  expect(settings.getByRole('radio', { name: /Day/ })).toBeChecked()
  await userEvent.click(settings.getByRole('radio', { name: /Night/ }))
  expect(document.documentElement.dataset).toMatchObject({ palette: 'night', theme: 'dark' })
})

test('other colours for the other part of the day are chosen in settings', async () => {
  open('/settings/colours')
  await userEvent.click(screen.getByRole('switch', { name: /Other colours/ }))
  await userEvent.selectOptions(screen.getByRole('combobox', { name: /Other colours/ }), 'Graphite')

  const saved = Object.values(JSON.parse(localStorage.getItem('colours')!) as Record<string, unknown>)
  expect(saved).toEqual(expect.arrayContaining(['dusk', 'graphite']))
})
