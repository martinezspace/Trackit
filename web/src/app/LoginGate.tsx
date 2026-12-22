import { Outlet } from 'react-router'
import { LoginPage } from '@/features/login/LoginPage'
import { useLoggedIn, usesLogin } from '@/lib/login'

/** Lets only someone logged in see the pages. Without a login set up, everyone is let through. */
export const LoginGate = () => (usesLogin() ? <OnlyLoggedIn /> : <Outlet />)

const OnlyLoggedIn = () => {
  const user = useLoggedIn()
  // Known in a moment, so nothing flashes
  if (user === undefined) return null
  return user ? <Outlet /> : <LoginPage />
}
