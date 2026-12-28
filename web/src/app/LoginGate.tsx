import { Outlet, useLocation } from 'react-router'
import { LandingPage } from '@/features/landing/LandingPage'
import { LoginPage } from '@/features/login/LoginPage'
import { useLoggedIn, usesLogin } from '@/lib/login'

/**
 * Lets only someone logged in see the pages. Others get the landing page at / and the login at every other address.
 * Without a login set up, everyone is let through.
 */
export const LoginGate = () => (usesLogin() ? <OnlyLoggedIn /> : <Outlet />)

const OnlyLoggedIn = () => {
  const user = useLoggedIn()
  const { pathname } = useLocation()
  // Known in a moment, so nothing flashes
  if (user === undefined) return null
  if (user) return <Outlet />
  return pathname === '/' ? <LandingPage /> : <LoginPage />
}
