import { Pencil } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Outlet } from 'react-router'
import { useFeed, useProfile } from '@/api/social'
import { ButtonLink } from '@/components/ButtonLink'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { PostList } from '@/components/PostList'
import { TradePrompt } from '@/components/TradePrompt'
import { useHasRoomBeside } from '@/lib/useIsDesktop'
import { NeedsProfile } from './NeedsProfile'
import { Following, Requests, Suggestions } from './People'
import { SocialTabs } from './SocialTabs'

/** Posts from the user and the people they follow. The people are beside them when there's room, else on their own tab. */
export const SocialPage = () => {
  const { t } = useTranslation()
  const profile = useProfile()
  const hasRoom = useHasRoomBeside()

  return (
    <Page
      title={t('posts.title')}
      subtitle={t('posts.from')}
      tabs={<SocialTabs />}
      actions={
        profile.data && (
          <ButtonLink to="/social/write">
            <Pencil aria-hidden />
            {t('posts.writePost')}
          </ButtonLink>
        )
      }
    >
      {profile.data === null ? (
        <NeedsProfile />
      ) : (
        <div className="cells beside:grid-cols-[minmax(0,17fr)_minmax(0,10fr)]">
          <div>
            <TradePrompt />
            <Feed />
          </div>
          {hasRoom && (
            <aside className="divide-y" aria-label={t('posts.people')}>
              <Requests />
              <Following />
              <Suggestions />
            </aside>
          )}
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
        <div className="grid justify-items-start gap-3">
          <p className="text-muted-foreground">{t('posts.emptyFeed')}</p>
          <ButtonLink variant="outline" to="/social/people">
            {t('people.find')}
          </ButtonLink>
        </div>
      }
    />
  )
}
