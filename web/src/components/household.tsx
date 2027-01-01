import { Landmark } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { HouseholdAccount, HouseholdOwner, HouseholdPart } from '@/api/household'
import type { Person } from '@/api/social'
import { toneOf, useFormat } from '@/lib/format'
import { ownerColours, ownerName } from '@/lib/household'
import { daysOf } from '@/lib/householdMoney'
import { useReturnOf } from '@/lib/returns'
import { BrokerLogo } from './BrokerLogo'
import { ButtonLink } from './ButtonLink'
import { ListRow } from './ListRow'
import { Panel } from './Panel'
import { PartList } from './PartList'

/** Where to start when neither of the two shares anything a page could show. */
export const NothingShared = ({ text }: { text: string }) => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 border-b px-5 py-14 text-center">
      <h2 className="text-lg font-semibold">{t('household.nothingTitle')}</h2>
      <p className="max-w-[52ch] text-soft">{text}</p>
      <ButtonLink className="mt-2" to="/settings/household">
        {t('household.choose')}
      </ButtonLink>
    </section>
  )
}

type PartsProps = { parts: HouseholdPart[]; partner: Person | null }

/** How much of it is each person's, as a circle */
export const WhoseItIs = ({ parts, partner }: PartsProps) => {
  const { t } = useTranslation()
  const slices = parts.map((part) => {
    const name = ownerName(t, part.owner, partner)
    return { id: part.owner, name, shortName: name, value: Number(daysOf([part]).at(-1)?.value ?? 0), colour: ownerColours[part.owner] }
  })
  return (
    <Panel title={t('household.whoseItIs')}>
      <PartList parts={slices.filter(({ value }) => value > 0)} total={daysOf(parts).at(-1)?.value ?? null} />
      <p className="text-sm text-muted-foreground">{t('household.whoseHint', { name: partner?.displayName })}</p>
    </Panel>
  )
}

/** Every account either of them shares, the biggest first */
export const SharedAccounts = ({ parts, partner }: PartsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const accounts = parts.flatMap((part) => part.accounts.map((account) => ({ ...account, owner: part.owner })))
  const unknown = accounts.filter(({ bank, value }) => bank && value === null)
  return (
    <Panel title={t('household.accounts')}>
      <ul className="divide-y">
        {accounts
          .toSorted((a, b) => Number(b.value ?? 0) - Number(a.value ?? 0))
          .map((account) => (
            <SharedAccount key={account.accountId} account={account} owner={ownerName(t, account.owner, partner)} />
          ))}
      </ul>
      {unknown.length > 0 && (
        <p className="text-sm text-muted-foreground">
          {t('household.noBalance', { names: format.list(unknown.map(({ name }) => name)) })}
        </p>
      )}
    </Panel>
  )
}

const SharedAccount = ({ account, owner }: { account: HouseholdAccount & { owner: HouseholdOwner }; owner: string }) => {
  const format = useFormat()
  const returnOf = useReturnOf()
  const shown = returnOf(account.returns)
  return (
    <ListRow
      icon={
        account.bank ? (
          <span className="grid w-8 shrink-0 place-items-center text-muted-foreground">
            <Landmark size={18} aria-hidden />
          </span>
        ) : (
          <BrokerLogo name={account.broker ?? account.name} />
        )
      }
      name={account.name}
      detail={owner}
      value={format.money(account.value)}
      note={!account.bank && <span className={toneOf(shown)}>{format.percentChange(shown)}</span>}
    />
  )
}
