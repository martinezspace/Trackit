import { Ban, ChevronDown, Ellipsis, House, UserCheck, UserMinus, UserX } from 'lucide-react'
import type { TFunction } from 'i18next'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate, Outlet, useNavigate, useParams } from 'react-router'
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
import { FollowButton, PersonButton } from '@/components/people'
import { PostList } from '@/components/PostList'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Menu, MenuItem } from '@/components/ui/menu'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { publicNameOf } from '@/lib/accountNames'
import { NumbersView, type ShownNumbers } from './NumbersView'

/** Someone else's page, with what they share once they accept the user as a follower */
export const PersonPage = () => {
  const { t } = useTranslation()
  const handle = useParams().handle!
  const page = usePerson(handle)
  const own = useProfile()
  const back = { to: '/social/people', text: t('posts.people') }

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
          <Page title={t('people.notFoundTitle')} back={back}>
            <div className="grid justify-items-start gap-4 px-4 py-5 desktop:px-7">
              <p>{t('people.notFound')}</p>
              <ButtonLink to="/social/people">{t('people.find')}</ButtonLink>
            </div>
          </Page>
        )
      }
    </QueryState>
  )
}

const Person = ({ page: { person, followers, following, sharesWithYou } }: { page: Page_ }) => {
  const { t } = useTranslation()
  const name = person.displayName

  return (
    <Page
      title={name}
      back={{ to: '/social/people', text: t('posts.people') }}
      subtitle={
        <>
          <p className="max-w-[70ch] break-words">{[`@${person.handle}`, person.bio].filter(Boolean).join(', ')}</p>
          <p className="mt-1.5 flex flex-wrap gap-x-5">
            <span>{t('people.followersCount', { count: followers })}</span>
            <span>{t('people.followingCount', { count: following })}</span>
            {person.partner === 'PARTNER' ? (
              <span>{t('household.yourHousehold')}</span>
            ) : (
              person.followsYou && <span>{t('people.followsYou')}</span>
            )}
          </p>
        </>
      }
      picture={<Avatar name={name} handle={person.handle} size="lg" />}
      actions={<Actions person={person} />}
    >
      {person.requestedYou && (
        <Notice text={t('people.wantsToFollow', { name })}>
          <PersonButton person={person} action="decline" variant="plain" text={t('people.decline')} />
          <PersonButton person={person} action="accept" variant="default" text={t('people.accept')} />
        </Notice>
      )}
      {person.partner === 'INVITED_YOU' && (
        <Notice text={t('household.invitesYou', { name })}>
          <ButtonLink to="household">{t('household.answer')}</ButtonLink>
        </Notice>
      )}
      {person.partner === 'INVITED' && (
        <Notice text={t('household.waitingTitle', { name })}>
          <ButtonLink variant="outline" to="household">
            {t('household.withdraw')}
          </ButtonLink>
        </Notice>
      )}
      {sharesWithYou ? (
        <>
          <TheirNumbers person={person} />
          <TheirPosts person={person} />
          <LogoCredit always />
        </>
      ) : (
        <p className="px-4 py-5 text-soft desktop:px-7">
          {t(person.following === 'REQUESTED' ? 'people.numbersAfterAccept' : 'people.followToSee', { name })}
        </p>
      )}
    </Page>
  )
}

const Notice = ({ text, children }: { text: string; children: ReactNode }) => (
  <output className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2 border-b bg-secondary px-4 py-3 desktop:px-7">
    <span className="font-medium">{text}</span>
    <span className="flex gap-2">{children}</span>
  </output>
)

/** Following, and behind it what's done less often: a household together, or not seeing each other at all */
const Actions = ({ person }: { person: Person_ }) => {
  const { t } = useTranslation()
  const household = useHousehold().data
  const act = usePersonAction()
  const following = person.following === 'FOLLOWING'
  // Someone with a partner has nobody else to invite
  const canInvite = person.partner === 'NONE' && household?.partner === null

  return (
    <div className="grid justify-items-end gap-1">
      <div className="flex gap-2.5">
        {!following && <FollowButton person={person} variant="default" />}
        <Menu
          trigger={
            following ? (
              <Button variant="outline">
                <UserCheck aria-hidden />
                {t('people.followingThem')}
                <ChevronDown className="opacity-60" aria-hidden />
              </Button>
            ) : (
              <Button variant="outline" size="icon" aria-label={t('people.more')}>
                <Ellipsis aria-hidden />
              </Button>
            )
          }
        >
          {following && (
            <MenuItem onClick={() => act.mutate({ action: 'unfollow', person })}>
              <UserMinus aria-hidden />
              {t('people.unfollow')}
            </MenuItem>
          )}
          {person.followsYou && (
            <MenuItem onClick={() => act.mutate({ action: 'removeFollower', person })}>
              <UserX aria-hidden />
              {t('people.removeFollower')}
            </MenuItem>
          )}
          {canInvite && (
            <MenuItem link={<Link to="household" />}>
              <House aria-hidden />
              {t('household.share')}
            </MenuItem>
          )}
          {person.partner === 'PARTNER' && (
            <MenuItem link={<Link to="/settings/household" />}>
              <House aria-hidden />
              {t('household.choose')}
            </MenuItem>
          )}
          <MenuItem link={<Link to="block" />}>
            <Ban aria-hidden />
            {t('people.block')}
          </MenuItem>
        </Menu>
      </div>
      <ErrorMessage error={act.error} />
    </div>
  )
}

const TheirPosts = ({ person }: { person: Person_ }) => {
  const { t } = useTranslation()
  const posts = usePersonPosts(person.handle)
  return (
    <section className="border-b" aria-label={t('posts.title')}>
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
  if (numbers.isError) return <div className="border-b px-4 py-5 desktop:px-7"><ErrorMessage error={numbers.error} /></div>
  return (
    <NumbersView
      numbers={data && shownOf(data, t)}
      sharing={data?.sharing ?? noSharing}
      view="follower"
      title={t('people.theirNumbers', { name: person.displayName })}
      nothingShared={t('people.sharesNothing', { name: person.displayName })}
    />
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

/** Blocking is easy to undo, but the other person loses their follow at once, so it's asked first */
export const BlockWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const handle = useParams().handle!
  const person = usePerson(handle).data?.person
  const block = usePersonAction()
  const close = () => navigate('..', { preventScrollReset: true })
  if (!person) return null
  const name = person.displayName

  return (
    <Window
      title={t('people.blockTitle', { name })}
      description={t(person.partner === 'PARTNER' ? 'household.blockText' : 'people.blockText', { name })}
      onClose={close}
    >
      <ErrorMessage error={block.error} />
      <WindowActions onCancel={close}>
        <Button
          variant="destructive"
          disabled={block.isPending}
          onClick={() =>
            block.mutate(
              { action: 'block', person },
              { onSuccess: () => navigate('/social/people', { state: { confirmation: t('people.blocked', { name }) } }) },
            )
          }
        >
          {t('people.block')}
        </Button>
      </WindowActions>
    </Window>
  )
}
