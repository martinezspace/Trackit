import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useHouseholdCosts, useHouseholdPayments, useHouseholdSpendingDays, type HouseholdCosts } from '@/api/household'
import type { Person } from '@/api/social'
import type { FactCell } from '@/components/FactCells'
import { NothingShared } from '@/components/household'
import { Confirmation, PageTitle } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PanelLink } from '@/components/PanelLink'
import { PartList } from '@/components/PartList'
import { QueryState } from '@/components/QueryState'
import { firstYearToChoose, useBankPeriod, type BankPeriod } from '@/lib/bankPeriod'
import { inOrder, type BudgetRow } from '@/lib/budget'
import { useFormat } from '@/lib/format'
import { ownerColours, ownerName, useHouseholdView } from '@/lib/household'
import { BankingTabs } from './BankingTabs'
import { useBankingLink } from './link'
import { useHouseholdAmounts } from './categories'
import { CategoryRows } from './CategoryRows'
import { PaymentRow } from './HouseholdPayments'
import { LimitRows } from './LimitRows'
import { useHouseholdMonthLimits } from './limits'
import { SpendingHero } from './SpendingHero'

const totalOf = ({ payers }: HouseholdCosts) =>
  payers.some(({ spent }) => spent === null) ? null : payers.reduce((sum, { spent }) => sum + Number(spent), 0)

/** Rounded, so that a grosz of floating point isn't a difference. Unknown unless both share what they pay. */
const differenceOf = ({ payers }: HouseholdCosts) => {
  const [mine, theirs] = (['ME', 'PARTNER'] as const).map((owner) => payers.find((each) => each.owner === owner))
  if (!mine?.sharing || !theirs?.sharing || mine.spent === null || theirs.spent === null) return null
  return Math.round((Number(mine.spent) - Number(theirs.spent)) * 100) / 100
}

/** Both people's costs, or how to start sharing them */
export const WithCosts = ({ costs, children }: { costs: ReturnType<typeof useHouseholdCosts>; children: ReactNode }) => {
  const { t } = useTranslation()
  if (costs.data) return costs.data.payers.some(({ sharing }) => sharing) ? children : <NothingShared text={t('household.nothingCosts')} />
  return (
    <div className="px-4 py-5 desktop:px-7">
      <QueryState query={costs}>{() => null}</QueryState>
    </div>
  )
}

/**
 * What the user and their partner spent together from the accounts they share with their payments, and who paid.
 * There's no income here and no savings rate, because neither is shared.
 */
export const HouseholdBanking = () => {
  const { t } = useTranslation()
  const { partner } = useHouseholdView()
  const { period } = useBankPeriod()
  const costs = useHouseholdCosts(period)

  return (
    <>
      <PageTitle>{t('nav.banking')}</PageTitle>
      <BankingTabs />
      <Confirmation />
      <WithCosts costs={costs}>
        {costs.data && <Costs costs={costs.data} outdated={costs.isPlaceholderData} period={period} partner={partner} />}
      </WithCosts>
    </>
  )
}

type CostsProps = { costs: HouseholdCosts; outdated: boolean; period: BankPeriod; partner: Person | null }

const Costs = ({ costs, outdated, period, partner }: CostsProps) => {
  const { t } = useTranslation()
  const link = useBankingLink()
  const [highlighted, setHighlighted] = useState<string>()
  const before = useHouseholdCosts(period.before).data
  const days = useHouseholdSpendingDays(period.from, period.to)
  const daysBefore = useHouseholdSpendingDays(period.before.from, period.before.end).data
  const amounts = useHouseholdAmounts(costs.categories)
  const limits = useHouseholdMonthLimits(period) ?? []
  const facts = useFacts(costs, partner)

  return (
    <>
      <SpendingHero
        together
        period={period}
        firstYear={firstYearToChoose(period)}
        spent={totalOf(costs)}
        spentBefore={before && totalOf(before)}
        days={days.data}
        daysBefore={daysBefore}
        facts={facts}
        loading={<QueryState query={days}>{() => null}</QueryState>}
        outdated={outdated || days.isPlaceholderData}
        aside={<WhoPaid costs={costs} partner={partner} />}
      />
      <div className={`cells-flow transition-opacity ${outdated ? 'opacity-60' : ''}`}>
        <Panel title={t('banking.categories')}>
          {amounts.length > 0 ? (
            <CategoryRows
              amounts={amounts}
              atFirst={7}
              linkTo={(category) => link('/banking/transactions', { category })}
              highlighted={highlighted}
              onHighlight={setHighlighted}
            />
          ) : (
            <p className="text-muted-foreground">{t('household.nothingSpent')}</p>
          )}
        </Panel>
        {limits.length > 0 && <SharedBudget rows={limits} />}
        <Payments period={period} partner={partner} />
      </div>
    </>
  )
}

