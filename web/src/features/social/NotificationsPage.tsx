import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useMarkSeen, useNotifications, useProfile, type Notification } from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ButtonLink } from '@/components/ButtonLink'
import { FollowButton, PersonButton } from '@/components/people'
import { Page } from '@/components/Page'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { useFormat } from '@/lib/format'
import { plainText } from '@/lib/plainText'
import { useHasRoomBeside } from '@/lib/useIsDesktop'
import { NeedsProfile } from './NeedsProfile'
import { Following } from './People'
import { SocialTabs } from './SocialTabs'

/** Who asked something of the user, who accepted them, and comments they'd want to read. Opening it marks all as seen. */
export const NotificationsPage = () => {
  const { t } = useTranslation()
  const profile = useProfile()
  const hasRoom = useHasRoomBeside()
  return (
    <Page title={t('notifications.title')} tabs={<SocialTabs />}>
      {profile.data === null ? (
        <NeedsProfile />
      ) : (
        <div className="cells beside:grid-cols-[minmax(0,17fr)_minmax(0,10fr)]">
          <div className="grid content-start gap-3 px-4 py-4.5 desktop:px-7 desktop:py-5">
            <Loaded />
          </div>
          {hasRoom && (
            <aside aria-label={t('posts.people')}>
              <Following />
            </aside>
          )}
        </div>
      )}
    </Page>
  )
}

const Loaded = () => {
  const { t } = useTranslation()
  const query = useNotifications()
  return (
    <QueryState query={query}>
      {({ pages }) => (
        <>
          <Lists notifications={pages.flatMap((page) => page.notifications)} seenUntil={pages[0]?.seenUntil ?? null} />
          {query.hasNextPage && (
            <Button
              variant="outline"
              className="justify-self-center"
              disabled={query.isFetchingNextPage}
              onClick={() => query.fetchNextPage()}
            >
              {t('notifications.older')}
            </Button>
          )}
        </>
      )}
    </QueryState>
  )
}

type ListsProps = { notifications: Notification[]; seenUntil: string | null }

const Lists = ({ notifications, seenUntil }: ListsProps) => {
  const { t } = useTranslation()
  // As it was on arrival. They're seen from now on, but stay among the new ones until the user leaves.
  const [seenBefore] = useState(seenUntil)
  // One that's answered here keeps its place, so that it doesn't jump away from under the pointer
  const [newOnArrival] = useState(() => new Set(notifications.filter((each) => isNews(each, seenUntil)).map(({ id }) => id)))
  const { mutate: markSeen } = useMarkSeen()
  const newest = notifications[0]?.at

  useEffect(() => {
    if (newest) markSeen(newest)
  }, [newest, markSeen])

  if (!notifications.length) return <p className="text-muted-foreground">{t('notifications.none')}</p>
  const isNew = (each: Notification) => newOnArrival.has(each.id) || isNews(each, seenBefore)
  const lists = [
    { name: t('notifications.new'), items: notifications.filter(isNew), fresh: true },
    { name: t('notifications.earlier'), items: notifications.filter((each) => !isNew(each)), fresh: false },
  ]
  return lists.map(
    ({ name, items, fresh }) =>
      items.length > 0 && (
        <section key={name} className="grid gap-1.5" aria-label={name}>
          <h2 className="text-sm font-semibold text-muted-foreground">{name}</h2>
          <ul className={fresh ? 'grid gap-1' : 'divide-y'} aria-label={name}>
            {items.map((notification) => (
              <Item key={notification.id} notification={notification} fresh={fresh} />
            ))}
          </ul>
        </section>
      ),
  )
}

/** The user said yes already, so it isn't news, and the count doesn't have it either */
const isAnswered = ({ type, person }: Notification) =>
  (type === 'FOLLOW_REQUEST' && !person.requestedYou) ||
  (type === 'PARTNER_INVITATION' && person.partner !== 'INVITED_YOU')

const isNews = (each: Notification, seenUntil: string | null) =>
  !isAnswered(each) && (seenUntil === null || new Date(each.at) > new Date(seenUntil))

const Item = ({ notification, fresh }: { notification: Notification; fresh: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { type, person, comment, at } = notification
  const name = person.displayName
  const invitesYou = type === 'PARTNER_INVITATION' && person.partner === 'INVITED_YOU'
  const asksYou = type === 'FOLLOW_REQUEST' && person.requestedYou
  const canFollowBack = type === 'FOLLOW_REQUEST' && person.followsYou && person.following !== 'FOLLOWING'

  const text = () => {
    if (comment) {
      return t(comment.onOwnPost ? 'notifications.commented' : 'notifications.alsoCommented', {
        name,
        instrument: comment.instrumentName,
      })
    }
    if (type === 'PARTNER_INVITATION') return t(invitesYou ? 'household.invitesYou' : 'household.together', { name })
    if (type === 'PARTNER_ACCEPTED') return t('household.accepted', { name })
    if (type === 'REQUEST_ACCEPTED') return t('notifications.accepted', { name })
    return t(asksYou ? 'people.wantsToFollow' : 'notifications.followsYou', { name })
  }

  return (
    <li className={`-mx-2.5 flex flex-wrap items-center gap-x-3 rounded-xl px-2.5 ${fresh ? 'bg-accent' : ''}`}>
      <Link
        to={comment ? `/social/posts/${comment.postId}#comment-${comment.id}` : `/people/${person.handle}`}
        className="group flex min-h-13 min-w-0 flex-1 basis-60 items-center gap-3 py-2"
      >
        <Avatar name={name} handle={person.handle} />
        <span className="grid min-w-0 flex-1 leading-snug">
          <span className="font-medium break-words group-hover:underline">{text()}</span>{' '}
          <span className="line-clamp-2 text-sm break-words text-muted-foreground first-letter:uppercase">
            <time dateTime={at}>{format.ago(at)}</time>
            {comment && `, “${plainText(comment.body)}”`}
          </span>
        </span>
        {!invitesYou && !asksYou && !canFollowBack && (
          <span className="shrink-0 font-semibold text-primary" aria-hidden>
            {t(comment ? 'notifications.open' : 'notifications.see')}
          </span>
        )}
      </Link>
      {(invitesYou || asksYou || canFollowBack) && (
        <div className="flex gap-2 pb-2.5 pl-12 desktop:py-2 desktop:pl-0">
          {invitesYou && <ButtonLink to={`/people/${person.handle}/household`}>{t('household.answer')}</ButtonLink>}
          {asksYou && (
            <>
              <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
              <PersonButton person={person} action="decline" text={t('people.decline')} />
            </>
          )}
          {canFollowBack && <FollowButton person={person} />}
        </div>
      )}
    </li>
  )
}
