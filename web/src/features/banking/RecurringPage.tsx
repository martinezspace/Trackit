import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Navigate } from 'react-router'
import { useAnswerRecurring, useCategories, useRecurringPayments, type RecurringPayment, type RecurringPayments } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { CategoryIcon } from '@/components/CategoryIcon'
import { ComingRow } from '@/components/ComingUp'
import { ErrorMessage } from '@/components/ErrorMessage'
import { ListRow } from '@/components/ListRow'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { lastDay, thisMonth } from '@/lib/bankPeriod'
import { categoryName } from '@/lib/categoryLook'
import { toNumber, useFormat } from '@/lib/format'
import { useHouseholdView, withHousehold } from '@/lib/household'
import { comingUntil, costOf, timesAYear } from '@/lib/leftThisMonth'
import { useMainCurrency } from '@/lib/mainCurrency'
import { today } from '@/lib/netWorth'
import { inDays } from '@/lib/period'
import { useMonthNames } from '@/lib/useMonthNames'
import { BankingTabs } from './BankingTabs'
import { useBankingLink } from './link'

const kinds = ['ALL', 'SUBSCRIPTIONS', 'BILLS'] as const
type Kind = (typeof kinds)[number]

const isOfKind = ({ categoryCode }: RecurringPayment, kind: Kind) =>
  kind === 'ALL' || (categoryCode === 'SUBSCRIPTIONS') === (kind === 'SUBSCRIPTIONS')

const comingShown = 6

/** Payments that come back every week, month, quarter or year, found in the transactions. */
export const RecurringPage = () => {
  const { t } = useTranslation()
  const { isHousehold } = useHouseholdView()
  const recurring = useRecurringPayments()
  const facts = useFacts(recurring.data)
  // Which bills are whose isn't shared
  if (isHousehold) return <Navigate to={withHousehold('/banking', true)} replace />

  return (
    <Page title={t('banking.recurring.title')} subtitle={t('banking.recurring.about')} tabs={<BankingTabs />} facts={facts}>
      <QueryState query={recurring}>{(found) => <Everything found={found} />}</QueryState>
    </Page>
  )
}

const useFacts = (found: RecurringPayments | undefined) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { inMonth } = useMonthNames()
  if (!found?.payments.some(({ active }) => active)) return undefined
  const year = toNumber(found.perYear)
  const month = thisMonth()
  const still = comingUntil(found.payments, lastDay(month))
    .map(costOf)
    .reduce<number | null>((sum, cost) => (sum === null || cost === null ? null : sum + cost), 0)
  return [
    { name: t('banking.recurring.aYear'), hint: t('banking.recurring.perYearHint'), value: format.money(year) },
    { name: t('banking.recurring.aMonth'), value: format.money(year === null ? null : year / 12) },
    { name: t('banking.recurring.still', { inMonth: inMonth(month) }), value: format.money(still) },
  ]
}

