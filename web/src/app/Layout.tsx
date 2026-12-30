import { ChevronDown, Eye, EyeOff, House, Landmark, LayoutDashboard, Moon, Settings, Sun, TrendingUp, User, Users } from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { NavLink, Outlet, ScrollRestoration, useLocation } from 'react-router'
import { useAccounts } from '@/api/accounts'
import { useBankAccounts } from '@/api/banking'
import { Logo } from '@/components/Logo'
import { NewCount } from '@/components/NewCount'
import { showsAssets } from '@/lib/assets'
import { bankAccountName, openInOrder } from '@/lib/bankAccounts'
import { pageWithAccounts } from '@/lib/choices'
import { isDemo } from '@/lib/demo'
import { useHouseholdView, withHousehold } from '@/lib/household'
import { setAmountsHidden, useAmountsHidden } from '@/lib/hiddenAmounts'
import { setTheme, useTheme } from '@/lib/theme'
import { AccountChooser } from './AccountChooser'
import { AccountList } from './AccountList'
import { BankAccountList } from './BankAccountList'
import { Introduction } from './Introduction'

// Only the demo needs it, so nobody else downloads it
const DemoGuide = lazy(() => import('@/demo/DemoGuide').then(({ DemoGuide }) => ({ default: DemoGuide })))

const settings = { to: '/settings', name: 'settings', Icon: Settings } as const

// On a phone, settings is in the top bar and assets are opened from the Dashboard, because five fit at the bottom
const pages = [
  { to: '/', name: 'dashboard', Icon: LayoutDashboard },
  { to: '/investments', name: 'investments', Icon: TrendingUp },
  { to: '/banking', name: 'banking', Icon: Landmark },
  { to: '/assets', name: 'assets', Icon: House },
  { to: '/social', name: 'social', Icon: Users },
  { to: '/profile', name: 'profile', Icon: User },
] as const
const phonePages = pages.filter(({ name }) => name !== 'assets')
const sidebarPages = () => (showsAssets() ? pages : phonePages)

const sidebarItem =
  'flex min-h-11 w-full items-center gap-3.25 rounded-lg px-3 font-medium text-muted-foreground transition-colors hover:bg-accent hover:text-foreground aria-[current]:bg-accent aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:[&_svg]:text-primary'

const bottomItem =
  'relative grid min-h-12.5 place-content-center justify-items-center gap-0.75 rounded-lg text-xs text-muted-foreground aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:[&_svg]:text-primary'

const topBarItem =
  'grid size-11 place-items-center rounded-lg text-muted-foreground aria-[current]:bg-accent aria-[current]:text-foreground'

// Banking lists bank accounts, the other pages investment accounts
const useListedAccounts = (banking: boolean) => {
  const investment = useAccounts().data ?? []
  const bank = openInOrder(useBankAccounts().data ?? [])
  return banking
    ? bank.map((account) => ({ id: account.id, name: bankAccountName(account) }))
    : investment.map(({ id, displayName }) => ({ id, name: displayName }))
}

type Section = 'investments' | 'banking'

