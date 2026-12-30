/**
 * Assets (property) are hidden for now, so that the app is about accounts and spending. Hidden, they're nowhere in the
 * app and don't count in the net worth, and what someone added stays saved. VITE_SHOWS_ASSETS=true in web/.env.local
 * brings them back.
 */
export const showsAssets = () => import.meta.env.VITE_SHOWS_ASSETS === 'true'
