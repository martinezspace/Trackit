import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { usePeople, usePeopleSearch, type Person } from '@/api/social'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { Input } from '@/components/ui/input'
import { Window } from '@/components/Window'
import { FollowButton, PersonButton, PersonRow } from '@/components/people'

export type ListName = 'followers' | 'following' | 'requests'

/** One of the user's lists, or finding someone, over the profile */
export const PeopleWindow = ({ list }: { list: ListName | 'find' }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const close = () => navigate({ pathname: '/profile', search }, { preventScrollReset: true })

  return (
    <Window title={t(`people.${list}`)} onClose={close}>
      {list === 'find' ? <Find /> : <List list={list} />}
    </Window>
  )
}

const List = ({ list }: { list: ListName }) => {
  const { t } = useTranslation()
  const people = usePeople(list)
  return (
    <QueryState query={people}>
      {(found) =>
        found.length ? (
          <ul className="divide-y">
            {found.map((person) => (
              <PersonRow key={person.userId} person={person}>
                <Actions list={list} person={person} />
              </PersonRow>
            ))}
          </ul>
        ) : (
          <p className="text-muted-foreground">{t(`people.no.${list}`)}</p>
        )
      }
    </QueryState>
  )
}

const Actions = ({ list, person }: { list: ListName; person: Person }) => {
  const { t } = useTranslation()
  if (list === 'requests') {
    return (
      <>
        <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
        <PersonButton person={person} action="decline" text={t('people.decline')} />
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

const Find = () => {
  const { t } = useTranslation()
  const [query, setQuery] = useState('')
  const found = usePeopleSearch(query)
  const searching = query.trim().replace(/^@/, '').length >= 2

  return (
    <div className="grid gap-3">
      <Field label={t('people.searchLabel')} hint={t('people.searchHint')}>
        {(ids) => (
          <Input
            {...ids}
            type="search"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        )}
      </Field>
      {searching && (
        <QueryState query={found}>
          {(people) =>
            people.length ? (
              <ul className="divide-y" aria-label={t('people.found')}>
                {people.map((person) => (
                  <PersonRow key={person.userId} person={person}>
                    <FollowButton person={person} />
                  </PersonRow>
                ))}
              </ul>
            ) : (
              <p className="text-muted-foreground">{t('people.nobodyFound')}</p>
            )
          }
        </QueryState>
      )}
    </div>
  )
}
