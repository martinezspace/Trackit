/** Set in web/.env.local. Without an issuer there's no login. Both are public, so they aren't secrets. */
interface ImportMetaEnv {
  readonly VITE_LOGIN_ISSUER?: string
  readonly VITE_LOGIN_CLIENT_ID: string
  readonly VITE_SHOWS_ASSETS?: string
}
