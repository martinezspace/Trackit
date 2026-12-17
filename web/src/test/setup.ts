import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, beforeEach } from 'vitest'
import { setLanguage } from '@/i18n'
import { resetBackend, server } from './backend'

// jsdom can't scroll and has no screen size. Tests get the phone's charts, while both menus are on the page.
window.scrollTo = () => {}
window.matchMedia = () => Object.assign(new EventTarget(), { matches: false }) as MediaQueryList

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
beforeEach(() => setLanguage('en'))
afterEach(() => {
  cleanup()
  server.resetHandlers()
  resetBackend()
  localStorage.clear()
})
afterAll(() => server.close())
