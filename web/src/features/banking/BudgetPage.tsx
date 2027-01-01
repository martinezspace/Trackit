import { SlidersHorizontal } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet } from 'react-router'
import { useBankSummary } from '@/api/banking'
import { useBudget, useHouseholdBudget } from '@/api/budget'
import { useHouseholdCosts } from '@/api/household'
import { ButtonLink } from '@/components/ButtonLink'
import { CategoryIcon } from '@/components/CategoryIcon'
import type { FactCell } from '@/components/FactCells'
import { Goals } from '@/components/Goals'
import { ListRow } from '@/components/ListRow'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { addMonths, firstDay, lastDay, thisMonth, useBankPeriod, firstYearToChoose } from '@/lib/bankPeriod'
import { daysLeft, inOrder, type BudgetRow } from '@/lib/budget'
import { useBudgetRows, useHouseholdRows } from '@/lib/budgetRows'
import { useFormat } from '@/lib/format'
import { useHouseholdView } from '@/lib/household'
import { today } from '@/lib/netWorth'
import { byCategory } from '@/lib/summary'
import { BankingTabs } from './BankingTabs'
import { useBankingLink } from './link'
import { useCategoryAmounts, useHouseholdAmounts, type CategoryAmount } from './categories'
import { LimitRows } from './LimitRows'
import { dayIn } from './limits'
import { PeriodChoice } from './PeriodChoice'
import { SavingsRate } from './SavingsRate'
import { usuallyOf, type Usually } from './usually'

/** The limits for a month or a week, what's spent of them, and what they don't cover. */
export const BudgetPage = () => {
  const { isHousehold } = useHouseholdView()
  return (
    <>
      {isHousehold ? <SharedBudget /> : <OwnBudget />}
      {/* The windows for changing the limits, and for goals */}
      <Outlet />
    </>
  )
}

const OwnBudget = () => {
  const { t } = useTranslation()
  const { period } = useBankPeriod({ onlyMonths: true })
  const budget = useBudget(dayIn(period))
  const rows = useBudgetRows(budget.data)
  const { from, to } = budget.data ?? {}
  const spent = useBankSummary([], from ?? period.from, to ?? period.to, budget.data !== undefined).data
  const amounts = useCategoryAmounts(spent ? byCategory(spent.flows, 'SPENDING') : [])
  // Enough months to know what's usual, and all of them are over
  const last = addMonths(thisMonth(), -1)
  const months = useBankSummary([], firstDay(addMonths(last, -5)), lastDay(last)).data
  const isMonthly = budget.data?.period === 'MONTH'

  return (
    <BudgetView
      budget={budget}
      rows={rows}
      firstYear={Number((spent?.firstDate ?? period.from).slice(0, 4))}
      unlimited={amounts
        .filter(({ key }) => key && !rows.some((row) => row.key === key))
        .map((each) => ({
          ...each,
          usually: isMonthly && months ? usuallyOf(months.flows, each.key, (months.firstDate ?? '').slice(0, 7)) : undefined,
        }))}
      about={t('budget.about')}
    >
      <div className="divide-y">
        <SavingsRate period={period} />
        <Goals />
      </div>
    </BudgetView>
  )
}

const SharedBudget = () => {
  const { t } = useTranslation()
  const { partner } = useHouseholdView()
  const { period } = useBankPeriod({ onlyMonths: true })
  const budget = useHouseholdBudget(dayIn(period))
  const rows = useHouseholdRows(budget.data)
  const costs = useHouseholdCosts({ from: budget.data?.from ?? period.from, to: budget.data?.to ?? period.to }).data
  const amounts = useHouseholdAmounts(costs?.categories ?? [])
  return (
    <BudgetView
      budget={budget}
      rows={rows}
      firstYear={firstYearToChoose(period)}
      unlimited={amounts.filter(({ code, own, key }) => (code || own) && !rows.some((row) => row.key === key))}
      about={t('budget.aboutTogether', { name: partner?.displayName })}
    />
  )
}

type Unlimited = CategoryAmount & { usually?: Usually }

