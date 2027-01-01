import { useTranslation } from 'react-i18next'
import { usePeople, usePersonNumbers, useSuggestions, type Person } from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ListRow } from '@/components/ListRow'
import { Panel } from '@/components/Panel'
import { PanelLink } from '@/components/PanelLink'
import { FollowButton, PersonButton, PersonRow } from '@/components/people'
import { toneOf, useFormat } from '@/lib/format'
import { useReturnOf } from '@/lib/returns'
import { usePeriodName } from '@/lib/usePeriodName'

/** Everyone waiting for an answer. Nothing when nobody is. */
export const Requests = () => {
  const { t } = useTranslation()
  const requests = usePeople('requests').data ?? []
  if (!requests.length) return null
  return (
    <Panel title={t('posts.wantToFollow')}>
      <ul className="divide-y">
        {requests.map((person) => (
          <PersonRow key={person.userId} person={person}>
            <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
            <PersonButton person={person} action="decline" text={t('people.decline')} />
          </PersonRow>
        ))}
      </ul>
    </Panel>
  )
}

const shownFollowed = 4

/** The first few people the user follows, with how they're doing when they share it */
export const Following = () => {
  const { t } = useTranslation()
  const following = (usePeople('following').data ?? []).filter(({ following }) => following === 'FOLLOWING')
  if (!following.length) return null
  return (
    <Panel
      title={t('posts.youFollow')}
      action={
        following.length > shownFollowed && (
          <PanelLink to="/profile/following">{t('posts.seeAll', { count: following.length })}</PanelLink>
        )
      }
    >
      <ul className="divide-y">
        {following.slice(0, shownFollowed).map((person) => (
          <Followed key={person.userId} person={person} />
        ))}
      </ul>
    </Panel>
  )
}

const Followed = ({ person }: { person: Person }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const returnOf = useReturnOf()
  const periodName = usePeriodName([])
  const numbers = usePersonNumbers(person.handle)
  const shares = numbers.data?.sharing.performance && numbers.data.accounts.length > 0
  const earned = shares ? returnOf(numbers.data!.performance) : null

  return (
    <ListRow
      icon={<Avatar name={person.displayName} handle={person.handle} />}
      name={person.displayName}
      aside={shares && periodName.toLocaleLowerCase()}
      value={
        numbers.data &&
        (shares ? format.percentChange(earned) : <span className="font-normal text-muted-foreground">{t('people.notShared')}</span>)
      }
      tone={shares ? toneOf(earned) : ''}
      to={`/people/${person.handle}`}
    />
  )
}

/** Never based on what anyone owns: only on whom the people the user follows follow */
export const Suggestions = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const suggestions = useSuggestions().data ?? []
  if (!suggestions.length) return null
  return (
    <Panel title={t('posts.mayKnow')}>
      <ul className="divide-y">
        {suggestions.map(({ person, followedBy, followedByCount }) => {
          const others = followedByCount - followedBy.length
          const names = format.list(others > 0 ? [...followedBy, t('posts.others', { count: others })] : followedBy)
          return (
            <PersonRow key={person.userId} person={person} detail={t('posts.followedBy', { names })}>
              <FollowButton person={person} />
            </PersonRow>
          )
        })}
      </ul>
    </Panel>
  )
}

/** Blocking hides people both ways, so this is the only place they're listed. Nothing when nobody is. */
export const Blocked = () => {
  const { t } = useTranslation()
  const blocked = usePeople('blocked').data ?? []
  if (!blocked.length) return null
  return (
    <Panel title={t('people.blockedPeople')}>
      <p className="text-sm text-muted-foreground">{t('people.blockedHint')}</p>
      <ul className="divide-y">
        {blocked.map((person) => (
          <ListRow
            key={person.userId}
            icon={<Avatar name={person.displayName} handle={person.handle} />}
            name={person.displayName}
            detail={`@${person.handle}`}
            action={<PersonButton person={person} action="unblock" variant="plain" text={t('people.unblock')} />}
          />
        ))}
      </ul>
    </Panel>
  )
}
