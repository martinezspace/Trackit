import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import { useAccounts, useEveryAccount, type AccountType } from '@/api/accounts'
import { useIncome, type Income, type Payer } from '@/api/income'
import { usePortfolio } from '@/api/portfolio'
import { Bars } from '@/components/Bars'
import { InfoTip } from '@/components/InfoTip'
import { InstrumentTile } from '@/components/InstrumentTile'
import { InvestmentTabs } from '@/components/InvestmentTabs'
import { ListRow } from '@/components/ListRow'
import { LogoCredit } from '@/components/LogoCredit'
import { Page } from '@/components/Page'
import { Panel } from '@/components/Panel'
import { QueryState } from '@/components/QueryState'
import { SumLine } from '@/components/SumLine'
import { YearChoice } from '@/components/YearChoice'
import { thisMonth } from '@/lib/bankPeriod'
import { instrumentPage, useChosenAccounts, withKind } from '@/lib/choices'
import { toneOf, toNumber, useFormat } from '@/lib/format'
import { useMonthNames } from '@/lib/useMonthNames'
import { YearlyLimits } from './SidePanels'
import { haveLimits } from './yearly'

// Taxed later, or not at all
const taxedLater: AccountType[] = ['IKE', 'IKZE', 'PPK', 'PPE', 'OKI']

const useYear = () => {
  const [search, setSearch] = useSearchParams()
  const thisYear = Number(thisMonth().slice(0, 4))
  const asked = Number(search.get('year'))
  const year = Number.isInteger(asked) && asked > 1990 && asked < thisYear ? asked : thisYear
  const choose = (next: number) =>
    setSearch(
      (current) => {
        if (next === thisYear) current.delete('year')
        else current.set('year', String(next))
        return current
      },
      { preventScrollReset: true },
    )
  return { year, thisYear, choose }
}

/** What the chosen accounts brought in during a year: dividends, sales, costs, and the tax on them. */
export const IncomePage = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const accounts = useAccounts().data ?? []
  const every = useEveryAccount().data ?? accounts
  const { chosen, all, linkTo } = useChosenAccounts(accounts.map(({ id }) => id))
  const { year, thisYear, choose } = useYear()
  const accountIds = all ? [] : chosen
  const income = useIncome(accountIds, year)
  // Only for what was paid in towards the limits
  const portfolio = usePortfolio(accountIds, { from: `${year - 1}-12-31`, to: `${year}-12-31` }).data
  const rows = (portfolio?.accounts ?? []).flatMap((each) => {
    const account = every.find(({ id }) => id === each.accountId)
    return account ? [{ ...each, account }] : []
  })
  const names = chosen.map((id) => every.find((each) => each.id === id)?.displayName ?? '')
  const loaded = income.data
  const untaxed = [...new Set(rows.map(({ account }) => account.accountType).filter((type) => taxedLater.includes(type)))]

  const factsOf = ({ dividends, interest, saleProfit, costs, tax }: Income) => [
    { name: t('income.dividends'), hint: t('income.dividendsHint'), value: format.money(dividends) },
    // Most accounts pay none
    ...(Number(interest) === 0 && interest !== null ? [] : [{ name: t('income.interest'), value: format.money(interest) }]),
    { name: t('income.saleProfit'), value: format.change(saleProfit), tone: Number(saleProfit) === 0 ? '' : toneOf(saleProfit) },
    { name: t('income.costs'), hint: t('income.costsHint'), value: format.money(costs) },
    ...(tax ? [{ name: t('income.toPay'), value: format.money(tax.toPay) }] : []),
  ]

  return (
    <Page
      title={t('income.title')}
      subtitle={all ? t('accounts.all') : format.list(names)}
      tabs={<InvestmentTabs />}
      actions={<YearChoice year={year} first={loaded?.firstYear ?? year} last={thisYear} onChange={choose} />}
      facts={loaded && factsOf(loaded)}
    >
      <QueryState query={income}>
        {(shown) => (
          <div className={`cells beside:grid-cols-[17fr_10fr] ${income.isPlaceholderData ? 'opacity-60' : ''}`}>
            <Dividends income={shown} linkTo={(id) => withKind(linkTo(chosen, instrumentPage(id)))} />
            <div className="divide-y desktop:max-beside:*:px-7">
              <Tax income={shown} untaxed={untaxed.map((type) => t(`accounts.type.${type}`))} />
              {portfolio && haveLimits(rows, portfolio) && <YearlyLimits rows={rows} portfolio={portfolio} />}
            </div>
          </div>
        )}
      </QueryState>
      {loaded && loaded.payers.length > 0 && <LogoCredit />}
    </Page>
  )
}

