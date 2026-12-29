import { Plus, Upload } from 'lucide-react'
import { lazy, Suspense, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useLocation, useNavigate } from 'react-router'
import { useAccounts, useEveryAccount, type Account } from '@/api/accounts'
import { usePortfolio, type Portfolio } from '@/api/portfolio'
import { ButtonLink } from '@/components/ButtonLink'
import { HouseholdMoney } from '@/components/HouseholdMoney'
import { InfoTip } from '@/components/InfoTip'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { PeriodPicker } from '@/components/PeriodPicker'
import { SegmentedControl } from '@/components/SegmentedControl'
import { QueryState } from '@/components/QueryState'
import { ViewSwitch } from '@/components/ViewSwitch'
import { instrumentPage, useChosenAccounts, useKind, usePeriod, withKind } from '@/lib/choices'
import { holdsBonds } from '@/lib/bonds'
import { toneOf, useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { usePeriodName } from '@/lib/usePeriodName'
import { HoldingsTable } from './HoldingsTable'
import { Notices } from './Notices'
import { accountParts, combinedContents, holdingParts } from './parts'
import { yearlyLimit } from '@/lib/accountTypes'
import {
  perYearOf,
  putInReturnOf,
  timeWeightedOf,
  useDividendsInReturns,
  useReturnOf,
  useReturnText,
  useTimeWeightedReturns,
} from '@/lib/returns'
import { accountRows, type AccountRow, type Sorting } from './rows'
import { SplitCircle } from '@/components/SplitCircle'
import { useHouseholdView } from '@/lib/household'
import { useMainCurrency } from '@/lib/mainCurrency'

// The chart library is bigger than the rest of the page, so the numbers don't wait for it
const ValueChart = lazy(() => import('@/components/ValueChart').then(({ ValueChart }) => ({ default: ValueChart })))

export const InvestmentsPage = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const { isHousehold } = useHouseholdView()

  return (
    <>
      {isHousehold ? (
        <HouseholdMoney show="investments" />
      ) : accounts.data?.length ? (
        <Investments accounts={accounts.data} />
      ) : (
        <Page title={t('nav.investments')}>
          <ViewSwitch />
          <QueryState query={accounts}>{() => <NoAccounts />}</QueryState>
        </Page>
      )}
      {/* The windows for adding an account and importing a file */}
      <Outlet />
    </>
  )
}

const Investments = ({ accounts }: { accounts: Account[] }) => {
  const { t } = useTranslation()
  const { period } = usePeriod()
  const { chosen, all } = useChosenAccounts(accounts.map(({ id }) => id))
  const kind = useKind()
  const portfolio = usePortfolio(all ? [] : chosen, datesOf(period), kind)
  const currency = useMainCurrency()

  const onlyAccount = chosen.length === 1 ? accounts.find(({ id }) => id === chosen[0]) : undefined
  const addsBonds = onlyAccount !== undefined && holdsBonds(onlyAccount)

  const names = [
    ...(kind ? [t(`holdingKinds.${kind}`)] : []),
    ...(all ? [] : accounts.filter(({ id }) => chosen.includes(id)).map(({ displayName }) => displayName)),
  ]

  const header = (
    <>
      <ViewSwitch className="px-4 pb-4 desktop:px-9" />
      <div className="relative grid grid-cols-1 items-start gap-3 px-4 desktop:grid-cols-[1fr_auto_auto] desktop:px-9">
        <div className="min-w-0">
          <h1 className="pr-32 text-foreground/75 desktop:pr-0">{[t('nav.investments'), ...names, currency].join(', ')}</h1>
          {portfolio.data && <Headline portfolio={portfolio.data} />}
        </div>
        <ButtonLink
          className="absolute top-0 right-4 desktop:static desktop:order-2"
          to={
            addsBonds
              ? `/investments/accounts/${onlyAccount.id}/bonds/new`
              : onlyAccount
                ? `/investments/import?account=${onlyAccount.id}`
                : '/investments/import'
          }
        >
          {addsBonds ? <Plus aria-hidden /> : <Upload aria-hidden />}
          {t(addsBonds ? 'bonds.add' : 'import.action')}
        </ButtonLink>
        <div className="desktop:order-1">
          <PeriodPicker />
        </div>
      </div>
    </>
  )

  return (
    <>
      <title>{`${t('nav.investments')} | TrackIt`}</title>
      {portfolio.data ? (
        <div className={`transition-opacity ${portfolio.isPlaceholderData ? 'opacity-60' : ''}`}>
          <Numbers header={header} portfolio={portfolio.data} accounts={accounts} />
        </div>
      ) : (
        <section className="grid gap-10 bg-(image:--sky) pt-4 pb-10 desktop:pt-7">
          {header}
          <div className="px-4 desktop:px-9">
            <QueryState query={portfolio}>{() => null}</QueryState>
          </div>
        </section>
      )}
    </>
  )
}