type ViewProps = {
  budget: ReturnType<typeof useBudget> | ReturnType<typeof useHouseholdBudget>
  rows: BudgetRow[]
  /** Categories money went on that have no limit */
  unlimited: Unlimited[]
  firstYear: number
  about: string
  /** The other column */
  children?: ReactNode
}

const BudgetView = ({ budget, rows, unlimited, firstYear, about, children }: ViewProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const link = useBankingLink()
  const facts = useFacts(rows, budget.data?.to ?? null)
  const loaded = budget.data
  const isWeekly = loaded?.period === 'WEEK'
  const days = loaded?.from && loaded.to ? format.days(loaded.from, loaded.to) : undefined

  const limits = (
    <div className="divide-y">
      <Panel title={t('budget.limitsTitle')}>
        <QueryState query={budget as ReturnType<typeof useBudget>}>
          {() =>
            rows.length > 0 ? (
              <LimitRows rows={inOrder(rows)} />
            ) : (
              <div className="grid justify-items-start gap-3">
                <p className="max-w-[56ch] text-soft">{about}</p>
                <ButtonLink to={link('/banking/budget/edit')} preventScrollReset>
                  {t('budget.set')}
                </ButtonLink>
              </div>
            )
          }
        </QueryState>
      </Panel>
      {rows.length > 0 && unlimited.length > 0 && <WithoutLimit categories={unlimited} />}
    </div>
  )

  return (
    <Page
      title={t('tabs.budget')}
      subtitle={loaded?.period === 'MONTH' && loaded.startDay === 1 ? t('budget.wholeMonth') : days}
      tabs={<BankingTabs />}
      facts={rows.length > 0 ? facts : undefined}
      actions={
        <>
          {/* Weeks are only shown while they last */}
          {!isWeekly && <PeriodChoice firstYear={firstYear} onlyMonths />}
          {rows.length > 0 && (
            <ButtonLink variant="outline" to={link('/banking/budget/edit')} preventScrollReset>
              <SlidersHorizontal aria-hidden />
              {t('budget.changeLimits')}
            </ButtonLink>
          )}
        </>
      }
    >
      <div className={`${children ? 'cells beside:grid-cols-2' : 'border-b'} transition-opacity ${budget.isPlaceholderData ? 'opacity-60' : ''}`}>
        {limits}
        {children}
      </div>
    </Page>
  )
}

/** All limits together, and how long they still have to last */
const useFacts = (rows: BudgetRow[], to: string | null): FactCell[] => {
  const { t } = useTranslation()
  const format = useFormat()
  const add = (amounts: (number | null)[]) => amounts.reduce((sum, amount) => (sum === null || amount === null ? null : sum + amount), 0)
  const limit = add(rows.map((row) => row.limit))
  const spent = add(rows.map((row) => row.spent))
  const left = limit === null || spent === null ? null : limit - spent
  const days = to === null ? 0 : daysLeft(to, today())
  return [
    { name: t('budget.limitsTitle'), value: format.money(limit) },
    { name: t('budget.used'), value: format.money(spent) },
    { name: t('budget.leftTitle'), value: format.money(left), tone: left === null || left === 0 ? '' : left > 0 ? 'text-profit' : 'text-loss' },
    ...(days > 0 ? [{ name: t('budget.daysLeftTitle'), value: days }] : []),
  ]
}

const WithoutLimit = ({ categories }: { categories: Unlimited[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const link = useBankingLink()
  return (
    <Panel title={t('budget.without')}>
      <ul className="divide-y">
        {categories.map(({ key, code, name, own, amount, usually }) => (
          <ListRow
            key={key}
            icon={<CategoryIcon code={code} own={own} />}
            name={name}
            detail={
              usually &&
              (usually.same ? t('budget.alwaysSame') : t('budget.usually', { amount: format.money(usually.amount, 0) }))
            }
            value={format.money(amount)}
            action={
              <Link
                className="-my-1 inline-flex min-h-11 items-center px-1 font-semibold text-primary hover:underline"
                to={link('/banking/budget/edit')}
                aria-label={t('budget.setFor', { name })}
                preventScrollReset
              >
                {t('budget.setIt')}
              </Link>
            }
          />
        ))}
      </ul>
    </Panel>
  )
}
