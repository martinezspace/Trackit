import { Ban, House } from 'lucide-react'
import type { TFunction } from 'i18next'
import { useTranslation } from 'react-i18next'
import { Navigate, Outlet, useNavigate, useParams } from 'react-router'
import {
  useHousehold,
  usePerson,
  usePersonAction,
  usePersonNumbers,
  usePersonPosts,
  useProfile,
  type Person as Person_,
  type PersonNumbers,
  type PersonPage as Page_,
} from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { PostList } from '@/components/PostList'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { publicNameOf } from '@/lib/accountNames'
import { useFormat } from '@/lib/format'
import { NumbersView, type ShownNumbers } from './NumbersView'
import { Connection, FollowButton, PersonButton } from '@/components/people'

/** Someone else's page, with what they share once they accept the user as a follower */
export const PersonPage = () => {
  const { t } = useTranslation()
  const handle = useParams().handle!
  const page = usePerson(handle)
  const own = useProfile()

  if (own.data && own.data.handle === handle.toLowerCase()) return <Navigate to="/profile" replace />
  return (
    <QueryState query={page}>
      {(found) =>
        found ? (
          <>
            <Person page={found} />
            <Outlet />
          </>
        ) : (
          <Page title={t('people.notFoundTitle')}>
            <p>{t('people.notFound')}</p>
            <ButtonLink className="justify-self-start" to="/profile/find">
              {t('people.find')}
            </ButtonLink>
          </Page>
        )
      }
    </QueryState>
  )
}

const Person = ({ page: { person, followers, following, sharesWithYou } }: { page: Page_ }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const household = useHousehold().data
  // Someone with a partner has nobody else to invite
  const canInvite = person.partner === 'NONE' && household?.partner === null

  return (
    <Page
      title={person.displayName}
      subtitle={t('profile.since', { handle: person.handle, month: format.monthAndYear(person.createdAt) })}
      picture={<Avatar name={person.displayName} handle={person.handle} size="lg" />}
      actions={
        <>
          <FollowButton person={person} />
          {person.followsYou && (
            <PersonButton person={person} action="removeFollower" text={t('people.removeFollower')} />
          )}
          {(canInvite || person.partner === 'INVITED' || person.partner === 'PARTNER') && (
            <ButtonLink variant="outline" to="household">
              <House aria-hidden />
              {t(householdTexts[person.partner])}
            </ButtonLink>
          )}
          <ButtonLink variant="ghost" to="block">
            <Ban aria-hidden />
            {t('people.block')}
          </ButtonLink>
        </>
      }
    >
      {person.requestedYou && (
        <output className="flex flex-wrap items-center gap-3 rounded-xl bg-accent px-4 py-3">
          <span className="font-medium">{t('people.wantsToFollow', { name: person.displayName })}</span>
          <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
          <PersonButton person={person} action="decline" text={t('people.decline')} />
        </output>
      )}
      {person.partner === 'INVITED_YOU' && (
        <output className="flex flex-wrap items-center gap-3 rounded-xl bg-accent px-4 py-3">
          <span className="font-medium">{t('household.invitesYou', { name: person.displayName })}</span>
          <ButtonLink to="household">{t('household.answer')}</ButtonLink>
        </output>
      )}
      {person.partner === 'PARTNER' && (
        <div className="flex flex-wrap items-center gap-3 rounded-xl bg-card px-4 py-3">
          <span className="font-medium">{t('household.withThem', { name: person.displayName })}</span>
          <ButtonLink variant="outline" to="/?view=household">
            {t('household.see')}
          </ButtonLink>
          <ButtonLink variant="ghost" to="/settings#household">
            {t('household.choose')}
          </ButtonLink>
        </div>
      )}
      <div className="flex flex-wrap items-center gap-3">
        <Connection person={person} />
        <span>{t('people.followersCount', { count: followers })}</span>
        <span>{t('people.followingCount', { count: following })}</span>
      </div>
      {person.bio && <p className="max-w-[720px] break-words">{person.bio}</p>}
      {sharesWithYou ? (
        <>
          <TheirNumbers person={person} />
          <TheirPosts person={person} />
          <LogoCredit always />
        </>
      ) : (
        <p className="mt-2 text-muted-foreground">
          {t(person.following === 'REQUESTED' ? 'people.numbersAfterAccept' : 'people.followToSee', {
            name: person.displayName,
          })}
        </p>
      )}
    </Page>
  )
}

