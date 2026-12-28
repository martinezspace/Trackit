import { Bell, Search } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet } from 'react-router'
import { useFeed, usePeople, useProfile, useSuggestions } from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ButtonLink } from '@/components/ButtonLink'
import { LogoCredit } from '@/components/LogoCredit'
import { NewCount } from '@/components/NewCount'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { FollowButton, PersonButton } from '@/components/people'
import { PostList } from '@/components/PostList'
import { TradePrompt } from '@/components/TradePrompt'
import { useFormat } from '@/lib/format'

/** Posts from the user and the people they follow, with people to follow and answer beside them */
export const SocialPage = () => {
  const { t } = useTranslation()
  const profile = useProfile()

  return (
    <Page
      title={t('nav.social')}
      actions={
        profile.data && (
          <ButtonLink variant="outline" to="/social/notifications">
            <Bell aria-hidden />
            {t('notifications.title')}
            <NewCount />
          </ButtonLink>
        )
      }
    >
      {profile.data === null ? (
        <div className="grid max-w-[720px] gap-3 rounded-2xl bg-card px-4 py-5 desktop:px-6" data-tour="makeProfile">
          <p>{t('posts.makeProfile')}</p>
          <ButtonLink className="justify-self-start" to="/profile">
            {t('profile.makeTitle')}
          </ButtonLink>
        </div>
      ) : (
        // The people go beside the posts only when that leaves the posts enough room
        <div className="@container">
          <div className="grid items-start gap-4 @min-[840px]:grid-cols-[minmax(0,1fr)_340px] @min-[840px]:gap-6">
            <div className="grid min-w-0 gap-4">
              <TradePrompt />
              <Feed />
            </div>
            <aside className="grid gap-4 @min-[840px]:sticky @min-[840px]:top-4" aria-label={t('posts.people')}>
              <Requests />
              <Following />
              <Suggestions />
            </aside>
          </div>
        </div>
      )}
      <LogoCredit always />
      <Outlet />
    </Page>
  )
}

const Feed = () => {
  const { t } = useTranslation()
  const feed = useFeed()
  return (
    <PostList
      posts={feed}
      label={t('posts.feed')}
      empty={
        <div className="grid gap-3">
          <p className="text-muted-foreground">{t('posts.emptyFeed')}</p>
          <ButtonLink variant="outline" className="justify-self-start" to="/profile/find">
            <Search aria-hidden />
            {t('people.find')}
          </ButtonLink>
        </div>
      }
    />
  )
}

const Requests = () => {
  const { t } = useTranslation()
  const requests = usePeople('requests').data ?? []
  if (!requests.length) return null
  return (
    <Panel title={t('posts.wantToFollow')}>
      <ul className="divide-y">
        {requests.map((person) => (
          <li key={person.userId} className="grid gap-2.5 py-2.5">
            <Link to={`/people/${person.handle}`} className="flex min-w-0 items-center gap-3 hover:underline">
              <Avatar name={person.displayName} handle={person.handle} />
              <span className="grid min-w-0">
                <span className="truncate font-semibold">{person.displayName}</span>
                <span className="truncate text-sm text-muted-foreground">@{person.handle}</span>
              </span>
            </Link>
            <div className="grid grid-cols-2 gap-2.5">
              <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
              <PersonButton person={person} action="decline" text={t('people.decline')} />
            </div>
          </li>
        ))}
      </ul>
    </Panel>
  )
}

const Following = () => {
  const { t } = useTranslation()
  const following = (usePeople('following').data ?? []).filter(({ following }) => following === 'FOLLOWING')
  if (!following.length) return null
  return (
    <Panel
      title={t('posts.youFollow')}
      action={
        <Link to="/profile/following" className="text-sm font-semibold text-primary hover:underline">
          {t('posts.seeAll', { count: following.length })}
        </Link>
      }
    >
      <ul className="divide-y">
        {following.slice(0, 5).map((person) => (
          <li key={person.userId}>
            <Link to={`/people/${person.handle}`} className="flex min-h-11 items-center gap-3 py-2 hover:underline">
              <Avatar name={person.displayName} handle={person.handle} />
              <span className="grid min-w-0">
                <span className="truncate font-semibold">{person.displayName}</span>
                <span className="truncate text-sm text-muted-foreground">@{person.handle}</span>
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </Panel>
  )
}

/** Never based on what anyone owns: only on whom the people the user follows follow */
const Suggestions = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const suggestions = useSuggestions().data ?? []
  if (!suggestions.length) return null
  return (
    <Panel title={t('posts.mayKnow')}>
      <ul className="divide-y">
        {suggestions.map(({ person, followedBy, followedByCount }) => (
          <li key={person.userId} className="flex items-center gap-3 py-2.5">
            <Avatar name={person.displayName} handle={person.handle} />
            <Link to={`/people/${person.handle}`} className="grid min-w-0 flex-1 hover:underline">
              <span className="truncate font-semibold">{person.displayName}</span>
              <span className="text-sm text-muted-foreground">
                {t('posts.followedBy', {
                  names: format.list(
                    followedByCount > followedBy.length
                      ? [...followedBy, t('posts.others', { count: followedByCount - followedBy.length })]
                      : followedBy,
                  ),
                })}
              </span>
            </Link>
            <FollowButton person={person} />
          </li>
        ))}
      </ul>
    </Panel>
  )
}
