import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { usePerson, usePersonAction, type Person, type PersonAction } from '@/api/social'
import { ErrorMessage } from '@/components/ErrorMessage'
import { HouseholdChoices } from '@/components/HouseholdChoices'
import { Button } from '@/components/ui/button'
import { Window } from '@/components/Window'
import { nothingShared } from '@/lib/sharing'

/**
 * Inviting someone to share a household, answering them, withdrawing or ending it, over their page. What to share is
 * chosen before inviting and before accepting, and nothing is on at the start.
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
  const [sharing, setSharing] = useState(nothingShared)
  const choosing = person.partner === 'NONE' || person.partner === 'INVITED_YOU'
  const sharesNothing = !sharing.followerView && sharing.accounts.length === 0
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
      {choosing && (
        <section className="grid grid-cols-1 gap-3 border-t pt-4" aria-labelledby="what-they-see">
          <h3 id="what-they-see" className="text-lg font-semibold">
            {t('household.theySee', { name })}
          </h3>
          <HouseholdChoices name={name} value={sharing} onChange={setSharing} disabled={act.isPending} />
          <p className="text-sm text-muted-foreground" aria-live="polite">
            {t(sharesNothing ? 'household.sharesNothing' : 'household.onlyYours', { name })}
          </p>
        </section>
      )}
      <ErrorMessage error={act.error} />
      <div className="flex flex-wrap gap-2.5">
        {steps.map(({ action, text, done, variant }) => (
          <Button
            key={action}
            variant={variant}
            disabled={act.isPending}
            onClick={() => act.mutate({ action, person, sharing: choosing ? sharing : undefined }, { onSuccess: () => close(done) })}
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
