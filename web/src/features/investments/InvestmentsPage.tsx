import { Upload } from 'lucide-react'
import { lazy, Suspense, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, useNavigate } from 'react-router'
import { useAccounts, type Account } from '@/api/accounts'
import { usePortfolio, type Performance, type Portfolio } from '@/api/portfolio'
import { ButtonLink } from '@/components/ButtonLink'
import { Page } from '@/components/Page'
import { PeriodPicker } from '@/components/PeriodPicker'
import { QueryState } from '@/components/QueryState'
import { instrumentPage, useChosenAccounts, usePeriod } from '@/lib/choices'
import { toneOf, useFormat } from '@/lib/format'
import { datesOf } from '@/lib/period'
import { usePeriodName } from '@/lib/usePeriodName'
import { HoldingsTable } from './HoldingsTable'
import { Notices } from './Notices'
import { accountParts, holdingParts } from './parts'
import { accountRows, type Sorting } from './rows'
import { SplitCircle } from './SplitCircle'

// The chart library is bigger than the rest of the page, so the numbers don't wait for it
const ValueChart = lazy(() => import('./ValueChart').then(({ ValueChart }) => ({ default: ValueChart })))

export const InvestmentsPage = () => {
  const { t } = useTranslation()
  const accounts = useAccounts()

  return (
    <>
      {accounts.data?.length ? (
        <Investments accounts={accounts.data} />
      ) : (
        <Page title={t('nav.investments')}>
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
  const portfolio = usePortfolio(all ? [] : chosen, datesOf(period))

  const names = all ? [] : accounts.filter(({ id }) => chosen.includes(id)).map(({ displayName }) => displayName)

  const header = (
    <div className="relative grid grid-cols-1 items-start gap-3 px-4 desktop:grid-cols-[1fr_auto_auto] desktop:px-9">
      <div className="min-w-0">
        <h1 className="pr-32 text-foreground/75 desktop:pr-0">{[t('nav.investments'), ...names, t('investments.currency')].join(', ')}</h1>
        {portfolio.data && <Headline portfolio={portfolio.data} />}
      </div>
      <ButtonLink
        className="absolute top-0 right-4 desktop:static desktop:order-2"
        to={chosen.length === 1 ? `/investments/import?account=${chosen[0]}` : '/investments/import'}
      >
        <Upload aria-hidden />
        {t('import.action')}
      </ButtonLink>
      <div className="desktop:order-1">
        <PeriodPicker />
      </div>
    </div>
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

/** The main number, and how much it changed. */
const Headline = ({ portfolio }: { portfolio: Portfolio }) => {
  const format = useFormat()
  const periodName = usePeriodName(portfolio.days)
  const { value, change, changePct } = portfolio.performance

  return (
    <>
      <p className="text-5xl leading-tight font-light tracking-tighter desktop:text-[4.25rem]">{format.money(value)}</p>
      <p className="text-lg">
        {/* Compared with nothing, the whole value would be a change */}
        {changePct !== null && (
          <>
            <span className={`text-xl font-semibold ${toneOf(changePct)}`}>{format.percentChange(changePct)}</span>{' '}
            {format.change(change)}{' '}
          </>
        )}
        <span className="text-base text-foreground/75">{periodName}</span>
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

  const rows = accountRows(portfolio.accounts, accounts, sorting)
  const only = rows.length === 1 ? rows[0] : undefined
  const isEmpty = only?.holdings.length === 0 && Number(only.cash) === 0
  const { performance, days } = portfolio

  const parts = only
    ? holdingParts(only, { rest: t('investments.rest'), cash: t('investments.cash') })
    : accountParts(rows, allIds)
  const colours = new Map(only ? parts.map(({ id, colour }) => [id, colour]) : [])
  // Shares of an unknown total would be wrong
  const hasCircle = performance.value !== null && parts.length > 0

  return (
    <>
      <section className="bg-(image:--sky) pt-4 desktop:pt-7">
        {header}
        <div className="grid items-center pb-6 desktop:grid-cols-[minmax(0,1fr)_450px]">
          <div className="min-w-0">
            {days.length > 1 && days.some(({ value }) => value !== null) && (
              <Suspense fallback={<div className="h-60 desktop:h-72.5" />}>
                <ValueChart days={days} />
              </Suspense>
            )}
            <Summary performance={performance} />
          </div>
          <div className="grid place-items-center">
            {hasCircle && (
              <SplitCircle
                parts={parts}
                total={performance.value}
                highlighted={highlighted}
                onHighlight={setHighlighted}
                onSelect={only ? undefined : (id) => navigate(linkTo([id]), { preventScrollReset: true })}
              />
            )}
          </div>
        </div>
      </section>

      <div className="grid max-w-[1560px] gap-3.5 p-4 desktop:gap-5 desktop:px-9 desktop:py-6.5">
        <Notices accounts={rows} linkWithout={only ? undefined : linkToToggled} />
        <section className="rounded-xl bg-card px-3 py-4 desktop:px-6 desktop:py-5">
          {isEmpty ? (
            <p className="py-8 text-center text-muted-foreground">{t('investments.nothingHeld')}</p>
          ) : (
            <HoldingsTable
              accounts={rows}
              total={performance.value}
              periodName={periodName}
              sorting={sorting}
              onSort={setSorting}
              colours={colours}
              highlighted={highlighted}
              onHighlight={setHighlighted}
              linkToAccount={(id) => linkTo([id])}
              linkToInstrument={(id) => linkTo(chosen, instrumentPage(id))}
            />
          )}
          <div className="mt-2 flex flex-wrap gap-x-6 [&_a]:inline-flex [&_a]:min-h-11 [&_a]:items-center [&_a]:font-semibold [&_a]:text-primary [&_a]:hover:underline">
            <Link to={linkTo(chosen, '/investments/transactions')}>{t('transactions.all')}</Link>
            {only && <Link to={`/investments/accounts/${only.accountId}`}>{t('investments.pastImports')}</Link>}
          </div>
        </section>
      </div>
    </>
  )
}

const Summary = ({ performance }: { performance: Performance }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { returnPct, earned, putIn, dividends } = performance
  return (
    <dl className="flex justify-between gap-4 px-4 pt-3.5 desktop:justify-start desktop:gap-11 desktop:px-9 [&_dt]:text-sm [&_dt]:text-foreground/75">
      <div>
        <dt>{t('investments.return')}</dt>
        <dd className={`text-xl font-semibold ${toneOf(returnPct)}`}>{format.percentChange(returnPct)}</dd>
        <dd className="text-sm text-foreground/75">{format.change(earned)}</dd>
      </div>
      <div>
        <dt>{t('investments.putIn')}</dt>
        <dd className="text-xl font-semibold">{format.change(putIn)}</dd>
      </div>
      <div>
        <dt>{t('investments.dividends')}</dt>
        <dd className="text-xl font-semibold">{format.money(dividends)}</dd>
      </div>
    </dl>
  )
}

const NoAccounts = () => {
  const { t } = useTranslation()
  return (
    <section className="grid justify-items-center gap-3 rounded-xl bg-card px-5 py-14 text-center">
      <h2 className="text-lg font-semibold">{t('accounts.emptyTitle')}</h2>
      <p className="max-w-[46ch] text-muted-foreground">{t('accounts.empty')}</p>
      <ButtonLink className="mt-2" to="/investments/accounts/new">
        {t('accounts.add')}
      </ButtonLink>
    </section>
  )
}
