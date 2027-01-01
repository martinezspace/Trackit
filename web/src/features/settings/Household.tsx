import { useTranslation } from 'react-i18next'
import { useHouseholdMoney, useShareWithPartner } from '@/api/household'
import { useHousehold, useProfile, type HouseholdSharing, type Person } from '@/api/social'
import { BrokerLogo } from '@/components/BrokerLogo'
import { ButtonLink } from '@/components/ButtonLink'
import { ErrorMessage } from '@/components/ErrorMessage'
import { HouseholdChoices } from '@/components/HouseholdChoices'
import { ListRow } from '@/components/ListRow'
import { PersonButton, PersonRow } from '@/components/people'
import { QueryState } from '@/components/QueryState'
import { WalletTile } from '@/components/WalletTile'
import { useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { Group, SettingsTopic } from './SettingsTopic'

/** Who the user shares a household with and what each sees, or how to start. Invitations are answered on the person's page. */
export const Household = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const profile = useProfile()
  const household = useHousehold()
  const partner = household.data?.partner
  const since = household.data?.since

  return (
    <SettingsTopic
      topic="household"
      subtitle={partner && since ? t('household.sinceWith', { name: partner.displayName, date: format.date(since) }) : undefined}
    >
      {profile.data ? (
        <QueryState query={household}>
          {({ partner, invited, invitations, sharing }) => (
            <>
              {invited && (
                <ul>
                  <PersonRow person={invited} detail={t('household.waiting')}>
                    <PersonButton person={invited} action="removeInvitation" text={t('household.withdraw')} />
                  </PersonRow>
                </ul>
              )}
              {invitations.length > 0 && (
                <ul className="divide-y" aria-label={t('household.invitations')}>
                  {invitations.map((person) => (
                    <PersonRow key={person.userId} person={person} detail={t('household.invitedYou')}>
                      <ButtonLink to={`/people/${person.handle}/household`}>{t('household.answer')}</ButtonLink>
                    </PersonRow>
                  ))}
                </ul>
              )}
              {(partner ?? invited) && <SharedWith person={(partner ?? invited)!} waiting={!partner} sharing={sharing} />}
              {partner && <SharedByThem person={partner} />}
              {partner && (
                <ButtonLink
                  variant="outline"
                  className="justify-self-start text-destructive hover:bg-destructive/10"
                  to={`/people/${partner.handle}/household`}
                >
                  {t('household.end')}
                </ButtonLink>
              )}
              {!partner && !invited && !invitations.length && (
                <div className="grid justify-items-start gap-4">
                  <p className="max-w-[64ch] text-soft">{t('household.intro')}</p>
                  <ButtonLink to="/social/people">{t('people.find')}</ButtonLink>
                </div>
              )}
            </>
          )}
        </QueryState>
      ) : (
        // Nobody can be invited without one
        <QueryState query={profile}>
          {() => (
            <div className="grid justify-items-start gap-4">
              <p className="max-w-[64ch] text-soft">{t('settings.householdNeedsProfile')}</p>
              <ButtonLink to="/profile">{t('profile.makeTitle')}</ButtonLink>
            </div>
          )}
        </QueryState>
      )}
    </SettingsTopic>
  )
}

/** What the partner sees, or the one invited will once they accept. Saved as soon as it's changed. */
const SharedWith = ({ person, waiting, sharing }: { person: Person; waiting: boolean; sharing: HouseholdSharing }) => {
  const { t } = useTranslation()
  const share = useShareWithPartner()
  const title = t(waiting ? 'household.theySee' : 'household.theySeeOfYours', { name: person.displayName })
  return (
    <Group title={title}>
      <ErrorMessage error={share.error} />
      <HouseholdChoices
        label={title}
        value={share.isPending ? share.variables.sharing : sharing}
        disabled={share.isPending}
        onChange={(changed) => share.mutate({ personId: person.userId, sharing: changed })}
      />
    </Group>
  )
}

/** Only they can change it, so it's a list to read. Nothing when they share nothing. */
const SharedByThem = ({ person }: { person: Person }) => {
  const { t } = useTranslation()
  const parts = useHouseholdMoney(datesOf('1D')).data?.parts ?? []
  const accounts = parts.filter(({ owner }) => owner === 'PARTNER').flatMap((part) => part.accounts)
  if (!accounts.length) return null
  return (
    <Group title={t('household.youSee', { name: person.displayName })}>
      <ul className="divide-y">
        {accounts.map(({ accountId, name, broker, bank }) => (
          <ListRow
            key={accountId}
            icon={bank ? <WalletTile /> : <BrokerLogo name={broker ?? name} />}
            name={name}
            detail={t(bank ? 'household.bankAccount' : 'household.everythingInIt')}
          />
        ))}
      </ul>
    </Group>
  )
}
