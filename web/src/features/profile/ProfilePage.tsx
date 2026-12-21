import { Eye, House, Pencil, Search, Settings } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Outlet, useSearchParams } from 'react-router'
import { useHousehold, usePersonPosts, useProfile, type Profile } from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ButtonLink } from '@/components/ButtonLink'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { PostList } from '@/components/PostList'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { useFormat } from '@/lib/format'
import { useProfileNumbers } from './numbers'
import { NumbersView } from './NumbersView'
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
      <Numbers profile={profile} asFollower={asFollower} />
      <Posts handle={profile.handle} />
      <LogoCredit always />
    </Page>
  )
}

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
      <ButtonLink variant="outline" to="/settings#household">
        <House aria-hidden />
        {partner ? t('household.with', { name: partner.displayName }) : t('household.title')}
      </ButtonLink>
      <ButtonLink variant="ghost" className="text-primary" to={open('find')}>
        <Search aria-hidden />
        {t('people.find')}
      </ButtonLink>
    </nav>
  )
}

const Posts = ({ handle }: { handle: string }) => {
  const { t } = useTranslation()
  const posts = usePersonPosts(handle)
  return (
    <section className="mt-2 grid max-w-[860px] gap-3" aria-labelledby="posts-title">
      <h2 id="posts-title" className="text-xl font-medium">
        {t('posts.title')}
      </h2>
      <PostList posts={posts} label={t('posts.title')} empty={<p className="text-muted-foreground">{t('posts.noneOfYours')}</p>} />
    </section>
  )
}