const Everything = ({ found }: { found: RecurringPayments }) => {
  const { t } = useTranslation()
  const [kind, setKind] = useState<Kind>('ALL')
  const answer = useAnswerRecurring()
  const paid = found.payments.filter(({ active }) => active)
  const ended = found.payments.filter(({ active }) => !active)
  // Only a dearer one is worth a second look
  const dearer = paid.filter(({ before, amount }) => before !== null && Number(amount) > Number(before))
  const hasBoth = paid.some((each) => isOfKind(each, 'SUBSCRIPTIONS')) && paid.some((each) => isOfKind(each, 'BILLS'))
  const next = comingUntil(paid, inDays(31)).slice(0, comingShown)
  const say = ({ payee, currency }: { payee: string; currency: string }, isRecurring: boolean) =>
    answer.mutate({ payee, currency, recurring: isRecurring })

  if (paid.length + ended.length + found.hidden.length === 0) {
    return <p className="border-b px-4 py-6 text-soft desktop:px-7">{t('banking.recurring.none')}</p>
  }
  return (
    <div className="cells beside:grid-cols-[17fr_10fr]">
      <section className="px-4 pt-3 pb-5 desktop:px-7 desktop:pt-4">
        {hasBoth && (
          <SegmentedControl
            label={t('banking.show')}
            options={kinds.map((each) => ({
              value: each,
              text: t(`banking.recurring.kinds.${each}`),
              ...(each === 'ALL' ? { count: paid.length } : {}),
            }))}
            value={kind}
            onChange={setKind}
          />
        )}
        {paid.length > 0 ? (
          <PaidTable payments={paid.filter((each) => isOfKind(each, kind))} pending={answer.isPending} onHide={(each) => say(each, false)} />
        ) : (
          <p className="py-4 text-soft">{t('banking.recurring.nonePaid')}</p>
        )}
        <ErrorMessage error={answer.error} />
      </section>
      <div className="divide-y">
        {next.length > 0 && (
          <Panel title={t('coming.title')} tour="recurring">
            <ul className="divide-y">
              {next.map((payment) => (
                <ComingRow key={payment.transactionId + payment.nextDate} payment={payment} />
              ))}
            </ul>
          </Panel>
        )}
        {dearer.map((payment) => (
          <Dearer key={payment.transactionId} payment={payment} pending={answer.isPending} onHide={() => say(payment, false)} />
        ))}
        {ended.length > 0 && <Ended payments={ended} />}
        {found.hidden.length > 0 && (
          <Panel title={t('banking.recurring.hidden')}>
            <ul className="divide-y">
              {found.hidden.map((each) => (
                <ListRow
                  key={each.payee + each.currency}
                  name={each.payee}
                  action={
                    <Button variant="plain" className="-mr-3" disabled={answer.isPending} onClick={() => say(each, true)}>
                      {t('banking.recurring.showAgain')}
                    </Button>
                  }
                />
              ))}
            </ul>
          </Panel>
        )}
      </div>
    </div>
  )
}

/** The amount each time, in the payment's own currency, and what it was before */
const useAmounts = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const main = useMainCurrency()
  return ({ amount, currency, varies, before }: RecurringPayment) => ({
    each: [`${varies ? '~' : ''}${format.money(amount)}`, currency !== main && currency].filter(Boolean).join(' '),
    before: before === null ? undefined : t('banking.recurring.was', { amount: format.money(before) }),
    isDearer: before !== null && Number(amount) > Number(before),
  })
}

type TableProps = { payments: RecurringPayment[]; pending: boolean; onHide: (payment: RecurringPayment) => void }

