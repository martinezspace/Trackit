import { Plus } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { useGoals, type Goal } from '@/api/goals'
import { Bar } from '@/components/Bar'
import { Panel } from '@/components/Panel'
import { useFormat } from '@/lib/format'
import { monthlyGrowth, monthsReached, neededMonthly, progressOf, reachedAround, type GoalProgress } from '@/lib/goals'
import { usualSpending } from '@/lib/howLong'
import { useMainCurrency } from '@/lib/mainCurrency'
import { today } from '@/lib/netWorth'
import { useGoalName } from '@/lib/goalLook'
import { useMoney } from '@/lib/useMoney'

// Goals are a part of the budget, also when Home shows them
const page = '/banking/budget/goals'

/** What the user saves for and how far along each goal is. Without any, only a line that offers it. */
export const Goals = () => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const goals = useGoals().data
  if (!goals) return null

  return (
    <Panel
      title={t('goals.title')}
      tour="goals"
      action={
        <Link
          className="-my-1.5 inline-flex min-h-11 items-center gap-1 font-semibold text-primary hover:underline desktop:min-h-9"
          to={{ pathname: `${page}/new`, search }}
          aria-label={t('goals.add')}
          preventScrollReset
        >
          <Plus size={17} aria-hidden />
          {t('goals.addOne')}
        </Link>
      }
    >
      {goals.length > 0 ? <GoalList goals={goals} /> : <p className="text-soft">{t('goals.offer')}</p>}
    </Panel>
  )
}

const GoalList = ({ goals }: { goals: Goal[] }) => {
  const { t } = useTranslation()
  const { money, days, isPending, error } = useMoney(goals)

  return (
    <>
      {error && <p className="text-muted-foreground">{t('goals.unreadable')}</p>}
      <ul className="divide-y">
        {goals.map((goal) => {
          const progress = progressOf(goal, money)
          return (
            <GoalRow key={goal.id} goal={goal} progress={progress}>
              {isPending ? t('loading') : error ? '–' : <About goal={goal} progress={progress} summary={money.summary} days={days} />}
            </GoalRow>
          )
        })}
      </ul>
    </>
  )
}

type RowProps = { goal: Goal; progress: GoalProgress; children: ReactNode }

const GoalRow = ({ goal, progress, children }: RowProps) => {
  const format = useFormat()
  const { t } = useTranslation()
  const { search } = useLocation()
  const name = useGoalName()(goal)
  const { saved, target, share, reached } = progress

  return (
    <li aria-label={name}>
      <Link
        className="-mx-2.5 flex min-h-15 items-center gap-4 rounded-lg px-2.5 py-2.5 transition-colors hover:bg-accent"
        to={{ pathname: `${page}/${goal.id}`, search }}
        preventScrollReset
      >
        <span className="grid min-w-0 flex-1 gap-1.5">
          <span className="truncate leading-tight font-medium">{name}</span>{' '}
          <Bar share={share} colour={reached ? 'var(--profit)' : undefined} />
          <span className="text-sm leading-snug text-muted-foreground">
            {t(goal.kind === 'MONTHLY_SAVINGS' ? 'goals.savedThisMonth' : 'goals.savedOf', {
              saved: format.money(saved, 0),
              target: format.money(target, 0),
            })}
            {'. '}
            {children}
          </span>
        </span>{' '}
        <span className={`min-w-11 shrink-0 text-right font-semibold ${reached ? 'text-profit' : ''}`}>
          {reached ? t('goals.reached') : share === null ? '–' : `${Math.floor(share * 100)}%`}
        </span>
      </Link>
    </li>
  )
}

type AboutProps = {
  goal: Goal
  progress: GoalProgress
  summary: ReturnType<typeof useMoney>['money']['summary']
  days: ReturnType<typeof useMoney>['days']
}

/** What it takes to get there, or why that isn't known */
const About = ({ goal, progress, summary, days }: AboutProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const currency = useMainCurrency()
  const { saved, target, reached, accountGone } = progress
  const money = (amount: number) => `${format.money(amount, 0)} ${currency}`

  if (accountGone) return t('goals.accountGone')
  if (goal.kind === 'EMERGENCY_FUND') {
    const usual = summary && usualSpending(summary)
    if (!usual) return t('goals.needsHistory')
    if (saved === null) return t('goals.unknown')
    const lasts = Math.floor((Math.max(0, saved) / usual.monthly) * 10) / 10
    return t('goals.fundAbout', { monthly: money(usual.monthly), count: lasts, months: format.decimal(lasts) })
  }
  if (goal.kind === 'MONTHLY_SAVINGS') {
    const { reached: enough, of } = summary && target !== null ? monthsReached(target, summary) : { reached: 0, of: 0 }
    return of === 0 ? t('goals.firstMonth') : t('goals.monthsReached', { reached: enough, count: of })
  }
  if (saved === null || target === null) return t('goals.unknown')
  if (goal.kind === 'NET_WORTH') {
    if (reached) return t('goals.done')
    const growth = monthlyGrowth(days)
    if (growth === null) return t('goals.tooShort')
    const around = reachedAround(target - saved, growth)
    if (around === 'never') return t('goals.notCloser')
    return around === 'far' ? t('goals.farAway') : t('goals.around', { month: format.monthAndYear(around) })
  }
  if (reached) return t('goals.done')
  if (!goal.dueOn) return t('goals.missing', { amount: money(target - saved) })
  if (goal.dueOn <= today()) return t('goals.late', { amount: money(target - saved), date: format.date(goal.dueOn) })
  return t('goals.needed', { amount: money(neededMonthly(goal, progress)!), date: format.date(goal.dueOn) })
}
