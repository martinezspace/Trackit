import {
  ChevronDown,
  Eye,
  EyeOff,
  House,
  Landmark,
  LayoutDashboard,
  Palette,
  Settings,
  TrendingUp,
  User,
  Users,
} from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import { useProfile } from '@/api/social'
import { AccountChooser } from '@/components/AccountChooser'
import { useListedAccounts } from '@/lib/useListedAccounts'
import { AccountList } from '@/components/AccountList'
import { Avatar } from '@/components/Avatar'
import { BankAccountList } from '@/components/BankAccountList'
import { KeepPlace } from '@/components/KeepPlace'
import { Logo } from '@/components/Logo'
import { NewCount } from '@/components/NewCount'
import { Palettes } from '@/components/Palettes'
import { PhoneTop } from '@/components/phoneTop'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { ViewSwitch } from '@/components/ViewSwitch'
import { showsAssets } from '@/lib/assets'
import { pageWithAccounts } from '@/lib/choices'
import { isDemo } from '@/lib/demo'
import { hasHouseholdView, useHouseholdView, withHousehold } from '@/lib/household'
import { setAmountsHidden, useAmountsHidden } from '@/lib/hiddenAmounts'
import { PriceWindow } from '@/components/PriceWindow'
import { storedFlag } from '@/lib/storedFlag'
import { useIsDesktop, useIsTablet } from '@/lib/useIsDesktop'
import { Introduction } from './Introduction'

// Only the demo needs it, so nobody else downloads it
const DemoGuide = lazy(() => import('@/demo/DemoGuide').then(({ DemoGuide }) => ({ default: DemoGuide })))

const pages = [
  { to: '/', name: 'home', Icon: LayoutDashboard },
  { to: '/investments', name: 'investments', Icon: TrendingUp },
  { to: '/banking', name: 'banking', Icon: Landmark },
  { to: '/assets', name: 'assets', Icon: House },
  { to: '/social', name: 'social', Icon: Users },
  { to: '/profile', name: 'profile', Icon: User },
] as const
// Five fit at the bottom of a phone, so assets are opened from Home there
const phonePages = pages.filter(({ name }) => name !== 'assets')

// Below wide only the icon, with its name under it
const menuItem =
  'relative flex items-center text-soft transition-colors hover:bg-accent hover:text-foreground aria-[current]:bg-secondary aria-[current]:font-semibold aria-[current]:text-foreground max-wide:flex-col max-wide:justify-center max-wide:gap-1 max-wide:py-2.75 max-wide:text-xs max-wide:aria-[current]:[&_svg]:text-primary wide:min-h-11 wide:gap-3 wide:rounded-lg wide:px-3'

const bottomItem =
  'relative grid min-h-13 place-content-center justify-items-center gap-1 text-xs text-muted-foreground aria-[current]:font-semibold aria-[current]:text-foreground aria-[current]:[&_svg]:text-primary'

const iconButton = 'grid size-11 place-items-center rounded-lg text-muted-foreground transition-colors hover:bg-accent hover:text-foreground wide:size-9'

type Section = 'investments' | 'banking'
type SectionProps = { section: Section; to: string; Icon: typeof Landmark; isHousehold: boolean }

// The menu never opens or closes them by itself, or everything below would move from under the mouse
const openSections = {
  investments: storedFlag('menu-investments', true),
  banking: storedFlag('menu-banking', true),
}