const PaidTable = ({ payments, pending, onHide }: TableProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const link = useBankingLink()
  const amounts = useAmounts()
  const categories = useCategories().data ?? []
  const [opened, setOpened] = useState<string>()
  // One expected by now hasn't come yet
  const nextText = (day: string) => (day < today() ? t('banking.recurring.expected', { date: format.dayAndMonth(day) }) : format.dayAndMonth(day))

  return (
    <div className="@container">
      <table className="w-full border-separate border-spacing-0">
        <thead className="text-sm text-muted-foreground [&_th]:border-b [&_th]:font-normal">
          <tr className="h-10">
            <th className="text-left" scope="col">
              {t('banking.recurring.paidTo')}
            </th>
            <th className="w-32 text-left @max-[40rem]:hidden" scope="col">
              {t('banking.category')}
            </th>
            <th className="w-24 text-left @max-[27rem]:hidden" scope="col">
              {t('banking.recurring.nextTime')}
            </th>
            <th className="w-28 text-right" scope="col">
              {t('banking.recurring.eachTime')}
            </th>
            <th className="w-28 text-right @max-[32rem]:hidden" scope="col">
              {t('banking.recurring.aYear')}
            </th>
          </tr>
        </thead>
        <tbody>
          {payments.map((payment) => {
            const { payee, transactionId, categoryId, categoryCode, period, nextDate, perYear } = payment
            const { each, before, isDearer } = amounts(payment)
            const category = categories.find(({ id }) => id === categoryId)
            const open = opened === transactionId
            const every = period === 'MONTH' ? undefined : t(`banking.recurring.every.${period}`)
            const changed = before && <span className={isDearer ? 'text-loss' : 'text-profit'}>{before}</span>
            return (
              <tr key={transactionId} className="group/row relative">
                <td className="border-b">
                  <button
                    type="button"
                    className="flex min-h-13 w-full items-center gap-3 rounded-lg py-1.5 text-left after:absolute after:inset-y-0 after:-inset-x-2.5 after:rounded-lg after:transition-colors group-hover/row:after:bg-accent/60"
                    aria-expanded={open}
                    onClick={() => setOpened(open ? undefined : transactionId)}
                  >
                    <CategoryIcon code={categoryCode} own={Boolean(categoryId && !categoryCode)} />
                    <span className="grid min-w-0 leading-snug">
                      <span className="font-medium break-words">{payee}</span>
                      {every && <span className="text-sm text-muted-foreground">{every}</span>}
                      <span className="text-sm text-muted-foreground @[27rem]:hidden">
                        {nextDate < today() ? nextText(nextDate) : t('banking.recurring.next', { date: nextText(nextDate) })}
                        {changed && ', '}
                        {changed}
                      </span>
                    </span>
                  </button>
                  {open && (
                    <span className="relative z-1 -ml-1 flex flex-wrap gap-1 pb-2 pl-9">
                      <ButtonLink variant="plain" className="px-1.5" to={link('/banking/transactions', { find: payee })}>
                        {t('banking.recurring.seePayments')}
                      </ButtonLink>
                      <Button variant="ghost" className="px-2.5 text-soft" disabled={pending} onClick={() => onHide(payment)}>
                        {t('banking.recurring.hide')}
                      </Button>
                    </span>
                  )}
                </td>
                <td className="border-b align-top leading-13 text-muted-foreground @max-[40rem]:hidden">
                  <span className="block truncate">{categoryId ? categoryName(category, t) : t('categories.none')}</span>
                </td>
                <td className="border-b align-top leading-13 whitespace-nowrap @max-[27rem]:hidden">{nextText(nextDate)}</td>
                <td className="border-b text-right align-top whitespace-nowrap">
                  <span className="grid min-h-13 content-center leading-snug">
                    <span className="font-semibold">{each}</span>
                    {changed && <span className="text-sm @max-[27rem]:hidden">{changed}</span>}
                  </span>
                </td>
                <td className="border-b text-right align-top leading-13 font-semibold whitespace-nowrap @max-[32rem]:hidden">{format.money(perYear)}</td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

/** What a higher price comes to in a year */
const Dearer = ({ payment, pending, onHide }: { payment: RecurringPayment; pending: boolean; onHide: () => void }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const link = useBankingLink()
  const main = useMainCurrency()
  const { payee, amount, before, changedOn, currency, period } = payment
  const more = Number(amount) - Number(before)
  const inCurrency = (value: number) => [format.money(value), currency !== main && currency].filter(Boolean).join(' ')
  return (
    <Panel title={payee}>
      <p className="text-soft">
        {t('banking.recurring.wentUp', { amount: inCurrency(more), date: format.day(changedOn!), more: inCurrency(more * timesAYear[period]) })}
      </p>
      <div className="flex flex-wrap gap-2">
        <Button variant="outline" disabled={pending} onClick={onHide}>
          {t('banking.recurring.hide')}
        </Button>
        <ButtonLink variant="plain" to={link('/banking/transactions', { find: payee })}>
          {t('banking.recurring.seePayments')}
        </ButtonLink>
      </div>
    </Panel>
  )
}

const Ended = ({ payments }: { payments: RecurringPayment[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const link = useBankingLink()
  const amounts = useAmounts()
  return (
    <Panel title={t('banking.recurring.ended')}>
      <ul className="divide-y">
        {payments.map((payment) => (
          <ListRow
            key={payment.transactionId}
            icon={<CategoryIcon code={payment.categoryCode} own={Boolean(payment.categoryId && !payment.categoryCode)} />}
            name={payment.payee}
            detail={t('banking.recurring.last', { date: format.day(payment.lastDate) })}
            value={amounts(payment).each}
            to={link('/banking/transactions', { find: payment.payee })}
          />
        ))}
      </ul>
    </Panel>
  )
}