const Dividends = ({ income, linkTo }: { income: Income; linkTo: (instrumentId: string) => string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { monthName } = useMonthNames()
  const current = thisMonth()
  const highest = Math.max(...income.months.map(({ dividends }) => Number(dividends)))

  return (
    <Panel title={t('income.byMonth')} className="desktop:pl-7">
      {income.payers.length === 0 ? (
        <p className="text-soft">{t('income.noDividends', { year: income.year })}</p>
      ) : (
        <>
          <Bars
            label={t('income.byMonth')}
            bars={income.months.map(({ month, dividends }) => ({
              key: month,
              name: monthName(month),
              short: format.month(`${month}-01`),
              value: toNumber(dividends),
              text: format.money(dividends),
              spoken: format.money(dividends),
              chosen: highest > 0 && Number(dividends) === highest,
              future: month > current,
            }))}
            scale={(value) => format.money(value, 0)}
          />
          <ul className="divide-y">
            {income.payers.map((payer) => (
              <PayerRow key={payer.instrumentId} payer={payer} to={linkTo(payer.instrumentId)} />
            ))}
          </ul>
        </>
      )}
    </Panel>
  )
}

const PayerRow = ({ payer, to }: { payer: Payer; to: string }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { instrumentId, name, amount, times, quantity, valuePct } = payer
  return (
    <ListRow
      icon={<InstrumentTile id={instrumentId} name={name} />}
      name={name}
      detail={[
        times > 0 && t('income.times', { count: times }),
        Number(quantity) > 0 && t('income.held', { quantity: format.quantity(quantity) }),
      ]
        .filter(Boolean)
        .join(', ')}
      value={format.money(amount)}
      note={valuePct !== null && t('income.ofValue', { share: format.share(Number(valuePct) / 100) })}
      to={to}
    />
  )
}

/** An estimate of Belka tax, and what it's worked out from. */
const Tax = ({ income, untaxed }: { income: Income; untaxed: string[] }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { tax, year } = income
  const title = t('income.tax', { year })
  const loss = tax ? -(Number(tax.saleGains) + Number(tax.saleLosses)) : 0
  const without = untaxed.length > 0 && t('income.untaxed', { count: untaxed.length, accounts: format.list(untaxed) })

  if (!tax) {
    return (
      <Panel title={title}>
        <p className="text-soft">{t('income.noTax')}</p>
      </Panel>
    )
  }
  return (
    <Panel title={title} hint={<InfoTip name={title}>{t('income.taxHint')}</InfoTip>}>
      <dl className="divide-y">
        <Line name={t('income.saleGains')}>{format.money(tax.saleGains)}</Line>
        <Line name={t('income.saleLosses')} tone={Number(tax.saleLosses) < 0 ? 'text-loss' : ''}>
          {format.money(tax.saleLosses)}
        </Line>
        <Line name={t('income.dividendsBefore')}>{format.money(tax.dividends)}</Line>
        <Line name={t('income.taken')}>{format.money(tax.taken)}</Line>
        <div className="flex items-baseline justify-between gap-4 pt-3 text-lg">
          <dt>{t('income.payBy', { year: year + 1 })}</dt>
          <dd className="text-xl font-semibold">{format.money(tax.toPay)}</dd>
        </div>
      </dl>
      {(loss >= 0.01 || without) && (
        <p className="text-sm text-soft">
          {[loss >= 0.01 && t('income.lossLater', { loss: format.money(loss) }), without].filter(Boolean).join(' ')}
        </p>
      )}
    </Panel>
  )
}

const Line = ({ name, tone, children }: { name: string; tone?: string; children: ReactNode }) => (
  <SumLine name={name} tone={tone} plain>
    {children}
  </SumLine>
)
