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

/** Who asked something of the user, who accepted them, and comments they'd want to read. Opening it marks all as seen. */
export const NotificationsPage = () => {
  const { t } = useTranslation()
  const profile = useProfile()
  return (
    <Page title={t('notifications.title')} back={{ to: '/social', text: t('nav.social') }}>
      <div className="grid max-w-[860px] gap-3 rounded-2xl bg-card px-4 py-4 desktop:px-6 desktop:py-5">
        {profile.data === null ? (
          <>
            <p>{t('posts.makeProfile')}</p>
            <ButtonLink className="justify-self-start" to="/profile">
              {t('profile.makeTitle')}
            </ButtonLink>
          </>
        ) : (
          <Loaded />
        )}
      </div>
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
          <List notifications={pages.flatMap((page) => page.notifications)} seenUntil={pages[0]?.seenUntil ?? null} />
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

type ListProps = { notifications: Notification[]; seenUntil: string | null }

const List = ({ notifications, seenUntil }: ListProps) => {
  const { t } = useTranslation()
  // As it was on arrival. They're seen from now on, but stay marked as new until the user leaves.
  const [seenBefore] = useState(seenUntil)
  const { mutate: markSeen } = useMarkSeen()
  const newest = notifications[0]?.at

  useEffect(() => {
    if (newest) markSeen(newest)
  }, [newest, markSeen])

  if (!notifications.length) return <p className="text-muted-foreground">{t('notifications.none')}</p>
  return (
    <ul className="grid gap-1" aria-label={t('notifications.title')}>
      {notifications.map((notification) => (
        <Item
          key={notification.id}
          notification={notification}
          isNew={!isAnswered(notification) && (seenBefore === null || new Date(notification.at) > new Date(seenBefore))}
        />
      ))}
    </ul>
  )
}

/** The user said yes already, so it isn't news, and the count doesn't have it either */
const isAnswered = ({ type, person }: Notification) =>
  (type === 'FOLLOW_REQUEST' && !person.requestedYou) ||
  (type === 'PARTNER_INVITATION' && person.partner !== 'INVITED_YOU')

const Item = ({ notification, isNew }: { notification: Notification; isNew: boolean }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { type, person, comment, at } = notification
  const name = person.displayName
  const invitesYou = type === 'PARTNER_INVITATION' && person.partner === 'INVITED_YOU'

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
    return t(person.requestedYou ? 'people.wantsToFollow' : 'notifications.followsYou', { name })
  }

  return (
    <li className={`-mx-2 flex flex-wrap items-center gap-3 rounded-lg p-2 ${isNew ? 'bg-accent' : ''}`}>
      <Link
        to={comment ? `/social/posts/${comment.postId}#comment-${comment.id}` : `/people/${person.handle}`}
        className="group flex min-h-11 min-w-56 flex-1 items-start gap-3"
      >
        <Avatar name={name} handle={person.handle} />
        <span className="grid min-w-0">
          <span className={`break-words group-hover:underline ${isNew ? 'font-semibold' : ''}`}>{text()}</span>
          {comment && <span className="line-clamp-2 break-words text-muted-foreground">{plainText(comment.body)}</span>}
          <span className="text-sm text-muted-foreground">
            {isNew && <span className="font-semibold text-primary">{t('notifications.new')} · </span>}
            <time dateTime={at}>{format.ago(at)}</time>
          </span>
        </span>
      </Link>
      {invitesYou && (
        <div className="pl-12 desktop:pl-0">
          <ButtonLink to={`/people/${person.handle}/household`}>{t('household.answer')}</ButtonLink>
        </div>
      )}
      {type === 'FOLLOW_REQUEST' && person.requestedYou && (
        <div className="flex gap-2 pl-12 desktop:pl-0">
          <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
          <PersonButton person={person} action="decline" text={t('people.decline')} />
        </div>
      )}
      {type === 'FOLLOW_REQUEST' && person.followsYou && person.following !== 'FOLLOWING' && (
        <div className="pl-12 desktop:pl-0">
          <FollowButton person={person} />
        </div>
      )}
    </li>
  )
}
