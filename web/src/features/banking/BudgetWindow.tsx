import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useBankSummary, useCategories, type Category } from '@/api/banking'
import { useBudget, useHouseholdBudget, useSaveBudget, useSaveHouseholdBudget, type Budget, type HouseholdBudget } from '@/api/budget'
import { useHouseholdCosts } from '@/api/household'
import { AmountInput } from '@/components/AmountInput'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Field } from '@/components/Field'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Window } from '@/components/Window'
import { WindowActions } from '@/components/WindowActions'
import { useHouseholdView } from '@/lib/household'
import { categoryName, isForSpending } from '@/lib/categoryLook'
import { CategoryIcon } from '@/components/CategoryIcon'
import { addMonths, firstDay, lastDay, thisMonth, useBankPeriod } from '@/lib/bankPeriod'
import { useFormat } from '@/lib/format'
import { usuallyOf } from './usually'

/** Sets how long the budget lasts, when it starts and a limit for each category: the user's own, or the household's. */
export const BudgetWindow = () => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { search } = useLocation()
  const { isHousehold, partner } = useHouseholdView()
  const close = () => navigate({ pathname: '/banking/budget', search }, { replace: true, preventScrollReset: true })

  return (
    <Window
      title={t(isHousehold ? 'budget.titleTogether' : 'budget.title')}
      description={isHousehold ? t('budget.aboutTogether', { name: partner?.displayName }) : t('budget.about')}
      onClose={close}
    >
      {isHousehold ? <HouseholdForm onDone={close} /> : <OwnForm onDone={close} />}
    </Window>
  )
}

const OwnForm = ({ onDone }: { onDone: () => void }) => {
  const { t } = useTranslation()
  const budget = useBudget()
  const categories = useCategories()
  const save = useSaveBudget()
  const last = addMonths(thisMonth(), -1)
  const months = useBankSummary([], firstDay(addMonths(last, -5)), lastDay(last)).data
  const usually = (id: string) => (months ? usuallyOf(months.flows, id, (months.firstDate ?? '').slice(0, 7))?.amount : undefined)

  return (
    <QueryState query={budget}>
      {(loaded) => (
        <QueryState query={categories}>
          {(all) => (
            <Form
              budget={loaded}
              choices={all.filter(isForSpending).map((category) => ({
                key: category.id,
                code: category.code,
                name: categoryName(category, t),
                limit: loaded.limits.find(({ categoryId }) => categoryId === category.id)?.limit ?? '',
                usually: usually(category.id),
              }))}
              onCancel={onDone}
              isUnknown={loaded.limits.some(({ limit }) => limit === null)}
              pending={save.isPending}
              error={save.error}
              onSave={({ limits, ...period }) =>
                save.mutate(
                  {
                    ...period,
                    currency: loaded.currency,
                    limits: limits.map(({ key, amount }) => ({ categoryId: key, amount })),
                  },
                  { onSuccess: onDone },
                )
              }
            />
          )}
        </QueryState>
      )}
    </QueryState>
  )
}

const ownKey = (name: string) => `own:${name.trim().toLowerCase()}`

/**
 * Categories everyone has, the user's own, and the partner's own that have a limit or were paid for in the period. The
 * same name is one category, as on the household's costs.
 */
const useSharedCategories = (budget: HouseholdBudget | undefined, own: Category[]) => {
  const { t } = useTranslation()
  const { period } = useBankPeriod()
  const paid = useHouseholdCosts(period).data?.categories ?? []
  const found = new Map<string, { key: string; code: string | null; name: string }>()
  for (const { code, name } of [
    ...own.filter(isForSpending),
    ...(budget?.limits ?? []),
    ...paid.filter((each) => each.code === null && each.name !== null),
  ]) {
    const key = code ?? ownKey(name ?? '')
    if (!found.has(key)) found.set(key, { key, code, name: categoryName({ code, name: name ?? '' }, t) })
  }
  return [...found.values()]
}

const HouseholdForm = ({ onDone }: { onDone: () => void }) => {
  const budget = useHouseholdBudget()
  const categories = useCategories()
  const save = useSaveHouseholdBudget()
  const shared = useSharedCategories(budget.data, categories.data ?? [])

  return (
    <QueryState query={budget}>
      {(loaded) => (
        <QueryState query={categories}>
          {() => (
            <Form
              budget={loaded}
              choices={shared.map((category) => ({
                ...category,
                limit: loaded.limits.find(({ key }) => key === category.key)?.limit ?? '',
              }))}
              onCancel={onDone}
              pending={save.isPending}
              error={save.error}
              onSave={({ limits, ...period }) =>
                save.mutate(
                  {
                    ...period,
                    currency: loaded.currency,
                    limits: limits.map(({ code, name, amount }) => (code ? { code, amount } : { name, amount })),
                  },
                  { onSuccess: onDone },
                )
              }
            />
          )}
        </QueryState>
      )}
    </QueryState>
  )
}