const useFacts = (costs: HouseholdCosts, partner: Person | null): FactCell[] | undefined => {
  const { t } = useTranslation()
  const format = useFormat()
  const difference = differenceOf(costs)
  const payers = costs.payers.filter(({ sharing }) => sharing)
  if (payers.length < 2) return undefined
  return [
    ...payers.map(({ owner, spent }) => ({ name: ownerName(t, owner, partner), value: format.money(spent) })),
    ...(difference === null
      ? []
      : [
          {
            name: t(difference < 0 ? 'household.paidMoreBy' : 'household.youPaidMoreBy', { name: partner?.displayName }),
            value: format.money(Math.abs(difference)),
          },
        ]),
  ]
}

/** Who paid how much of it, as a circle */
const WhoPaid = ({ costs, partner }: { costs: HouseholdCosts; partner: Person | null }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const total = totalOf(costs)
  const difference = differenceOf(costs)
  const sharing = (owner: string) => costs.payers.some((payer) => payer.owner === owner && payer.sharing)
  // An account they hold together is shared by both
  const onlyOne = !sharing('JOINT') && sharing('ME') !== sharing('PARTNER')
  const parts = costs.payers
    .filter((payer) => payer.sharing && Number(payer.spent) > 0)
    .map(({ owner, spent }) => {
      const name = ownerName(t, owner, partner)
      return { id: owner, name, shortName: name, value: Number(spent), colour: ownerColours[owner] }
    })

  return (
    <Panel title={t('household.whoPaid')} tour="whoPaid">
      {parts.length > 0 ? (
        <PartList parts={parts} total={total === null ? null : String(total)} />
      ) : (
        <p className="text-muted-foreground">{t('household.nothingSpent')}</p>
      )}
      {difference !== null && parts.length > 0 && (
        <p className="text-soft">
          {t(difference === 0 ? 'household.paidSame' : difference > 0 ? 'household.paidMore' : 'household.paidLess', {
            name: partner?.displayName,
            amount: format.money(Math.abs(difference)),
          })}
        </p>
      )}
      {onlyOne && (
        <p className="text-soft">{t(sharing('ME') ? 'household.theyDontShare' : 'household.youDontShare', { name: partner?.displayName })}</p>
      )}
    </Panel>
  )
}

const SharedBudget = ({ rows }: { rows: BudgetRow[] }) => {
  const { t } = useTranslation()
  const link = useBankingLink()
  return (
    <Panel title={t('household.sharedBudget')} action={<PanelLink to={link('/banking/budget')}>{t('tabs.budget')}</PanelLink>}>
      <LimitRows rows={inOrder(rows)} />
    </Panel>
  )
}

const paymentsShown = 6

const Payments = ({ period, partner }: { period: BankPeriod; partner: Person | null }) => {
  const { t } = useTranslation()
  const link = useBankingLink()
  const payments = useHouseholdPayments(period).data?.pages[0]?.payments ?? []
  if (payments.length === 0) return null
  return (
    <Panel
      title={t('household.paymentsOfBoth')}
      action={<PanelLink to={link('/banking/transactions')}>{t('banking.allOfThem')}</PanelLink>}
    >
      <ul className="divide-y">
        {payments.slice(0, paymentsShown).map((payment) => (
          <PaymentRow key={payment.id} payment={payment} partner={partner} />
        ))}
      </ul>
    </Panel>
  )
}
