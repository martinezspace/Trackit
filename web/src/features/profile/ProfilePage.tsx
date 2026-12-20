import { Eye, Lock, Pencil, Search, Settings, Users } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useSearchParams } from 'react-router'
import { useProfile, type Profile, type Sharing } from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { toneOf, useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { useReturnOf, useReturnText } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'
import { useProfileNumbers } from './numbers'
import { ProfileForm } from './ProfileForm'

/** The user's own profile: who they are to others and their numbers, each marked with who sees it. */
export const ProfilePage = () => {
  const { t } = useTranslation()
  const profile = useProfile()

  return (
    <>
      <QueryState query={profile}>
        {(found) =>
          found ? (
            <MyProfile profile={found} />
          ) : (
            <Page title={t('nav.profile')}>
              <div className="grid max-w-[640px] gap-4">
                <Panel title={t('profile.makeTitle')}>
                  <p className="text-muted-foreground">{t('profile.makeIntro')}</p>
                  <ProfileForm />
                </Panel>
              </div>
            </Page>
          )
        }
      </QueryState>
      <Outlet />
    </>
  )
}

const MyProfile = ({ profile }: { profile: Profile }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const [params] = useSearchParams()
  const asFollower = params.get('view') === 'follower'
  // The view switch keeps the period chosen
  const withView = (follower: boolean) => {
    const next = new URLSearchParams(params)
    if (follower) next.set('view', 'follower')
    else next.delete('view')
    return { search: next.toString() }
  }

  return (
    <Page
      title={profile.displayName}
      subtitle={t('profile.since', {
        handle: profile.handle,
        month: format.monthAndYear(profile.createdAt),
      })}
      picture={<Avatar name={profile.displayName} handle={profile.handle} size="lg" />}
      actions={
        asFollower ? (
          <ButtonLink variant="outline" to={withView(false)}>
            {t('profile.backToYours')}
          </ButtonLink>
        ) : (
          <>
            <ButtonLink variant="outline" to={withView(true)}>
              <Eye aria-hidden />
              {t('profile.viewAsFollower')}
            </ButtonLink>
            <ButtonLink variant="outline" to={{ pathname: '/profile/edit', search: params.toString() }}>
              <Pencil aria-hidden />
              {t('profile.edit')}
            </ButtonLink>
            <ButtonLink variant="outline" to="/settings#sharing">
              <Settings aria-hidden />
              {t('profile.whatYouShare')}
            </ButtonLink>
          </>
        )
      }
    >
      {asFollower && (
        <output className="block rounded-xl bg-accent px-4 py-3 font-medium">{t('profile.followerNotice')}</output>
      )}
      {profile.bio && <p className="max-w-[720px] break-words">{profile.bio}</p>}
      <Connections profile={profile} asFollower={asFollower} />
      <Numbers sharing={profile.sharing} asFollower={asFollower} />
    </Page>
  )
}

const Numbers = ({ sharing, asFollower }: { sharing: Sharing; asFollower: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const returnOf = useReturnOf()
  const returnText = useReturnText()
  const numbers = useProfileNumbers()
  const periodName = usePeriodName(numbers.days)
  const performance = numbers.performance ? returnOf(numbers.performance) : null

  const cards: CardProps[] = [
    {
      name: t('profile.savingsRate'),
      value: numbers.savingsRate === null ? '–' : format.share(numbers.savingsRate),
      tone: numbers.savingsRate === null ? undefined : toneOf(numbers.savingsRate),
      detail: periodName,
      shared: sharing.savingsRate,
    },
    {
      name: t('profile.amountSaved'),
      value: format.money(numbers.amountSaved, 0),
      detail: periodName,
      shared: sharing.amountSaved,
    },
    {
      name: t('profile.netWorth'),
      value: format.money(numbers.netWorth, 0),
      detail: t('profile.netWorthOn', {
        currency,
        date: format.date(numbers.to),
      }),
      shared: sharing.netWorth,
    },
    {
      name: t('profile.performance'),
      value: performance ? returnText(performance) : '–',
      tone: performance?.pct == null ? undefined : toneOf(performance.pct),
      detail: t('profile.performanceDetail'),
      shared: sharing.performance,
    },
    {
      name: t('profile.netWorthGrowth'),
      value: format.percentChange(numbers.netWorthGrowth),
      tone: numbers.netWorthGrowth === null ? undefined : toneOf(numbers.netWorthGrowth),
      detail: t('profile.netWorthGrowthDetail'),
      shared: sharing.netWorthGrowth,
    },
  ]
  const shown = asFollower ? cards.filter(({ shared }) => shared) : cards
  const showHoldings = !asFollower || sharing.portfolioSplit

  return (
    <>
      <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-medium">{t(asFollower ? 'profile.theirNumbers' : 'profile.yourNumbers')}</h2>
        <PeriodPicker />
      </div>
      {numbers.loading ? (
        <p className="text-muted-foreground">{t('profile.loading')}</p>
      ) : shown.length === 0 && !showHoldings ? (
        <p className="text-muted-foreground">{t('profile.nothingShared')}</p>
      ) : (
        <>
          <ul
            className="grid grid-cols-2 gap-3 desktop:grid-cols-5 desktop:gap-4"
            aria-label={t('profile.yourNumbers')}
          >
            {shown.map((card) => (
              <NumberCard key={card.name} {...card} asFollower={asFollower} />
            ))}
          </ul>
          {showHoldings && (
            <Holdings shared={sharing.portfolioSplit} asFollower={asFollower} holdings={numbers.holdings} />
          )}
        </>
      )}
    </>
  )
}

type CardProps = {
  name: string
  value: ReactNode
  tone?: string
  detail: string
  shared: boolean
}

const NumberCard = ({ name, value, tone, detail, shared, asFollower }: CardProps & { asFollower: boolean }) => {
  return (
    <li className="grid content-start gap-1 rounded-2xl bg-card px-4 py-3.5">
      <span className="text-sm text-muted-foreground">{name}</span>
      <span className={`text-2xl tabular-nums ${tone ?? ''}`}>{value}</span>
      <span className="text-sm text-muted-foreground">{detail}</span>
      {!asFollower && <SharedBadge shared={shared} />}
    </li>
  )
}

/** Who sees it: followers, or only the user */
const SharedBadge = ({ shared }: { shared: boolean }) => {
  const { t } = useTranslation()
  return (
    <Link
      to="/settings#sharing"
      className={`mt-1.5 inline-flex items-center gap-1.5 justify-self-start rounded-full bg-accent px-2.5 py-1 text-xs font-semibold hover:underline ${shared ? 'text-primary' : 'text-muted-foreground'}`}
    >
      {shared ? <Users size={13} aria-hidden /> : <Lock size={13} aria-hidden />}
      {t(shared ? 'profile.followersSee' : 'profile.onlyYou')}
    </Link>
  )
}

/** Each holding as a share of all of them, never an amount, so it's the same for the user and their followers */
const Holdings = ({
  holdings,
  shared,
  asFollower,
}: {
  holdings: { id: string; name: string; share: number }[]
  shared: boolean
  asFollower: boolean
}) => {
  const { t } = useTranslation()
  const format = useFormat()
  const top = holdings.slice(0, 8)
  const rest = holdings.slice(8).reduce((sum, { share }) => sum + share, 0)

  return (
    <Panel title={t('profile.whatYouOwn')} action={asFollower ? undefined : <SharedBadge shared={shared} />}>
      {holdings.length === 0 ? (
        <p className="text-muted-foreground">{t('profile.noHoldings')}</p>
      ) : (
        <ul className="grid gap-2.5 desktop:grid-cols-2 desktop:gap-x-8">
          {[...top, ...(rest > 0 ? [{ id: 'rest', name: t('profile.otherHoldings'), share: rest }] : [])].map(
            (holding) => (
              <li key={holding.id} className="grid gap-1">
                <span className="flex justify-between gap-3">
                  <span className="truncate font-semibold">{holding.name}</span>
                  <span className="tabular-nums">{format.share(holding.share)}</span>
                </span>
                <span className="h-1.5 rounded-full bg-accent" aria-hidden>
                  <span className="block h-full rounded-full bg-primary" style={{ width: `${holding.share * 100}%` }} />
                </span>
              </li>
            ),
          )}
        </ul>
      )}
    </Panel>
  )
}

/** How many follow and are followed, each opening its list. Followers see only the numbers. */
const Connections = ({ profile, asFollower }: { profile: Profile; asFollower: boolean }) => {
  const { t } = useTranslation()
  const [params] = useSearchParams()
  const open = (list: string) => ({ pathname: `/profile/${list}`, search: params.toString() })

  if (asFollower) {
    return (
      <p className="flex flex-wrap gap-3">
        <span>{t('people.followersCount', { count: profile.followers })}</span>
        <span>{t('people.followingCount', { count: profile.following })}</span>
      </p>
    )
  }
  return (
    <nav className="flex flex-wrap items-center gap-2" aria-label={t('people.connections')}>
      <ButtonLink variant="outline" to={open('followers')}>
        {t('people.followersCount', { count: profile.followers })}
      </ButtonLink>
      <ButtonLink variant="outline" to={open('following')}>
        {t('people.followingCount', { count: profile.following })}
      </ButtonLink>
      {profile.requests > 0 && (
        <ButtonLink to={open('requests')}>{t('people.requestsCount', { count: profile.requests })}</ButtonLink>
      )}
      <ButtonLink variant="ghost" className="text-primary" to={open('find')}>
        <Search aria-hidden />
        {t('people.find')}
      </ButtonLink>
    </nav>
  )
}
