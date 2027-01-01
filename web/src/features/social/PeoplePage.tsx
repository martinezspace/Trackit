import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { usePeopleSearch, useProfile } from '@/api/social'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { FollowButton, PersonRow } from '@/components/people'
import { QueryState } from '@/components/QueryState'
import { SearchField } from '@/components/SearchField'
import { NeedsProfile } from './NeedsProfile'
import { Blocked, Following, Requests, Suggestions } from './People'
import { SocialTabs } from './SocialTabs'

/** Finding someone, whom the user follows, and who waits for an answer */
export const PeoplePage = () => {
  const { t } = useTranslation()
  const profile = useProfile()
  const [query, setQuery] = useState('')
  const searching = query.trim().replace(/^@/, '').length >= 2

  return (
    <Page title={t('posts.people')} tabs={<SocialTabs />}>
      {profile.data === null ? (
        <NeedsProfile />
      ) : (
        <>
          <div className="border-b px-4 py-4 desktop:px-7">
            <SearchField className="desktop:w-96" label={t('people.searchLabel')} hint={t('people.searchFor')} value={query} onChange={setQuery} />
          </div>
          {searching ? (
            <div className="border-b">
              <Found query={query} />
            </div>
          ) : (
            <div className="cells-flow">
              <Requests />
              <Following />
              <Suggestions />
              <Blocked />
            </div>
          )}
        </>
      )}
    </Page>
  )
}

const Found = ({ query }: { query: string }) => {
  const { t } = useTranslation()
  const found = usePeopleSearch(query)
  return (
    <Panel title={t('people.found')} className="max-w-[720px] desktop:px-7">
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
    </Panel>
  )
}
