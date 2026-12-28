import { useTranslation } from 'react-i18next'
import { useShareWithPartner } from '@/api/household'
import { useHousehold, useProfile, type HouseholdSharing, type Person } from '@/api/social'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { HouseholdChoices } from '@/components/HouseholdChoices'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { PersonButton, PersonRow } from '@/components/people'
import { useFormat } from '@/lib/format'

/** Who the user shares a household with, or how to start. Invitations are answered on the person's page. */
export const Household = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const profile = useProfile()
  const household = useHousehold()
  // Nobody can be invited without one
  if (!profile.data) {
    return (
      <Panel title={t('household.title')}>
        <QueryState query={profile}>
          {() => (
            <div className="grid gap-3">
              <p className="text-muted-foreground">{t('settings.householdNeedsProfile')}</p>
              <ButtonLink className="justify-self-start" to="/profile">
                {t('profile.makeTitle')}
              </ButtonLink>
            </div>
          )}
        </QueryState>
      </Panel>
    )
  }

  return (
    <Panel title={t('household.title')}>
      <QueryState query={household}>
        {({ partner, since, invited, invitations, sharing }) => (
          <>
            {partner && since && (
              <ul>
                <PersonRow person={partner}>
                  <span className="text-muted-foreground">{t('household.since', { date: format.date(since) })}</span>
                  <ButtonLink variant="outline" to={`/people/${partner.handle}/household`}>
                    {t('household.end')}
                  </ButtonLink>
                </PersonRow>
              </ul>
            )}
            {invited && (
              <ul>
                <PersonRow person={invited}>
                  <span className="text-muted-foreground">{t('household.waiting')}</span>
                  <PersonButton person={invited} action="removeInvitation" text={t('household.withdraw')} />
                </PersonRow>
              </ul>
            )}
            {(partner ?? invited) && <SharedWith person={(partner ?? invited)!} waiting={!partner} sharing={sharing} />}
            {invitations.length > 0 && (
              <ul className="divide-y" aria-label={t('household.invitations')}>
                {invitations.map((person) => (
                  <PersonRow key={person.userId} person={person}>
                    <span className="text-muted-foreground">{t('household.invitedYou')}</span>
                    <ButtonLink to={`/people/${person.handle}/household`}>{t('household.answer')}</ButtonLink>
                  </PersonRow>
                ))}
              </ul>
            )}
            {!partner && !invited && !invitations.length && (
              <>
                <p className="text-muted-foreground">{t('household.intro')}</p>
                <ButtonLink variant="outline" className="justify-self-start" to="/profile/find">
                  {t('people.find')}
                </ButtonLink>
              </>
            )}
          </>
        )}
      </QueryState>
    </Panel>
  )
}

/** What the partner sees, or the one invited will once they accept. Saved as soon as it's changed. */
const SharedWith = ({ person, waiting, sharing }: { person: Person; waiting: boolean; sharing: HouseholdSharing }) => {
  const { t } = useTranslation()
  const share = useShareWithPartner()
  const name = person.displayName
  return (
    <section className="grid grid-cols-1 gap-3 border-t pt-4" aria-labelledby="shared-with">
      <h3 id="shared-with" className="font-semibold">
        {t(waiting ? 'household.theySee' : 'household.theySeeNow', { name })}
      </h3>
      <ErrorMessage error={share.error} />
      <HouseholdChoices
        name={name}
        value={share.isPending ? share.variables.sharing : sharing}
        disabled={share.isPending}
        onChange={(changed) => share.mutate({ personId: person.userId, sharing: changed })}
      />
    </section>
  )
}
