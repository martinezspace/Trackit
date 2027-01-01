import type { ReactNode } from 'react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { usePersonAction, type Person, type PersonAction } from '@/api/social'
import { Avatar } from './Avatar'
import { ErrorMessage } from './ErrorMessage'
import { ListRow } from './ListRow'
import { Button } from './ui/button'

/** The handle, and what they are to the user: a partner, someone followed both ways, or only a follower */
const about = (person: Person, t: TFunction) => {
  const connection = person.partner === 'PARTNER'
    ? 'household.yourHousehold'
    : person.followsYou && (person.following === 'FOLLOWING' ? 'people.friends' : 'people.followsYou')
  return [`@${person.handle}`, ...(connection ? [t(connection)] : [])].join(', ')
}

type RowProps = {
  person: Person
  /** Instead of the handle */
  detail?: string
  /** What can be done about them */
  children?: ReactNode
}

/** Someone in a list, whose name opens their page. Put it in a `<ul className="divide-y">`. */
export const PersonRow = ({ person, detail, children }: RowProps) => {
  const { t } = useTranslation()
  return (
    <ListRow
      icon={<Avatar name={person.displayName} handle={person.handle} />}
      name={person.displayName}
      detail={detail ?? about(person, t)}
      to={`/people/${person.handle}`}
      action={children && <div className="flex shrink-0 flex-wrap items-center justify-end gap-2">{children}</div>}
    />
  )
}

type ActionProps = {
  person: Person
  action: PersonAction
  /** What the button says. Its name for screen readers adds the person, as a list has many. */
  text: string
  variant?: 'default' | 'outline' | 'destructive' | 'ghost' | 'plain'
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
 * Follow, or follow back. "Requested" until they accept, which withdraws the request when pressed. A partner can be
 * followed too, because they see what followers do only when it's shared with them.
 */
export const FollowButton = ({ person, variant = 'plain' }: { person: Person; variant?: 'plain' | 'default' }) => {
  const { t } = useTranslation()
  const quiet = variant === 'plain' ? 'plain' : 'outline'
  if (person.following === 'REQUESTED') {
    return <PersonButton person={person} action="unfollow" variant={quiet} text={t('people.requested')} hint={t('people.withdraw')} />
  }
  if (person.following === 'FOLLOWING') {
    return <PersonButton person={person} action="unfollow" variant={quiet} text={t('people.unfollow')} />
  }
  return <PersonButton person={person} action="follow" variant={variant} text={t(person.followsYou ? 'people.followBack' : 'people.follow')} />
}
