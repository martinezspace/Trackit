import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Outlet, useNavigate } from 'react-router'
import { useBankAccounts, useBankSummary, useBankTransactions, useSpendingDays, type BankAccount } from '@/api/banking'
import { ButtonLink } from '@/components/ButtonLink'
import { ComingUp } from '@/components/ComingUp'
import type { FactCell } from '@/components/FactCells'
import { AsideRoom, Hero } from '@/components/Hero'
import { LeftThisMonth } from '@/components/LeftThisMonth'
import { Confirmation, Page, PageTitle } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { PanelLink } from '@/components/PanelLink'
import { QueryState } from '@/components/QueryState'
import { SegmentedControl } from '@/components/SegmentedControl'
import { openInOrder } from '@/lib/bankAccounts'
import { useBankPeriod, type BankPeriod } from '@/lib/bankPeriod'
import { useChosenAccounts } from '@/lib/choices'
import { useFormat } from '@/lib/format'
import { useHouseholdView } from '@/lib/household'
import { today } from '@/lib/netWorth'
import { byCategory, totalsOf, type Totals } from '@/lib/summary'
import { useSettled } from '@/lib/useSettled'
import { BankingTabs } from './BankingTabs'
import { useBankingLink } from './link'
import { useCategoryAmounts } from './categories'
import { CategoryCircle } from './CategoryCircle'
import { CategoryRows } from './CategoryRows'
import { HouseholdBanking } from './HouseholdBanking'
import { useMonthLimits } from './limits'
import { PeriodChoice } from './PeriodChoice'
import { SpendingHero } from './SpendingHero'
import { Balance, ThisAccount } from './ThisAccount'
import { TransactionRow } from './TransactionRow'

/** A month or a year of the chosen bank accounts, or what the user and their partner spent together. */
export const BankingPage = () => {
  const { t } = useTranslation()
  const accounts = useBankAccounts()
  const { isHousehold } = useHouseholdView()

  return (
    <>
      {/* The same ones from the start, so that one can be pressed while the rest loads */}
      {!isHousehold && accounts.data?.length !== 0 && (
        <>
          <PageTitle>{t('nav.banking')}</PageTitle>
          <BankingTabs />
        </>
      )}
      {isHousehold ? (
        <HouseholdBanking />
      ) : accounts.data?.length ? (
        <Overview accounts={accounts.data} />
      ) : accounts.data ? (
        <NoBankAccounts />
      ) : (
        <Hero
          title={t('nav.banking')}
          period={<PeriodChoice firstYear={Number(today().slice(0, 4))} />}
          chart={
            <div className="grid h-52 place-items-center px-4 desktop:h-70">
              <QueryState query={accounts}>{() => null}</QueryState>
            </div>
          }
          aside={<AsideRoom />}
          loading
        />
      )}
      {/* The windows for connecting a bank, importing a statement, sorting and editing an account */}
      <Outlet />
    </>
  )
}

const NoBankAccounts = () => {
  const { t } = useTranslation()
  return (
    <Page title={t('nav.banking')} subtitle={t('banking.emptyText')}>
      <section className="grid justify-items-start gap-3 border-b px-4 py-6 desktop:px-7" data-tour="addBank">
        <h2 className="text-lg font-semibold">{t('banking.emptyTitle')}</h2>
        <p className="max-w-[60ch] text-soft">{t('banking.empty')}</p>
        <div className="mt-1 flex flex-wrap gap-2.5">
          <ButtonLink to="/banking/connect">{t('banking.connect')}</ButtonLink>
          <ButtonLink variant="outline" to="/banking/import">
            {t('banking.import')}
          </ButtonLink>
        </div>
      </section>
    </Page>
  )
}