/** The main number, and what was earned. Money the user added or took out isn't part of that. */
const Headline = ({ portfolio }: { portfolio: Portfolio }) => {
  const format = useFormat()
  const periodName = usePeriodName(portfolio.days)
  const returnOf = useReturnOf()
  const returnText = useReturnText()
  const { value, earned } = portfolio.performance
  const shown = returnOf(portfolio.performance)
  const returnPct = shown.pct

  return (
    <>
      <p className="text-5xl leading-tight font-light tracking-tighter desktop:text-[4.25rem]">{format.money(value)}</p>
      <p className="text-lg">
        {/* An empty account has nothing to compare with */}
        {returnPct !== null && (
          <span className={`text-xl font-semibold ${toneOf(returnPct)}`}>{returnText(shown)}</span>
        )}{' '}
        {format.change(earned)} <span className="text-base text-foreground/75">{periodName}</span>
      </p>
    </>
  )
}

type NumbersProps = { header: ReactNode; portfolio: Portfolio; accounts: Account[] }

/** The charts and the table. Pointing at something in one of them highlights it in the other. */
const Numbers = ({ header, portfolio, accounts }: NumbersProps) => {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const periodName = usePeriodName(portfolio.days)
  const allIds = accounts.map(({ id }) => id)
  const { chosen, linkTo, linkToToggled } = useChosenAccounts(allIds)
  const [highlighted, setHighlighted] = useState<string>()
  const [sorting, setSorting] = useState<Sorting>('value')
  // With several accounts, the circle shows how the money is split between them, or between what they hold
  const [split, setSplit] = useState<'account' | 'instrument'>('account')

  const returnOf = useReturnOf()
  // Closed accounts are named too, because their past still counts
  const every = useEveryAccount().data ?? accounts
  const rows = accountRows(portfolio.accounts, every, sorting, returnOf)
  const only = rows.length === 1 ? rows[0] : undefined
  const isEmpty = only?.holdings.length === 0 && Number(only.cash) === 0
  const { performance, days } = portfolio

  const byInstrument = only !== undefined || split === 'instrument'
  const names = { rest: t('investments.rest'), cash: t('investments.cash') }
  const parts = byInstrument ? holdingParts(only ?? combinedContents(rows), names) : accountParts(rows, allIds)
  const colours = new Map(byInstrument ? parts.map(({ id, colour }) => [id, colour]) : [])
  // Shares of an unknown total would be wrong
  const hasCircle = performance.value !== null && parts.length > 0

  return (
    <>
      <section className="bg-(image:--sky) pt-4 desktop:pt-7" data-tour="returns">
        {header}
        <div className="grid items-center pb-6 desktop:grid-cols-[minmax(0,1fr)_450px]">
          <div className="min-w-0">
            {days.length > 1 && days.some(({ value }) => value !== null) && (
              <Suspense fallback={<div className="h-60 desktop:h-72.5" />}>
                <ValueChart days={days} label={t('investments.chart')} />
              </Suspense>
            )}
            <Summary portfolio={portfolio} account={only} />
          </div>
          <div className="grid place-items-center gap-2">
            {hasCircle && !only && (
              <SegmentedControl
                label={t('investments.split')}
                options={[
                  { value: 'account', text: t('investments.byAccount') },
                  { value: 'instrument', text: t('investments.byInstrument') },
                ]}
                value={split}
                onChange={setSplit}
              />
            )}
            {hasCircle && (
              <SplitCircle
                parts={parts}
                total={performance.value}
                highlighted={highlighted}
                onHighlight={setHighlighted}
                onSelect={byInstrument ? undefined : (id) => navigate(linkTo([id]), { preventScrollReset: true })}
              />
            )}
          </div>
        </div>
      </section>

      <div className="grid max-w-[1560px] gap-3.5 p-4 desktop:gap-5 desktop:px-9 desktop:py-6.5">
        <Notices
          accounts={rows}
          linkWithout={only ? undefined : linkToToggled}
          undecided={portfolio.oki?.undecided}
        />
        <section className="rounded-xl bg-card px-3 py-4 desktop:px-6 desktop:py-5">
          <KindFilter portfolio={portfolio} />
          {isEmpty || rows.length === 0 ? (
            <p className="py-8 text-center text-muted-foreground">{t('investments.nothingHeld')}</p>
          ) : (
            <HoldingsTable
              accounts={rows}
              total={performance.value}
              periodName={periodName}
              sorting={sorting}
              onSort={setSorting}
              colours={colours}
              byInstrument={byInstrument}
              highlighted={highlighted}
              onHighlight={setHighlighted}
              linkToAccount={(id) => (allIds.includes(id) ? linkTo([id]) : `/investments/accounts/${id}`)}
              linkToInstrument={(id) => linkTo(chosen, instrumentPage(id))}
            />
          )}
          <div className="mt-2 flex flex-wrap gap-x-6 [&_a]:inline-flex [&_a]:min-h-11 [&_a]:items-center [&_a]:font-semibold [&_a]:text-primary [&_a]:hover:underline">
            <Link to={linkTo(chosen, '/investments/transactions')}>{t('transactions.all')}</Link>
            {only && <Link to={`/investments/accounts/${only.accountId}`}>{t(holdsBonds(only.account) ? 'bonds.list' : 'investments.pastImports')}</Link>}
            {only && <Link to={`/investments/accounts/${only.accountId}/edit`}>{t('accounts.edit')}</Link>}
          </div>
        </section>
        <LogoCredit />
      </div>
    </>
  )
}

