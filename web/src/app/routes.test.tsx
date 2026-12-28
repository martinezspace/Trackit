import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test } from 'vitest'
import { setTheme } from '@/lib/theme'
import { open } from '@/test/app'

// The tests don't load the styles, so the phone's bars are on the page as well
const sidebar = () => within(screen.getByRole('complementary'))

beforeEach(() => setTheme('dark'))

test('the menu opens a page and marks it as current', async () => {
  open('/')
  await userEvent.click(sidebar().getByRole('link', { name: 'Investments' }))

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Investments')
  expect(sidebar().getByRole('link', { name: 'Investments' })).toHaveAttribute('aria-current', 'page')
  expect(sidebar().getByRole('link', { name: 'Dashboard' })).not.toHaveAttribute('aria-current')
  expect(document.title).toBe('Investments | TrackIt')
})

test('an unknown address says so and leads back', async () => {
  open('/nothing-here')
  await userEvent.click(screen.getByRole('link', { name: 'Go to the dashboard' }))

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Dashboard')
})

test('the language changes everywhere and is remembered', async () => {
  open('/settings/display')
  await userEvent.click(screen.getByRole('button', { name: 'Polski' }))

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Wygląd')
  expect(sidebar().getByRole('link', { name: 'Inwestycje' })).toBeInTheDocument()
  expect(document.documentElement.lang).toBe('pl')
  expect(localStorage.getItem('language')).toBe('pl')
})

test('the theme changes from the sidebar and from settings, and is remembered', async () => {
  open('/settings/display')
  await userEvent.click(sidebar().getByRole('button', { name: 'Light theme' }))

  expect(document.documentElement.dataset.theme).toBe('light')
  expect(localStorage.getItem('theme')).toBe('light')
  expect(screen.getByRole('button', { name: 'Light' })).toHaveAttribute('aria-pressed', 'true')

  await userEvent.click(screen.getByRole('button', { name: 'Dark' }))
  expect(document.documentElement.dataset.theme).toBe('dark')
  expect(sidebar().getByRole('button', { name: 'Light theme' })).toBeInTheDocument()
})

test('pressing the chosen theme again keeps it chosen', async () => {
  open('/settings/display')
  await userEvent.click(screen.getByRole('button', { name: 'Dark' }))

  expect(screen.getByRole('button', { name: 'Dark' })).toHaveAttribute('aria-pressed', 'true')
  expect(document.documentElement.dataset.theme).toBe('dark')
})
