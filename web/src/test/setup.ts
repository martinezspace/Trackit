import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, beforeEach } from 'vitest'
import { setLanguage } from '@/i18n'
import { resetBackend, server } from './backend'

// jsdom can't scroll and has no screen size. Tests get the phone's charts, while both menus are on the page.
window.scrollTo = () => {}
Element.prototype.scrollIntoView = () => {}

// Lazily loaded parts, such as the calendar, can take longer than the default second on a busy CI machine
configure({ asyncUtilTimeout: 3000 })
window.matchMedia = () => Object.assign(new EventTarget(), { matches: false }) as MediaQueryList

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
beforeEach(() => setLanguage('en'))
afterEach(() => {
  cleanup()
  server.resetHandlers()
  resetBackend()
  localStorage.clear()
  sessionStorage.clear()
})
afterAll(() => server.close())