/** Narrows everything on the page to one kind, such as stocks. Each kind is a link, so it's in the address. */
const KindFilter = ({ portfolio }: { portfolio: Portfolio }) => {
  const { t } = useTranslation()
  const kind = useKind()
  const { pathname, search } = useLocation()
  const here = pathname + search
  const held = portfolio.kinds
    .toSorted((a, b) => Number(b.performance.value ?? 0) - Number(a.performance.value ?? 0))
    .map(({ instrumentType }) => instrumentType)
  // A kind no longer held in this period can still be left
  const kinds = kind && !held.includes(kind) ? [...held, kind] : held
  if (kinds.length < 2 && !kind) return null

  return (
    <nav aria-label={t('investments.kindsLabel')} className="flex flex-wrap gap-2 px-1 pb-3">
      {[undefined, ...kinds].map((each) => (
        <Link
          key={each ?? 'all'}
          to={withKind(here, each)}
          preventScrollReset
          aria-current={each === kind ? 'page' : undefined}
          className="inline-flex min-h-11 items-center rounded-full bg-muted px-4 font-semibold transition-colors hover:bg-accent aria-[current=page]:bg-foreground aria-[current=page]:text-background desktop:min-h-9"
        >
          {each ? t(`holdingKinds.${each}`) : t('investments.allKinds')}
        </Link>
      ))}
    </nav>
  )
}

/** The user's own money apart from what it earned, what the broker paid out or took, tax, and the other kind of return. */
type SummaryProps = {
  portfolio: Portfolio
  /** When only one account is shown, its yearly limit is next to what was put in */
  account?: AccountRow
}

const Summary = ({ portfolio, account }: SummaryProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const returnText = useReturnText()
  const withDividends = useDividendsInReturns()
  const timeWeightedAtTop = useTimeWeightedReturns()
  const { performance, taxToPay, oki, to } = portfolio
  const { putIn, dividends, taxes } = performance
  const year = Number(to.slice(0, 4))
  // Tax and yearly limits are about whole accounts, not one kind of what they hold
  const kind = useKind()
  const limit = !kind && account && yearlyLimit(account.account.accountType, year)
  // Next to the top one, the other kind. The time-weighted one is per year (CAGR) for a year or more.
  const cagr = perYearOf(performance, withDividends)
  const other = timeWeightedAtTop
    ? putInReturnOf(performance, withDividends)
    : { pct: cagr ?? timeWeightedOf(performance, withDividends), perYear: cagr !== null }
  return (
    <dl className="flex flex-wrap gap-x-11 gap-y-2 px-4 pt-3.5 pb-4 desktop:px-9 desktop:pb-0 [&_dd]:text-xl [&_dd]:font-semibold [&_dt]:text-sm [&_dt]:text-foreground/75">
      <div>
        {/* Minus when more was taken out than put in, but no plus: adding your own money isn't a gain */}
        <dt>{t('investments.putIn')}</dt>
        <dd>{format.money(putIn)}</dd>
      </div>
      <div>
        <dt>{t('investments.dividends')}</dt>
        <dd>{format.money(dividends)}</dd>
      </div>
      <SummaryFact name={t('investments.taxes')} hint={t('investments.taxesHint')}>
        {format.money(taxes)}
      </SummaryFact>
      {!kind && (
        <SummaryFact name={t('investments.taxToPay', { year })} hint={t('investments.taxToPayHint')}>
          {format.money(taxToPay)}
        </SummaryFact>
      )}
      {!kind && oki && <OkiTax oki={oki} year={year} />}
      {timeWeightedAtTop ? (
        <SummaryFact name={t('investments.onPutIn')} hint={t('investments.onPutInHint')}>
          <span className={toneOf(other.pct)}>{returnText(other)}</span>
        </SummaryFact>
      ) : (
        <SummaryFact name={t('investments.timeWeighted')} hint={t('investments.timeWeightedHint')}>
          <span className={toneOf(other.pct)}>{returnText(other)}</span>
        </SummaryFact>
      )}
      {limit && account && <YearlyLimit paidIn={account.paidInThisYear} limit={limit.limit} year={year} />}
    </dl>
  )
}

