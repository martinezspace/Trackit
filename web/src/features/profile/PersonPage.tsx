import { Ban } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Navigate, Outlet, useNavigate, useParams } from 'react-router'
import { usePerson, usePersonAction, useProfile, type PersonPage as Page_ } from '@/api/social'
import { Avatar } from '@/components/Avatar'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Page } from '@/components/Page'
import { QueryState } from '@/components/QueryState'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { useFormat } from '@/lib/format'
import { Connection, FollowButton, PersonButton } from './people'

/** Someone else's page. What they share comes later, with following. */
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

const Person = ({ page: { person, followers, following } }: { page: Page_ }) => {
  const { t } = useTranslation()
  const format = useFormat()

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
      <div className="flex flex-wrap items-center gap-3">
        <Connection person={person} />
        <span>{t('people.followersCount', { count: followers })}</span>
        <span>{t('people.followingCount', { count: following })}</span>
      </div>
      {person.bio && <p className="max-w-[720px] break-words">{person.bio}</p>}
    </Page>
  )
}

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
      description={t('people.blockText', { name: person.displayName })}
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
