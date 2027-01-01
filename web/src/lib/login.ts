import { useSyncExternalStore } from 'react'
import { ErrorResponse, UserManager, WebStorageStateStore, type User } from 'oidc-client-ts'
import { isDemo } from './demo'
import { leaveFor } from './leave'
import { forgetTrail } from './trail'

/**
 * Logging in at Cognito (OIDC with PKCE, done by oidc-client-ts). It's set up by VITE_LOGIN_ISSUER and
 * VITE_LOGIN_CLIENT_ID in web/.env.local. Without them there's no login, and the dev server says who you are.
 *
 * The tokens are kept for this browser tab only, so that they're gone when it's closed.
 */
const issuer = (): string | undefined => import.meta.env.VITE_LOGIN_ISSUER || undefined

/** The demo is for people without a login, so it never has one */
export const usesLogin = () => issuer() !== undefined && !isDemo()

/** Registered at Cognito, so it can't change only here */
export const finishedAddress = '/login/finished'

// Renewed a bit early, so that a token doesn't expire on its way
const SECONDS_LEFT = 60

let manager: UserManager | undefined
let user: User | null | undefined
const listeners = new Set<() => void>()

const show = (next: User | null) => {
  user = next
  for (const listener of listeners) listener()
}

const login = () => {
  if (manager) return manager
  manager = new UserManager(
    {
      authority: issuer()!,
      client_id: import.meta.env.VITE_LOGIN_CLIENT_ID,
      redirect_uri: window.location.origin + finishedAddress,
      scope: 'openid email',
      userStore: new WebStorageStateStore({ store: window.sessionStorage }),
      stateStore: new WebStorageStateStore({ store: window.sessionStorage }),
      // Renewed when a request needs it instead, which also works after the computer slept
      automaticSilentRenew: false,
    },
    { prepare: async () => ({ navigate: async ({ url }) => (leaveFor(url), { url }), close: () => {} }), callback: async () => {} },
  )
  manager.events.addUserLoaded(show)
  manager.events.addUserUnloaded(() => show(null))
  return manager
}

/** Goes to Cognito's login page, and comes back to the same place in the app. */
export const logIn = (returnTo: string) => login().signinRedirect({ state: returnTo })

// React runs effects twice while developing, and the answer can be used only once
const finishing = new Map<string, Promise<string>>()

/** Takes what Cognito sent back. Gives the address to go on to. */
export const finishLogin = (url: string) => {
  const started =
    finishing.get(url) ??
    login()
      .signinRedirectCallback(url)
      .then(({ state }) => (typeof state === 'string' && state.startsWith('/') ? state : '/'))
  finishing.set(url, started)
  return started
}

let renewing: Promise<User | null> | undefined

/** The token that proves who sends a request, or nothing when nobody is logged in. */
export const accessToken = async (): Promise<string | undefined> => {
  const current = await login().getUser()
  if (!current) return undefined
  if ((current.expires_in ?? 0) > SECONDS_LEFT) return current.access_token
  // Many requests start at once, and they need only one new token
  renewing ??= login()
    .signinSilent()
    .finally(() => {
      renewing = undefined
    })
  try {
    return (await renewing)?.access_token
  } catch (error) {
    // Refused, for example because the login ended. Anything else, such as no network, may work again in a moment.
    if (!(error instanceof ErrorResponse) && current.refresh_token) throw error
    await forgetLogin()
    return undefined
  }
}

/** The token doesn't count any more, so the login page is shown. */
export const forgetLogin = () => login().removeUser()

/** Ends the login here and at Cognito, which would otherwise let the next person in without a password. */
export const logOut = async () => {
  // Without it the renewing token would work until it expires. Logging out goes on even when this fails.
  await login().revokeTokens(['refresh_token']).catch(() => {})
  const end = await login().metadataService.getEndSessionEndpoint()
  await forgetLogin()
  forgetTrail()
  const query = new URLSearchParams({
    client_id: import.meta.env.VITE_LOGIN_CLIENT_ID,
    logout_uri: `${window.location.origin}/`,
  })
  if (end) leaveFor(`${end}?${query}`)
}

const subscribe = (listener: () => void) => {
  listeners.add(listener)
  if (user === undefined) void login().getUser().then(show, () => show(null))
  return () => {
    listeners.delete(listener)
    // Read again next time, because the browser may have forgotten it by then
    if (listeners.size === 0) user = undefined
  }
}

/** Who is logged in: undefined until it's known, null for nobody. Only when a login is set up. */
export const useLoggedIn = () => useSyncExternalStore(subscribe, () => user)