/** Pointing at a category in the circle or the list highlights it in the other. */
const Overview = ({ accounts }: { accounts: BankAccount[] }) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const link = useBankingLink()
  const { period } = useBankPeriod()
  const open = openInOrder(accounts)
  const wanted = useChosenAccounts(open.map(({ id }) => id))
  // No accounts means all of them, closed ones too, because their past still counts
  const accountIds = wanted.all ? [] : wanted.chosen
  const [shown, setShown] = useState<'SPENDING' | 'INCOME'>('SPENDING')
  const [highlighted, setHighlighted] = useState<string>()

  const summary = useBankSummary(accountIds, period.from, period.to)
  const { chosen, all } = useSettled({ chosen: wanted.chosen, all: wanted.all }, !summary.isPlaceholderData)
  const only = chosen.length === 1 ? open.find(({ id }) => id === chosen[0]) : undefined
  const flows = summary.data?.flows
  const firstDate = summary.data?.firstDate ?? null
  // Nothing to compare with before the first transaction
  const comparable = summary.data !== undefined && (!firstDate || firstDate <= period.before.to)
  const before = useBankSummary(accountIds, period.before.from, period.before.to, comparable).data
  const days = useSpendingDays(accountIds, period.from, period.to)
  const daysBefore = useSpendingDays(accountIds, period.before.from, period.before.end, comparable)
  const totals = flows && totalsOf(flows)
  const amounts = useCategoryAmounts(flows ? byCategory(flows, shown) : [])
  const limits = useMonthLimits(period)
  const facts = useFacts(totals)
  const transactionsOf = (category: string) =>
    category ? link('/banking/transactions', { category }) : link('/banking/sort')
  const isNow = period.to >= today()

  return (
    <>
      <Confirmation />
      <SpendingHero
        period={period}
        firstYear={Number((firstDate ?? period.from).slice(0, 4))}
        spent={totals?.spent}
        spentBefore={comparable && before ? totalsOf(before.flows).spent : undefined}
        days={days.data}
        daysBefore={comparable ? daysBefore.data : undefined}
        facts={facts}
        loading={summary.isError ? <QueryState query={summary}>{() => null}</QueryState> : <QueryState query={days}>{() => null}</QueryState>}
        outdated={summary.isPlaceholderData || days.isPlaceholderData}
        tour="spending"
        aside={
          !flows ? (
            <AsideRoom />
          ) : (
            <>
              <Panel
                title={t(shown === 'SPENDING' ? 'banking.whereItWent' : 'banking.whereItCameFrom')}
                action={
                  <SegmentedControl
                    label={t('banking.show')}
                    options={[
                      { value: 'SPENDING', text: t('banking.spending') },
                      { value: 'INCOME', text: t('banking.income') },
                    ]}
                    value={shown}
                    onChange={setShown}
                  />
                }
              >
                {amounts.some(({ amount }) => amount !== null && amount > 0) ? (
                  <CategoryCircle
                    amounts={amounts}
                    highlighted={highlighted}
                    onHighlight={setHighlighted}
                    onSelect={(key) => navigate(transactionsOf(key))}
                  />
                ) : (
                  <Nothing shown={shown} />
                )}
              </Panel>
              {only && <ThisAccount key={only.id} account={only} />}
            </>
          )
        }
      />
      {open.length === 0 && <p className="border-b px-4 py-4 text-soft desktop:px-7">{t('banking.allClosed')}</p>}
      {flows && (
        <div className={`cells-flow transition-opacity ${summary.isPlaceholderData ? 'opacity-60' : ''}`}>
          {/* The circle's panel says when there's nothing */}
          {amounts.length > 0 && (
            <Panel
              title={t('banking.categories')}
              action={shown === 'SPENDING' && all && <PanelLink to={link('/banking/budget')}>{t('tabs.budget')}</PanelLink>}
            >
              <CategoryRows
                amounts={amounts}
                // Limits count every account
                limits={shown === 'SPENDING' && all ? limits : undefined}
                atFirst={7}
                linkTo={transactionsOf}
                income={shown === 'INCOME'}
                highlighted={highlighted}
                onHighlight={setHighlighted}
              />
            </Panel>
          )}
          <Latest accountIds={accountIds} period={period} />
          {only ? (
            <Balance key={only.id} account={only} />
          ) : (
            all && isNow && <WhatsNext />
          )}
        </div>
      )}
    </>
  )
}

/** What will be paid and what stays of this month's income. It's about all accounts. */
const WhatsNext = () => (
  <div className="divide-y empty:hidden max-desktop:order-1">
    <ComingUp />
    <LeftThisMonth />
  </div>
)

const Nothing = ({ shown }: { shown: 'SPENDING' | 'INCOME' }) => {
  const { t } = useTranslation()
  return <p className="text-muted-foreground">{t(shown === 'SPENDING' ? 'banking.noSpending' : 'banking.noIncome')}</p>
}

const useFacts = (totals: Totals | undefined): FactCell[] | undefined => {
  const { t } = useTranslation()
  const format = useFormat()
  if (!totals) return undefined
  const { income, saved, rate, invested } = totals
  return [
    { name: t('banking.income'), value: format.money(income) },
    {
      name: t('banking.saved'),
      hint: t('banking.savedHint'),
      value: format.money(saved),
      tone: saved === null || saved === 0 ? '' : saved > 0 ? 'text-profit' : 'text-loss',
      note: rate !== null && t('banking.savingsRateOf', { rate: format.share(rate) }),
    },
    { name: t('banking.invested'), hint: t('banking.investedNote'), value: format.money(invested) },
  ]
}

const latestShown = 6

/** The period's newest transactions */
const Latest = ({ accountIds, period }: { accountIds: string[]; period: BankPeriod }) => {
  const { t } = useTranslation()
  const link = useBankingLink()
  const page = useBankTransactions({ accountIds, from: period.from, to: period.to }, latestShown).data?.pages[0]
  return (
    <Panel
      className="max-desktop:order-2"
      title={t('banking.latest')}
      action={page && page.content.length > 0 && <PanelLink to={link('/banking/transactions')}>{t('banking.allOfThem')}</PanelLink>}
    >
      {!page ? (
        <div className="h-80" />
      ) : page.content.length > 0 ? (
        <ul className="divide-y">
          {page.content.map((transaction) => (
            <TransactionRow key={transaction.id} transaction={transaction} to={link(`/banking/transactions/${transaction.id}`)} />
          ))}
        </ul>
      ) : (
        <p className="text-muted-foreground">{t('banking.noTransactionsInPeriod')}</p>
      )}
    </Panel>
  )
}
