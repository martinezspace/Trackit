/**
 * Only on your own machine: the dev server sends requests as you, or as one of the made-up people that
 * social-service adds locally, so that following and what followers see can be tried from both sides.
 * The choice is a cookie, which the dev server reads (vite.config.ts). The app itself never sends a user.
 *
 * Opened from another device on the home network (npm run dev -- --host), the app starts as Guest, a real user with
 * nothing in it yet, so that a visitor doesn't open your accounts by accident. It isn't protection: they can switch.
 */
export const testUsers = [
  { id: '00000000-0000-0000-0000-000000000001', name: 'You' },
  { id: '00000000-0000-0000-0000-000000000002', name: 'Ola' },
  { id: '00000000-0000-0000-0000-000000000003', name: 'Adam' },
  { id: '00000000-0000-0000-0000-000000000004', name: 'Kasia' },
  { id: '00000000-0000-0000-0000-000000000005', name: 'Guest' },
] as const

const [you, , , , guest] = testUsers

const cookie = 'trackit-dev-user'

export const currentTestUser = (): string =>
  new RegExp(`(?:^|;\\s*)${cookie}=([0-9a-f-]{36})`).exec(document.cookie)?.[1] ??
  (window.location.hostname === 'localhost' ? you.id : guest.id)

/** Everything shown belongs to someone else after this, so the page starts afresh */
export const switchTestUser = (id: string) => {
  document.cookie = `${cookie}=${id}; path=/; SameSite=Strict`
  window.location.reload()
}
