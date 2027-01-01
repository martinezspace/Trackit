import { Pencil } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useSearchParams, type To } from 'react-router'
import { useHousehold, usePersonPosts, useProfile, type Profile } from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ButtonLink } from '@/components/ButtonLink'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PostList } from '@/components/PostList'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Milestones } from './Milestones'
import { useProfileNumbers } from './numbers'
import { NumbersView } from './NumbersView'
import { ProfileForm } from './ProfileForm'

/** The user's own page as others see it, where each part says who sees it and can be changed. */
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
              <Panel title={t('profile.makeTitle')} className="max-w-[640px] desktop:px-7">
                <p className="text-soft">{t('profile.makeIntro')}</p>
                <ProfileForm />
              </Panel>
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
  const [params, setParams] = useSearchParams()
  const asFollower = params.get('view') === 'follower'

  // The period chosen stays
  const show = (view: 'own' | 'follower') =>
    setParams(
      (current) => {
        if (view === 'follower') current.set('view', 'follower')
        else current.delete('view')
        return current
      },
      { preventScrollReset: true },
    )

  return (
    <Page
      title={profile.displayName}
      subtitle={
        <>
          <About handle={profile.handle} bio={profile.bio} />
          <Connections profile={profile} asFollower={asFollower} />
        </>
      }
      picture={<Avatar name={profile.displayName} handle={profile.handle} size="lg" />}
      actions={
        <>
          <SegmentedControl
            label={t('profile.view')}
            options={[
              { value: 'own', text: t('profile.mine') },
              { value: 'follower', text: t('profile.asFollowers') },
            ]}
            value={asFollower ? 'follower' : 'own'}
            onChange={show}
          />
          <ButtonLink variant="outline" to={{ pathname: '/profile/edit', search: params.toString() }}>
            <Pencil aria-hidden />
            {t('profile.edit')}
          </ButtonLink>
        </>
      }
    >
      {asFollower && <output className="block border-b bg-secondary px-4 py-3 desktop:px-7">{t('profile.followerNotice')}</output>}
      <Numbers profile={profile} asFollower={asFollower} />
      <div className="cells-flow desktop:*:basis-[calc(50%-1px)]">
        <Posts handle={profile.handle} />
        {!asFollower && <Milestones />}
      </div>
      <LogoCredit always />
    </Page>
  )
}

const About = ({ handle, bio }: { handle: string; bio: string | null }) => (
  <p className="max-w-[70ch] break-words">{[`@${handle}`, bio].filter(Boolean).join(', ')}</p>
)

const Numbers = ({ profile, asFollower }: { profile: Profile; asFollower: boolean }) => {
  const { t } = useTranslation()
  const numbers = useProfileNumbers(profile.accounts)
  return (
    <NumbersView
      numbers={numbers.loading ? undefined : { ...numbers, netWorth: numbers.netWorth === null ? null : Number(numbers.netWorth) }}
      sharing={profile.sharing}
      view={asFollower ? 'follower' : 'own'}
      title={t(asFollower ? 'profile.theirNumbers' : 'profile.yourNumbers')}
      nothingShared={t('profile.nothingShared')}
    />
  )
}

/** How many follow and are followed, each opening its list. Followers see only the numbers. */
const Connections = ({ profile, asFollower }: { profile: Profile; asFollower: boolean }) => {
  const { t } = useTranslation()
  const [params] = useSearchParams()
  const partner = useHousehold().data?.partner
  const open = (list: string) => ({ pathname: `/profile/${list}`, search: params.toString() })
  const followers = t('people.followersCount', { count: profile.followers })
  const following = t('people.followingCount', { count: profile.following })

  if (asFollower) {
    return (
      <p className="mt-1.5 flex flex-wrap gap-x-5">
        <span>{followers}</span>
        <span>{following}</span>
      </p>
    )
  }
  return (
    <nav className="mt-0.5 flex flex-wrap gap-x-5" aria-label={t('people.connections')}>
      <Count to={open('followers')}>{followers}</Count>
      <Count to={open('following')}>{following}</Count>
      {profile.requests > 0 && (
        <Count to={open('requests')}>
          <span className="font-semibold text-primary">{t('people.requestsCount', { count: profile.requests })}</span>
        </Count>
      )}
      {partner && <Count to="/settings/household">{t('household.with', { name: partner.displayName })}</Count>}
    </nav>
  )
}

const Count = ({ to, children }: { to: To; children: ReactNode }) => (
  <Link className="inline-flex min-h-11 items-center hover:text-foreground hover:underline desktop:min-h-8" to={to} preventScrollReset>
    {children}
  </Link>
)

const Posts = ({ handle }: { handle: string }) => {
  const { t } = useTranslation()
  const posts = usePersonPosts(handle)
  return (
    <section aria-label={t('posts.title')}>
      <PostList posts={posts} label={t('posts.title')} empty={<><h2 className="mb-1.5 text-lg font-semibold">{t('posts.title')}</h2><p className="text-muted-foreground">{t('posts.noneOfYours')}</p></>} />
    </section>
  )
}
