import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, beforeEach } from 'vitest'
import { setLanguage } from '@/i18n'
import { currentTestUser } from '@/lib/devUser'
import { rememberIntroduced } from '@/lib/introduced'
import { forgetTrail } from '@/lib/trail'
import { resetBackend, server } from './backend'
import { matchMedia, resetScreen } from './screen'

// jsdom can't scroll and has no screen size. Tests get the computer's pages, while both menus are there.
window.scrollTo = () => {}
Element.prototype.scrollIntoView = () => {}

// Lazily loaded parts, such as the calendar, can take longer than the default second on a busy CI machine
configure({ asyncUtilTimeout: 3000 })
// Nor does it know what's in view, so everything counts as being there
window.IntersectionObserver = class {
  tell: IntersectionObserverCallback
  constructor(tell: IntersectionObserverCallback) {
    this.tell = tell
  }
  observe = (target: Element) => this.tell([{ target, isIntersecting: true } as IntersectionObserverEntry], this as unknown as IntersectionObserver)
  disconnect = () => {}
} as unknown as typeof IntersectionObserver
// Nothing here has a size, so nothing changes it
window.ResizeObserver = class {
  observe = () => {}
  unobserve = () => {}
  disconnect = () => {}
}
window.matchMedia = matchMedia

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
beforeEach(() => {
  setLanguage('en')
  // Only its own tests are about someone new, who would be greeted first
  rememberIntroduced(currentTestUser())
})
afterEach(() => {
  cleanup()
  server.resetHandlers()
  resetBackend()
  resetScreen()
  localStorage.clear()
  sessionStorage.clear()
  forgetTrail()
})
afterAll(() => server.close())