/** A page with accounts of its own lists them under its name. The arrow hides them, and it stays that way. */
const MenuSection = ({ section, to, Icon, isHousehold }: SectionProps) => {
  const { t } = useTranslation()
  const open = openSections[section].use()
  const accounts = useListedAccounts(section)
  const listId = `${section}-accounts`
  const listName = t(section === 'banking' ? 'nav.bankAccounts' : 'nav.investmentAccounts')

  return (
    <div className="grid grid-cols-1">
      <div className="relative">
        <NavLink className={menuItem} to={withHousehold(to, isHousehold)}>
          <Icon size={19} aria-hidden />
          {t(`nav.${section}`)}
        </NavLink>
        {/* Accounts are chosen only among one's own */}
        {accounts.length > 0 && !isHousehold && (
          <button
            type="button"
            className="absolute top-0 right-0 hidden size-11 place-items-center rounded-lg text-muted-foreground transition-colors hover:text-foreground wide:grid"
            aria-expanded={open}
            aria-controls={listId}
            aria-label={listName}
            onClick={() => openSections[section].set(!open)}
          >
            <ChevronDown size={17} className={`transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden />
          </button>
        )}
      </div>
      {open && !isHousehold && accounts.length > 0 && (
        <section id={listId} className="mt-1 mb-2 ml-3.5 hidden min-w-0 border-l pl-2 wide:block" aria-label={listName}>
          {section === 'banking' ? <BankAccountList /> : <AccountList />}
        </section>
      )}
    </div>
  )
}

const EyeButton = () => {
  const { t } = useTranslation()
  const hidden = useAmountsHidden()
  const Icon = hidden ? EyeOff : Eye
  return (
    <button
      type="button"
      className={iconButton}
      aria-label={t(hidden ? 'amounts.show' : 'amounts.hide')}
      onClick={() => setAmountsHidden(!hidden)}
    >
      <Icon size={19} aria-hidden />
    </button>
  )
}

const PaletteButton = () => {
  const { t } = useTranslation()
  return (
    <Popover>
      <PopoverTrigger className={`${iconButton} max-wide:hidden`} aria-label={t('settings.palette')}>
        <Palette size={19} aria-hidden />
      </PopoverTrigger>
      <PopoverContent className="w-60 p-2" side="top" align="end" aria-label={t('settings.palette')}>
        <Palettes small />
      </PopoverContent>
    </Popover>
  )
}

/** The user's picture, which opens Settings */
const Me = ({ named = false }: { named?: boolean }) => {
  const { t } = useTranslation()
  const profile = useProfile().data
  return (
    <NavLink
      className="group flex min-h-11 min-w-11 items-center justify-center gap-2.75 rounded-lg wide:min-w-0 wide:flex-1 wide:justify-start"
      to="/settings"
      aria-label={t('nav.settings')}
    >
      {profile ? (
        <Avatar name={profile.displayName} handle={profile.handle} />
      ) : (
        <span className="grid size-9 shrink-0 place-items-center rounded-full bg-secondary text-soft">
          <Settings size={19} aria-hidden />
        </span>
      )}
      {named && (
        <span className="hidden min-w-0 leading-tight wide:grid">
          {profile && <span className="truncate font-semibold group-aria-[current]:text-primary">{profile.displayName}</span>}
          <span className={profile ? 'text-sm text-muted-foreground' : 'font-semibold group-aria-[current]:text-primary'}>
            {t('nav.settings')}
          </span>
        </span>
      )}
    </NavLink>
  )
}

/** Everything around a page: the menu, or the bars at the top and the bottom of a phone. */
export const Layout = () => {
  const { t } = useTranslation()
  const isDesktop = useIsDesktop()
  const isTablet = useIsTablet()
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const [phoneTop, setPhoneTop] = useState<HTMLElement | null>(null)
  const { partner, isHousehold, show } = useHouseholdView()

  // Pages that are only the user's own don't have the view in their address, so the last one is kept for the others
  const here = hasHouseholdView(pathname)
  const [kept, setKept] = useState(isHousehold)
  if (here && kept !== isHousehold) setKept(isHousehold)
  const household = partner !== null && (here ? isHousehold : kept)
  const linkTo = (to: string) => withHousehold(to, household && hasHouseholdView(to))

  const viewSwitch = partner && (
    <ViewSwitch
      isHousehold={household}
      onChange={(view) => {
        if (here) return show(view)
        setKept(view === 'household')
        void navigate(withHousehold('/', view === 'household'))
      }}
      short={!isDesktop || isTablet}
    />
  )
  const accounts = pageWithAccounts(pathname)
  const section = accounts?.startsWith('/banking') ? 'banking' : 'investments'
  const hasAccounts = useListedAccounts(section).length > 0

  return (
    <div className="desktop:grid desktop:grid-cols-[4.75rem_minmax(0,1fr)] wide:grid-cols-[15.75rem_minmax(0,1fr)]">
      <a className="sr-only z-30 rounded-lg bg-popover px-4 py-2.5 focus:not-sr-only focus:fixed focus:top-3 focus:left-3" href="#main">
        {t('nav.skip')}
      </a>

      <aside className="sticky top-0 hidden h-dvh flex-col gap-4 overflow-y-auto border-r bg-sidebar pt-5 pb-4 desktop:flex max-wide:items-center wide:px-4">
        <div className="wide:px-2">
          <Logo short={isTablet} />
        </div>
        {isDesktop && viewSwitch && <div className="wide:px-2">{viewSwitch}</div>}
        <nav className="grid w-full gap-0.5" aria-label={t('nav.label')}>
          {pages
            .filter(({ name }) => name !== 'assets' || showsAssets())
            .map(({ to, name, Icon }) =>
              name === 'investments' || name === 'banking' ? (
                <MenuSection key={to} section={name} to={to} Icon={Icon} isHousehold={household} />
              ) : (
                <NavLink key={to} className={menuItem} to={linkTo(to)} end={to === '/'}>
                  <Icon size={19} aria-hidden />
                  {t(`nav.${name}`)}
                  {name === 'social' && <NewCount className="max-wide:absolute max-wide:top-1.5 max-wide:right-3.5 wide:ml-auto" />}
                </NavLink>
              ),
            )}
        </nav>
        <div className="mt-auto flex items-center pt-3 max-wide:flex-col-reverse max-wide:gap-2 wide:border-t wide:px-1.5">
          <Me named />
          <EyeButton />
          <PaletteButton />
        </div>
      </aside>

      <header className="sticky top-0 z-20 flex h-15 items-center justify-between gap-3 bg-sky-top px-4 desktop:hidden">
        {/* A page inside a section puts the way back here, instead of what's next to it */}
        <div ref={setPhoneTop} className="peer flex min-w-0 empty:hidden" />
        <div className="min-w-0 peer-[:not(:empty)]:hidden">
          {accounts && hasAccounts && !household ? <AccountChooser section={section} /> : <Logo />}
        </div>
        <div className="flex shrink-0 items-center gap-1">
          {!isDesktop && viewSwitch && <div className="mr-1.5">{viewSwitch}</div>}
          <EyeButton />
          <Me />
        </div>
      </header>

      <main id="main" className="pb-20 focus:outline-none desktop:min-h-dvh desktop:pb-0" tabIndex={-1}>
        {isDemo() ? (
          <Suspense fallback={<div className="min-h-14 border-b bg-secondary" />}>
            <DemoGuide />
          </Suspense>
        ) : (
          <Introduction />
        )}
        <PhoneTop value={isDesktop ? null : phoneTop}>
          <Outlet />
        </PhoneTop>
        <PriceWindow />
      </main>

      {/* The space at the bottom is for the line on newer iPhones */}
      <nav
        className="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t bg-sidebar pt-1 pb-[calc(0.375rem+env(safe-area-inset-bottom))] desktop:hidden"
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

      <KeepPlace />
    </div>
  )
}