const SummaryFact = ({ name, hint, children }: { name: string; hint: string; children: ReactNode }) => (
  <div>
    <dt>
      <span>{name}</span>
      <InfoTip name={name}>{hint}</InfoTip>
    </dt>
    <dd>{children}</dd>
  </div>
)

type YearlyLimitProps = { paidIn: string | null; limit: number; year: number }

/** How much of this year's limit, such as IKE's, was used. */
const YearlyLimit = ({ paidIn, limit, year }: YearlyLimitProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const used = paidIn === null ? null : Math.min(Number(paidIn) / limit, 1)
  const left = paidIn === null ? null : Math.max(limit - Number(paidIn), 0)
  return (
    <div className="min-w-48">
      <dt>{t('accounts.paidIn', { year })}</dt>
      <dd>
        {format.money(paidIn)}{' '}
        <span className="text-sm font-normal text-foreground/75">
          {t('accounts.ofLimit', { limit: format.price(limit, 'PLN') })}
        </span>
        {used !== null && <UsedBar used={used} />}
        {left !== null && (
          <span className="mt-1 block text-sm font-normal text-foreground/75">
            {left === 0 ? t('accounts.limitReached') : t('accounts.limitLeft', { left: format.money(left) })}
          </span>
        )}
      </dd>
    </div>
  )
}

/** How much of a limit is used, from 0 to 1 */
const UsedBar = ({ used }: { used: number }) => (
  <span className="mt-1.5 block h-1.5 overflow-hidden rounded-full bg-foreground/15" aria-hidden>
    <span className="block h-full rounded-full bg-primary" style={{ width: `${used * 100}%` }} />
  </span>
)

/** The yearly tax an OKI has instead of Belka tax, and how much of the tax-free amount is used. For all OKIs together. */
const OkiTax = ({ oki, year }: { oki: NonNullable<Portfolio['oki']>; year: number }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { tax, ratePct, averageValue, taxFreeValue, taxFreeLimit, savingsValue, savingsLimit } = oki
  return (
    <>
      <SummaryFact
        name={t('investments.okiTax', { year })}
        hint={
          ratePct === null
            ? t('investments.okiTaxUnknownRate', { year })
            : t('investments.okiTaxHint', { average: format.money(averageValue), rate: format.rate(ratePct) })
        }
      >
        {format.money(tax)}
      </SummaryFact>
      <SummaryFact name={t('investments.okiTaxFree')} hint={t('investments.okiTaxFreeHint')}>
        {format.money(taxFreeValue)}{' '}
        <span className="text-sm font-normal text-foreground/75">
          {t('accounts.ofLimit', { limit: format.price(taxFreeLimit, 'PLN') })}
        </span>
        {taxFreeValue !== null && <UsedBar used={Math.min(Number(taxFreeValue) / Number(taxFreeLimit), 1)} />}
        {Number(savingsValue) > 0 && (
          <span className="mt-1 block text-sm font-normal text-foreground/75">
            {t('investments.okiSavings', { value: format.money(savingsValue), limit: format.price(savingsLimit, 'PLN') })}
          </span>
        )}
      </SummaryFact>
    </>
  )
}

const NoAccounts = () => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 rounded-xl bg-card px-5 py-14 text-center" data-tour="addInvestments">
      <h2 className="text-lg font-semibold">{t('accounts.emptyTitle')}</h2>
      <p className="max-w-[46ch] text-muted-foreground">{t('accounts.empty')}</p>
      <ButtonLink className="mt-2" to="/investments/accounts/new">
        {t('accounts.add')}
      </ButtonLink>
    </section>
  )
}
