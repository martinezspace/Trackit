import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams } from 'react-router'
import { useAccounts } from '@/api/accounts'
import { usePerson, usePersonAction, useProfile, type Person, type PersonAction } from '@/api/social'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { publicNameOf } from '@/lib/accountNames'
import { sharingItems } from '@/lib/sharing'

/**
 * Inviting someone to share a household, answering them, withdrawing or ending it, over their page. What the other one
 * will see is listed before anything is agreed to.
 */
export const HouseholdWindow = () => {
  const person = usePerson(useParams().handle!).data?.person
  return person ? <Open person={person} /> : null
}

type Step = { action: PersonAction; text: string; done: string; variant?: 'outline' | 'destructive' }

const Open = ({ person }: { person: Person }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const act = usePersonAction()
  const name = person.displayName
  const close = (confirmation?: string) =>
    navigate('..', { preventScrollReset: true, state: confirmation && { confirmation } })

  const { title, text, steps } = {
    NONE: {
      title: t('household.shareTitle', { name }),
      text: t('household.shareText', { name }),
      steps: [{ action: 'invitePartner', text: t('household.invite'), done: t('household.inviteSent', { name }) }],
    },
    INVITED: {
      title: t('household.waitingTitle', { name }),
      text: t('household.waitingText', { name }),
      steps: [
        { action: 'removeInvitation', text: t('household.withdraw'), done: t('household.withdrawn'), variant: 'outline' },
      ],
    },
    INVITED_YOU: {
      title: t('household.shareTitle', { name }),
      text: t('household.answerText', { name }),
      steps: [
        { action: 'acceptPartner', text: t('people.accept'), done: t('household.together', { name }) },
        { action: 'removeInvitation', text: t('people.decline'), done: t('household.declined'), variant: 'outline' },
      ],
    },
    PARTNER: {
      title: t('household.endTitle', { name }),
      text: t('household.endText', { name }),
      steps: [
        { action: 'endHousehold', text: t('household.end'), done: t('household.ended', { name }), variant: 'destructive' },
      ],
    },
  }[person.partner] as { title: string; text: string; steps: Step[] }

  return (
    <Window title={title} description={text} onClose={() => close()}>
      {person.partner !== 'PARTNER' && <WhatTheySee name={name} />}
      <ErrorMessage error={act.error} />
      <div className="flex flex-wrap gap-2.5">
        {steps.map(({ action, text, done, variant }) => (
          <Button
            key={action}
            variant={variant}
            disabled={act.isPending}
            onClick={() => act.mutate({ action, person }, { onSuccess: () => close(done) })}
          >
            {text}
          </Button>
        ))}
        <Button variant="ghost" onClick={() => close()}>
          {t('household.notNow')}
        </Button>
      </div>
    </Window>
  )
}

/** Exactly what followers see now, since a partner sees the same without following */
const WhatTheySee = ({ name }: { name: string }) => {
  const { t } = useTranslation()
  const profile = useProfile().data
  const accounts = useAccounts().data
  if (!profile || !accounts) return null
  const shared = accounts.flatMap((account) => {
    const found = profile.accounts.find(({ accountId }) => accountId === account.id)
    return found
      ? [publicNameOf(t, { accountType: account.accountType, broker: account.brokerName, accountName: found.publicName })]
      : []
  })

  return (
    <section className="grid gap-2" aria-labelledby="what-they-see">
      <h3 id="what-they-see" className="font-semibold">
        {t('household.theySee', { name })}
      </h3>
      <ul className="grid list-disc gap-1 pl-5" aria-labelledby="what-they-see">
        {sharingItems
          .filter((item) => profile.sharing[item])
          .map((item) => (
            <li key={item}>{t(`settings.share.${item}`)}</li>
          ))}
        {shared.map((account, index) => (
          <li key={index}>{t('household.account', { account })}</li>
        ))}
        <li>{t('household.posts')}</li>
      </ul>
      <p className="text-sm text-muted-foreground">
        {t('household.staysYours')}{' '}
        <Link className="font-semibold text-primary hover:underline" to="/settings#sharing">
          {t('household.changeSharing')}
        </Link>
      </p>
    </section>
  )
}
