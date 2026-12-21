import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { usePersonAction, type Person, type PersonAction } from '@/api/social'
import { Avatar } from './Avatar'
import { ErrorMessage } from './ErrorMessage'
import { Button } from './ui/button'

/** Partner, friends when both follow each other, or whether they follow the user. Following them shows on the button. */
export const Connection = ({ person }: { person: Person }) => {
  const { t } = useTranslation()
  const isPartner = person.partner === 'PARTNER'
  if (!isPartner && !person.followsYou) return null
  const connection = person.following === 'FOLLOWING' ? 'people.friends' : 'people.followsYou'
  return (
    <span className="rounded-full bg-accent px-2 py-0.5 text-xs font-semibold text-primary">
      {t(isPartner ? 'household.partner' : connection)}
    </span>
  )
}

/** Someone in a list: their picture, name and handle, which open their page, and what can be done */
export const PersonRow = ({ person, children }: { person: Person; children?: ReactNode }) => (
  <li className="flex flex-wrap items-center gap-3 py-2">
    <Avatar name={person.displayName} handle={person.handle} />
    <Link to={`/people/${person.handle}`} className="grid min-w-0 flex-1 hover:underline">
      <span className="flex items-center gap-2">
        <span className="truncate font-semibold">{person.displayName}</span>
        <Connection person={person} />
      </span>
      <span className="truncate text-sm text-muted-foreground">@{person.handle}</span>
    </Link>
    {children && <div className="flex flex-wrap items-center gap-2">{children}</div>}
  </li>
)

type ActionProps = {
  person: Person
  action: PersonAction
  /** What the button says. Its name for screen readers adds the person, as a list has many. */
  text: string
  variant?: 'default' | 'outline' | 'destructive' | 'ghost'
  hint?: string
}

/** One thing to do about someone, with the reason when it's refused */
export const PersonButton = ({ person, action, text, variant = 'outline', hint }: ActionProps) => {
  const { t } = useTranslation()
  const act = usePersonAction()
  return (
    <span className="grid gap-1">
      <Button
        variant={variant}
        disabled={act.isPending}
        title={hint}
        aria-label={t('people.actionFor', { action: text, name: person.displayName })}
        onClick={() => act.mutate({ action, person })}
      >
        {text}
      </Button>
      <ErrorMessage error={act.error} />
    </span>
  )
}

/**
 * Follow, or follow back. "Requested" until they accept, which withdraws the request when pressed. A partner sees
 * everything a follower does, so there's nothing to follow.
 */
export const FollowButton = ({ person }: { person: Person }) => {
  const { t } = useTranslation()
  if (person.partner === 'PARTNER' && person.following === 'NONE') return null
  if (person.following === 'REQUESTED') {
    return <PersonButton person={person} action="unfollow" text={t('people.requested')} hint={t('people.withdraw')} />
  }
  if (person.following === 'FOLLOWING') {
    return <PersonButton person={person} action="unfollow" text={t('people.unfollow')} />
  }
  return (
    <PersonButton
      person={person}
      action="follow"
      variant="default"
      text={t(person.followsYou ? 'people.followBack' : 'people.follow')}
    />
  )
}