/** A page with accounts of its own lists them under its name: open on that page, and behind an arrow elsewhere. */
const SidebarSection = ({ section, to, Icon }: { section: Section; to: string; Icon: typeof Landmark }) => {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const { isHousehold } = useHouseholdView()
  // Accounts are chosen only among one's own
  const here = pathname.startsWith(to) && !isHousehold
  const [opened, setOpened] = useState(false)
  const accounts = useListedAccounts(section === 'banking')
  const open = here || opened
  const listId = `${section}-accounts`

  return (
    <div className="grid gap-0.5">
      <div className="relative">
        <NavLink className={`${sidebarItem} pr-12`} to={withHousehold(to, isHousehold)}>
          <Icon size={20} aria-hidden />
          {t(`nav.${section}`)}
        </NavLink>
        {accounts.length > 0 && !here && (
          <button
            type="button"
            className="absolute top-0 right-0 grid size-11 place-items-center rounded-lg text-muted-foreground hover:bg-accent hover:text-foreground"
            aria-expanded={open}
            aria-controls={listId}
            aria-label={t(section === 'banking' ? 'nav.bankAccounts' : 'nav.investmentAccounts')}
            onClick={() => setOpened(!opened)}
          >
            <ChevronDown size={18} className={`transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden />
          </button>
        )}
      </div>
      {open && accounts.length > 0 && (
        <section id={listId} className="mb-1.5 ml-4 min-w-0" aria-label={t(section === 'banking' ? 'nav.bankAccounts' : 'nav.investmentAccounts')}>
          {section === 'banking' ? <BankAccountList /> : <AccountList />}
        </section>
      )}
    </div>
  )
}

const PhoneAccounts = ({ banking }: { banking: boolean }) => {
  const accounts = useListedAccounts(banking)
  if (!accounts.length) return <Logo />
  return (
    <AccountChooser
      accounts={accounts}
      list={(onChoose) => (banking ? <BankAccountList onChoose={onChoose} /> : <AccountList onChoose={onChoose} />)}
    />
  )
}

/** Everything around a page: the sidebar, or the top and bottom bars on a phone. */
export const Layout = () => {
  const { t } = useTranslation()
  const theme = useTheme()
  const ThemeIcon = theme === 'dark' ? Sun : Moon
  const hidden = useAmountsHidden()
  const EyeIcon = hidden ? EyeOff : Eye
  const { pathname } = useLocation()
  const banking = pathname.startsWith('/banking')
  const { isHousehold } = useHouseholdView()
  // The pages with a household view keep it from one to the next
  const linkTo = (to: string) => withHousehold(to, isHousehold && ['/', '/investments', '/banking'].includes(to))

  return (
    <div className="desktop:grid desktop:grid-cols-[290px_minmax(0,1fr)]">
      <a className="sr-only z-30 rounded-lg bg-card px-4 py-2.5 focus:not-sr-only focus:fixed focus:top-3 focus:left-3" href="#main">
        {t('nav.skip')}
      </a>

      <aside className="sticky top-0 hidden h-dvh flex-col gap-4.5 overflow-y-auto border-r bg-sidebar px-4 pt-6 pb-4 desktop:flex">
        <Logo />
        <nav className="grid gap-0.75" aria-label={t('nav.label')}>
          {[...sidebarPages(), settings].map(({ to, name, Icon }) =>
            name === 'investments' || name === 'banking' ? (
              <SidebarSection key={to} section={name} to={to} Icon={Icon} />
            ) : (
              <NavLink key={to} className={sidebarItem} to={linkTo(to)} end={to === '/'}>
                <Icon size={20} aria-hidden />
                {t(`nav.${name}`)}
                {name === 'social' && <NewCount className="ml-auto" />}
              </NavLink>
            ),
          )}
        </nav>
        <div className="mt-auto border-t pt-3">
          <button type="button" className={sidebarItem} onClick={() => setAmountsHidden(!hidden)}>
            <EyeIcon size={20} aria-hidden />
            {t(hidden ? 'amounts.show' : 'amounts.hide')}
          </button>
          <button type="button" className={sidebarItem} onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}>
            <ThemeIcon size={20} aria-hidden />
            {t(theme === 'dark' ? 'settings.switchToLight' : 'settings.switchToDark')}
          </button>
        </div>
      </aside>

      <header className="sticky top-0 z-20 flex items-center justify-between bg-sidebar px-3 py-2 desktop:hidden">
        {pageWithAccounts(pathname) && !isHousehold ? <PhoneAccounts banking={banking} /> : <Logo />}
        <div className="flex">
          <button
            type="button"
            className={topBarItem}
            aria-label={t(hidden ? 'amounts.show' : 'amounts.hide')}
            onClick={() => setAmountsHidden(!hidden)}
          >
            <EyeIcon size={20} aria-hidden />
          </button>
          <NavLink className={topBarItem} to={settings.to} aria-label={t('nav.settings')}>
            <Settings size={20} aria-hidden />
          </NavLink>
        </div>
      </header>

      <main id="main" className="pb-23 focus:outline-none desktop:min-h-dvh desktop:pb-15" tabIndex={-1}>
        {isDemo() ? (
          <Suspense fallback={null}>
            <DemoGuide />
          </Suspense>
        ) : (
          <Introduction />
        )}
        <Outlet />
      </main>

      {/* The space at the bottom is for the line on newer iPhones */}
      <nav
        className="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t bg-sidebar px-1 pt-1.5 pb-[calc(0.375rem+env(safe-area-inset-bottom))] desktop:hidden"
        aria-label={t('nav.label')}
      >
        {phonePages.map(({ to, name, Icon }) => (
          <NavLink key={to} className={bottomItem} to={linkTo(to)} end={to === '/'}>
            <Icon size={21} aria-hidden />
            {t(`nav.${name}`)}
            {name === 'social' && <NewCount className="absolute top-0 left-1/2 ml-1" />}
          </NavLink>
        ))}
      </nav>

      <ScrollRestoration />
    </div>
  )
}
