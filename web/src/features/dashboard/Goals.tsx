import { Plus } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { useGoals, type Goal } from '@/api/goals'
import { ButtonLink } from '@/components/ButtonLink'
import { InfoTip } from '@/components/InfoTip'
import { Panel } from '@/components/Panel'
import { useFormat } from '@/lib/format'
import { monthlyGrowth, monthsReached, neededMonthly, progressOf, reachedAround, type GoalProgress } from '@/lib/goals'
import { usualSpending } from '@/lib/howLong'
import { useMainCurrency } from '@/lib/mainCurrency'
import { today } from '@/lib/netWorth'
import { goalIcons, useGoalName } from './goal'
import { useMoney } from './useMoney'

/** What the user saves for and how far along each goal is. Without any, only a line that offers it. */
export const Goals = () => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const goals = useGoals().data
  if (!goals) return null

  const add = (
    <ButtonLink variant={goals.length ? 'ghost' : 'outline'} to={{ pathname: '/goals/new', search }} preventScrollReset>
      <Plus size={18} aria-hidden />
      {t('goals.add')}
    </ButtonLink>
  )
  if (goals.length === 0) {
    return (
      <section
        className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-card px-4 py-3.5 desktop:px-6"
        aria-label={t('goals.title')}
      >
        <p className="min-w-0 flex-1 basis-60 text-muted-foreground">{t('goals.offer')}</p>
        {add}
      </section>
    )
  }
  return (
    <Panel title={t('goals.title')} tour="goals" action={add}>
      <GoalList goals={goals} />
    </Panel>
  )
}

const GoalList = ({ goals }: { goals: Goal[] }) => {
  const { t } = useTranslation()
  const { money, days, isPending, error } = useMoney(goals)

  return (
    <>
      {error && <p className="text-muted-foreground">{t('goals.unreadable')}</p>}
      <ul className="grid gap-x-10 desktop:grid-cols-2 desktop:items-start">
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
  const currency = useMainCurrency()
  const name = useGoalName()(goal)
  const Icon = goalIcons[goal.kind]
  const { saved, target, share, reached } = progress

  return (
    <li className="grid content-start gap-2 border-b py-3 last:border-b-0" aria-label={name}>
      <Link
        className="-mx-2 flex min-h-11 items-center gap-3 rounded-lg px-2 hover:bg-accent"
        to={{ pathname: `/goals/${goal.id}`, search }}
        preventScrollReset
      >
        <span className="grid size-9 shrink-0 place-items-center rounded-lg bg-primary/20">
          <Icon size={18} aria-hidden />
        </span>
        <span className="grid min-w-0 flex-1">
          <span className="truncate font-semibold">{name}</span>{' '}
          <span className="text-sm text-muted-foreground tabular-nums">
            {t(goal.kind === 'MONTHLY_SAVINGS' ? 'goals.savedThisMonth' : 'goals.savedOf', {
              saved: format.money(saved, 0),
              target: format.money(target, 0),
              currency,
            })}
          </span>
        </span>{' '}
        <span className={`font-semibold tabular-nums ${reached ? 'text-profit' : ''}`}>
          {reached ? t('goals.reached') : share === null ? '–' : `${Math.floor(share * 100)}%`}
        </span>
      </Link>
      <span className="block h-1.5 overflow-hidden rounded-full bg-foreground/10" aria-hidden>
        <span
          className={`block h-full rounded-full ${reached ? 'bg-profit' : 'bg-primary'}`}
          style={{ width: `${(share ?? 0) * 100}%` }}
        />
      </span>
      <p className="text-sm text-muted-foreground">{children}</p>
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
    return (
      <>
        {around === 'never'
          ? t('goals.notCloser')
          : around === 'far'
            ? t('goals.farAway')
            : t('goals.around', { month: format.monthAndYear(around) })}
        <InfoTip name={t('goals.pace')}>{t('goals.paceHint', { amount: `${format.change(growth, 0)} ${currency}` })}</InfoTip>
      </>
    )
  }
  if (reached) return t('goals.done')
  if (!goal.dueOn) return t('goals.missing', { amount: money(target - saved) })
  if (goal.dueOn <= today()) return t('goals.late', { amount: money(target - saved), date: format.date(goal.dueOn) })
  return t('goals.needed', { amount: money(neededMonthly(goal, progress)!), date: format.date(goal.dueOn) })
}
