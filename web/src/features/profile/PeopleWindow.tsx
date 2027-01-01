import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { usePeople, useProfile, type Person } from '@/api/social'
import { FollowButton, PersonButton, PersonRow } from '@/components/people'
import { QueryState } from '@/components/QueryState'
import { SearchField } from '@/components/SearchField'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Window } from '@/components/Window'
import { useCloseWindow } from '@/lib/useLeave'

export type ListName = 'followers' | 'following' | 'requests'

/** Who follows the user, whom they follow and who asks to, one list at a time, over the profile */
export const PeopleWindow = ({ list }: { list: ListName }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const profile = useProfile().data
  const { close } = useCloseWindow({ pathname: '/profile', search })
  const lists: ListName[] = ['followers', 'following', ...(profile?.requests || list === 'requests' ? ['requests' as const] : [])]

  return (
    <Window title={t('people.connections')} onClose={close}>
      <SegmentedControl
        label={t('people.connections')}
        options={lists.map((each) => ({ value: each, text: t(`people.${each}`), count: profile?.[each] }))}
        value={list}
        onChange={(chosen) => navigate({ pathname: `/profile/${chosen}`, search }, { preventScrollReset: true, replace: true })}
      />
      <List key={list} list={list} />
    </Window>
  )
}

/** A short list is seen at once, without looking for anyone in it */
const longList = 7

const List = ({ list }: { list: ListName }) => {
  const { t } = useTranslation()
  const people = usePeople(list)
  const [query, setQuery] = useState('')
  const wanted = query.trim().replace(/^@/, '').toLocaleLowerCase()
  const fits = ({ displayName, handle }: Person) => displayName.toLocaleLowerCase().includes(wanted) || handle.includes(wanted)

  return (
    <QueryState query={people}>
      {(everyone) => {
        const found = everyone.filter(fits)
        return (
          <>
            {everyone.length > longList && (
              <SearchField className="w-full" label={t('people.searchLabel')} hint={t('people.searchLabel')} value={query} onChange={setQuery} />
            )}
            {found.length ? (
              <ul className="divide-y" aria-label={t(`people.${list}`)}>
                {found.map((person) => (
                  <PersonRow key={person.userId} person={person}>
                    <Actions list={list} person={person} />
                  </PersonRow>
                ))}
              </ul>
            ) : (
              <p className="text-muted-foreground">{t(wanted ? 'people.nobodyFound' : `people.no.${list}`)}</p>
            )}
          </>
        )
      }}
    </QueryState>
  )
}

const Actions = ({ list, person }: { list: ListName; person: Person }) => {
  const { t } = useTranslation()
  if (list === 'requests') {
    return (
      <>
        <PersonButton person={person} action="decline" variant="plain" text={t('people.decline')} />
        <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
      </>
    )
  }
  if (list === 'followers') {
    return (
      <>
        {person.following !== 'FOLLOWING' && <FollowButton person={person} />}
        <PersonButton person={person} action="removeFollower" variant="ghost" text={t('people.remove')} />
      </>
    )
  }
  return <FollowButton person={person} />
}
