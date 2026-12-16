import { Landmark, LayoutDashboard, Moon, Settings, Sun, TrendingUp, User, Users } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { NavLink, Outlet, ScrollRestoration } from 'react-router'
import { setTheme, useTheme } from '@/lib/theme'
import { Logo } from './Logo'

const settings = { to: '/settings', name: 'settings', Icon: Settings } as const

// On a phone, settings is in the top bar instead, because five fit at the bottom
const pages = [
  { to: '/', name: 'dashboard', Icon: LayoutDashboard },
  { to: '/investments', name: 'investments', Icon: TrendingUp },
  { to: '/banking', name: 'banking', Icon: Landmark },
  { to: '/social', name: 'social', Icon: Users },
  { to: '/profile', name: 'profile', Icon: User },
] as const

const sidebarItem =
  'flex min-h-11 w-full items-center gap-3.25 rounded-lg px-3 font-medium text-muted-foreground transition-colors hover:bg-accent hover:text-foreground aria-[current]:bg-accent aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:[&_svg]:text-primary'

const bottomItem =
  'grid min-h-12.5 place-content-center justify-items-center gap-0.75 rounded-lg text-xs text-muted-foreground aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:[&_svg]:text-primary'

/** Everything around a page: the sidebar, or the top and bottom bars on a phone. */
export const Layout = () => {
  const { t } = useTranslation()
  const theme = useTheme()
  const ThemeIcon = theme === 'dark' ? Sun : Moon

  return (
    <div className="desktop:grid desktop:grid-cols-[290px_minmax(0,1fr)]">
      <a className="sr-only z-30 rounded-lg bg-card px-4 py-2.5 focus:not-sr-only focus:fixed focus:top-3 focus:left-3" href="#main">
        {t('nav.skip')}
      </a>

      <aside className="sticky top-0 hidden h-dvh flex-col gap-4.5 overflow-y-auto border-r bg-sidebar px-4 pt-6 pb-4 desktop:flex">
        <Logo />
        <nav className="grid gap-0.75" aria-label={t('nav.label')}>
          {[...pages, settings].map(({ to, name, Icon }) => (
            <NavLink key={to} className={sidebarItem} to={to} end={to === '/'}>
              <Icon size={20} aria-hidden />
              {t(`nav.${name}`)}
            </NavLink>
          ))}
        </nav>
        <div className="mt-auto border-t pt-3">
          <button type="button" className={sidebarItem} onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}>
            <ThemeIcon size={20} aria-hidden />
            {t(theme === 'dark' ? 'settings.switchToLight' : 'settings.switchToDark')}
          </button>
        </div>
      </aside>

      <header className="sticky top-0 z-20 flex items-center justify-between bg-sidebar px-3 py-2 desktop:hidden">
        <Logo />
        <NavLink
          className="grid size-11 place-items-center rounded-lg text-muted-foreground aria-[current]:bg-accent aria-[current]:text-foreground"
          to={settings.to}
          aria-label={t('nav.settings')}
        >
          <Settings size={20} aria-hidden />
        </NavLink>
      </header>

      <main id="main" className="pb-23 focus:outline-none desktop:min-h-dvh desktop:pb-15" tabIndex={-1}>
        <Outlet />
      </main>

      {/* The space at the bottom is for the line on newer iPhones */}
      <nav
        className="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t bg-sidebar px-1 pt-1.5 pb-[calc(0.375rem+env(safe-area-inset-bottom))] desktop:hidden"
        aria-label={t('nav.label')}
      >
        {pages.map(({ to, name, Icon }) => (
          <NavLink key={to} className={bottomItem} to={to} end={to === '/'}>
            <Icon size={21} aria-hidden />
            {t(`nav.${name}`)}
          </NavLink>
        ))}
      </nav>

      <ScrollRestoration />
    </div>
  )
}
