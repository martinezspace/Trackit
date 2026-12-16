import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, beforeEach } from 'vitest'
import { setLanguage } from '@/i18n'
import { resetBackend, server } from './backend'

// jsdom can't scroll
window.scrollTo = () => {}

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
beforeEach(() => setLanguage('en'))
afterEach(() => {
  cleanup()
  server.resetHandlers()
  resetBackend()
})
afterAll(() => server.close())