type Choice = {
  key: string
  code: string | null
  name: string
  limit: string
  /** What a month usually costs, to choose a limit by */
  usually?: number
}
type Period = Budget['period']

type FormProps = {
  budget: Pick<Budget, 'period' | 'startDay' | 'currency'>
  choices: Choice[]
  /** Limits set in another currency without a rate, which saving would lose */
  isUnknown?: boolean
  pending: boolean
  error: Error | null
  onSave: (budget: { period: Period; startDay: number; limits: (Pick<Choice, 'key' | 'code' | 'name'> & { amount: number })[] }) => void
  onCancel: () => void
}

const Form = ({ budget, choices, isUnknown = false, pending, error, onSave, onCancel }: FormProps) => {
  const { t, i18n } = useTranslation()
  const format = useFormat()
  const [period, setPeriod] = useState(budget.period)
  const [startDay, setStartDay] = useState(budget.startDay)
  // Only what was typed, because categories can still be loading
  const [typed, setTyped] = useState<Record<string, string>>({})
  const limitOf = ({ key, limit }: Choice) => typed[key] ?? (limit === '' ? '' : String(Number(limit)))
  // 5 January 2026 is a Monday
  const weekday = (day: number) => new Intl.DateTimeFormat(i18n.language, { weekday: 'long' }).format(new Date(2026, 0, 4 + day))
  const days = Array.from({ length: period === 'WEEK' ? 7 : 31 }, (_, index) => index + 1)

  const total = choices.reduce((sum, choice) => sum + Number(limitOf(choice) || 0), 0)

  const save = (event: FormEvent) => {
    event.preventDefault()
    onSave({
      period,
      startDay,
      limits: choices.flatMap((choice) => {
        const limit = limitOf(choice)
        return limit === '' ? [] : [{ key: choice.key, code: choice.code, name: choice.name, amount: Number(limit) }]
      }),
    })
  }

  return (
    <form className="grid gap-5" onSubmit={save}>
      <div className="flex flex-wrap items-start gap-x-5 gap-y-3">
        <div className="grid gap-1.5">
          <span className="text-sm font-semibold" aria-hidden>
            {t('budget.every')}
          </span>
          <SegmentedControl
            label={t('budget.every')}
            options={[
              { value: 'MONTH', text: t('budget.month') },
              { value: 'WEEK', text: t('budget.week') },
            ]}
            value={period}
            onChange={(chosen) => {
              setPeriod(chosen)
              setStartDay(1)
            }}
          />
        </div>
        <Field label={t(period === 'WEEK' ? 'budget.startsOn' : 'budget.startsOnDay')}>
          {(ids) => (
            <NativeSelect {...ids} value={startDay} onChange={(event) => setStartDay(Number(event.target.value))}>
              {days.map((day) => (
                <NativeSelectOption key={day} value={day}>
                  {period === 'WEEK' ? weekday(day) : day}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          )}
        </Field>
      </div>
      {period === 'MONTH' && startDay > 28 && <p className="-mt-2 text-sm text-muted-foreground">{t('budget.shortMonths')}</p>}

      <fieldset>
        <legend className="mb-1 font-semibold">{t('budget.limits', { currency: budget.currency })}</legend>
        <p className="mb-2 text-sm text-muted-foreground">{t('budget.limitsHint')}</p>
        <ul className="grid divide-y">
          {choices.map((choice) => (
            <li key={choice.key}>
              <label className="flex min-h-14 items-center gap-3 py-1.5">
                <CategoryIcon code={choice.code} own={!choice.code} />
                <span className="grid min-w-0 flex-1 leading-snug">
                  <span className="font-medium break-words">{choice.name}</span>
                  {/* A week's limit isn't a month's */}
                  {period === 'MONTH' && Boolean(choice.usually) && (
                    <span className="text-sm text-muted-foreground">{t('budget.usually', { amount: format.money(choice.usually!, 0) })}</span>
                  )}
                </span>
                <AmountInput
                  className="w-32 shrink-0 text-right"
                  min={0}
                  placeholder={t('budget.noLimit')}
                  value={limitOf(choice)}
                  onChange={(value) => setTyped({ ...typed, [choice.key]: value })}
                />
              </label>
            </li>
          ))}
        </ul>
      </fieldset>
      <p className="flex items-center justify-between gap-4 border-t pt-3.5 text-lg">
        {t('budget.together')}
        <span className="font-semibold">{format.money(total, Number.isInteger(total) ? 0 : 2)}</span>
      </p>

      {isUnknown && (
        <p className="font-medium text-destructive" role="alert">
          {t('budget.noRates')}
        </p>
      )}
      <ErrorMessage error={error} />
      <WindowActions onCancel={onCancel}>
        <Button type="submit" disabled={pending || isUnknown}>
          {t(pending ? 'budget.saving' : 'budget.save')}
        </Button>
      </WindowActions>
    </form>
  )
}