const householdTexts = {
  NONE: 'household.share',
  INVITED: 'household.invited',
  INVITED_YOU: 'household.answer',
  PARTNER: 'household.end',
} as const

const TheirPosts = ({ person }: { person: Person_ }) => {
  const { t } = useTranslation()
  const posts = usePersonPosts(person.handle)
  return (
    <section className="mt-2 grid max-w-[860px] gap-3" aria-labelledby="posts-title">
      <h2 id="posts-title" className="text-xl font-medium">
        {t('posts.title')}
      </h2>
      <PostList
        posts={posts}
        label={t('posts.title')}
        empty={<p className="text-muted-foreground">{t('posts.noneOfTheirs', { name: person.displayName })}</p>}
      />
    </section>
  )
}

/** What they share, for their followers, and a partner they let */
const TheirNumbers = ({ person }: { person: Person_ }) => {
  const { t } = useTranslation()
  const numbers = usePersonNumbers(person.handle)
  const data = numbers.data
  return (
    <>
      <NumbersView
        numbers={data && shownOf(data, t)}
        sharing={data?.sharing ?? noSharing}
        view="follower"
        title={t('people.theirNumbers', { name: person.displayName })}
        nothingShared={t('people.sharesNothing', { name: person.displayName })}
      />
      {numbers.isError && <ErrorMessage error={numbers.error} />}
    </>
  )
}

const noSharing = {
  savingsRate: false,
  performance: false,
  netWorthGrowth: false,
  portfolioInPosts: false,
  amountSaved: false,
  netWorth: false,
}

const number = (value: string | null) => (value === null ? null : Number(value))

const shownOf = (numbers: PersonNumbers, t: TFunction): ShownNumbers => ({
  days: [{ date: numbers.from }, { date: numbers.to }],
  to: numbers.to,
  savingsRate: number(numbers.savingsRate),
  amountSaved: number(numbers.amountSaved),
  netWorth: number(numbers.netWorth),
  netWorthGrowth: number(numbers.netWorthGrowth),
  performance: numbers.performance,
  accounts: numbers.accounts.map((account, index) => ({
    id: String(index),
    publicName: publicNameOf(t, account),
    shared: true,
    performance: account.performance,
    holdings:
      account.holdings?.map(({ instrumentId, name, ticker, share }) => ({
        id: instrumentId,
        name,
        ticker,
        share: Number(share),
      })) ?? null,
  })),
})

/** Blocking is easy to undo in Settings, but the other person loses their follow at once, so it's asked first */
export const BlockWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const handle = useParams().handle!
  const person = usePerson(handle).data?.person
  const block = usePersonAction()
  const close = () => navigate('..', { preventScrollReset: true })
  if (!person) return null

  return (
    <Window
      title={t('people.blockTitle', { name: person.displayName })}
      description={t(person.partner === 'PARTNER' ? 'household.blockText' : 'people.blockText', {
        name: person.displayName,
      })}
      onClose={close}
    >
      <ErrorMessage error={block.error} />
      <div className="flex flex-wrap gap-2.5">
        <Button
          variant="destructive"
          disabled={block.isPending}
          onClick={() =>
            block.mutate(
              { action: 'block', person },
              {
                onSuccess: () =>
                  navigate('/profile', {
                    state: { confirmation: t('people.blocked', { name: person.displayName }) },
                  }),
              },
            )
          }
        >
          {t('people.block')}
        </Button>
        <Button variant="outline" onClick={close}>
          {t('people.cancel')}
        </Button>
      </div>
    </Window>
  )
}
