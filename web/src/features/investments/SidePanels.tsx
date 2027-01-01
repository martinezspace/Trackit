import { Pencil } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useImports } from '@/api/imports'
import type { Portfolio } from '@/api/portfolio'
import { Bar } from '@/components/Bar'
import { InfoTip } from '@/components/InfoTip'
import { Panel } from '@/components/Panel'
import { SumLine } from '@/components/SumLine'
import { yearlyLimit } from '@/lib/accountTypes'
import { holdsBonds } from '@/lib/bonds'
import { useFormat } from '@/lib/format'
import { today } from '@/lib/netWorth'
import type { AccountRow } from './rows'
import { limited } from './yearly'

const link = 'inline-flex min-h-11 items-center gap-1.5 font-semibold text-primary hover:underline desktop:min-h-0'

/** What kind of account it is, what's wrong with it, and the way to its imports and to changing it. */
export const ThisAccount = ({ row }: { row: AccountRow }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { account, missingOlderTransactions } = row
  const bonds = holdsBonds(account)
  const imports = useImports(account.id).data
  const last = imports?.[0]
  const page = `/investments/accounts/${account.id}`

  return (
    <Panel
      title={t('investments.thisAccount')}
      action={
        <Link className={link} to={`${page}/edit`}>
          <Pencil size={15} aria-hidden />
          {t('investments.edit')}
        </Link>
      }
    >
      <dl className="divide-y">
        <SumLine name={t('investments.accountKind')} plain>
          <span className="font-medium">{bonds ? t('bonds.title') : t(`accounts.type.${account.accountType}`)}</span>
        </SumLine>
        {!bonds && (
          <SumLine name={t('investments.broker')} plain>
            <span className="font-medium">{account.brokerName}</span>
          </SumLine>
        )}
        {!bonds && imports && (
          <SumLine name={t('investments.lastImport')} plain>
            <Link className={link} to={page}>
              {last ? format.date(last.createdAt) : t('investments.noImports')}
            </Link>
          </SumLine>
        )}
      </dl>
      {missingOlderTransactions && (
        <div className="grid gap-1 text-sm">
          <p>{t('investments.missingOlder', { account: account.displayName })}</p>
          <p className="flex flex-wrap gap-x-5">
            <Link className={link} to={page}>
              {t('investments.seeImports')}
            </Link>
            <Link className={link} to={`/investments/import?account=${account.id}`}>
              {t('investments.importOlder')}
            </Link>
          </p>
        </div>
      )}
    </Panel>
  )
}

type LimitsProps = { rows: AccountRow[]; portfolio: Portfolio; title?: string }

/** How much of this year's limits is used: what can be paid into an IKE or IKZE, and what's tax-free on an OKI. */
export const YearlyLimits = ({ rows, portfolio, title }: LimitsProps) => {
  const { t } = useTranslation()
  const format = useFormat()
  const year = Number(portfolio.to.slice(0, 4))
  const limits = limited.flatMap((type) => {
    const accounts = rows.filter(({ account }) => account.accountType === type)
    const limit = yearlyLimit(type, year)?.limit
    if (accounts.length === 0 || limit === undefined) return []
    // Two IKEs share one limit
    const paidIn = accounts.some(({ paidInThisYear }) => paidInThisYear === null)
      ? null
      : accounts.reduce((sum, { paidInThisYear }) => sum + Number(paidInThisYear), 0)
    return [{ type, paidIn, limit }]
  })
  const { oki } = portfolio

  const isThisYear = today().startsWith(String(year))
  const name =
    limits.length === 1 && !oki
      ? t(isThisYear ? 'investments.limitOne' : 'investments.limitOneIn', { type: limits[0]!.type, year })
      : t('investments.limits', { year })
  return (
    <Panel title={title ?? name}>
      <ul className="grid gap-4">
        {limits.map(({ type, paidIn, limit }) => (
          <Limit
            key={type}
            name={limits.length === 1 && !oki ? t('investments.paidIn') : t('investments.paidInto', { type })}
            used={paidIn}
            limit={limit}
          >
            {paidIn !== null && paidIn >= limit
              ? t('accounts.limitReached')
              : t('investments.limitLeft', {
                  left: format.money(paidIn === null ? null : limit - paidIn),
                  limit: format.money(limit, 0),
                })}
          </Limit>
        ))}
        {oki && <Oki oki={oki} year={year} />}
      </ul>
    </Panel>
  )
}

type LimitProps = { name: ReactNode; used: number | null; limit: number; children: ReactNode }

const Limit = ({ name, used, limit, children }: LimitProps) => {
  const format = useFormat()
  return (
    <li className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-4">
      <span className="font-medium">{name}</span>
      <span className="row-span-2 font-semibold">{format.money(used)}</span>
      <span className="my-1">
        <Bar share={used === null ? null : used / limit} />
      </span>
      <span className="col-span-2 text-sm text-muted-foreground">{children}</span>
    </li>
  )
}

/** The yearly tax an OKI has instead of Belka tax, and how much of the tax-free amount is used. For all OKIs together. */
const Oki = ({ oki, year }: { oki: NonNullable<Portfolio['oki']>; year: number }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { tax, ratePct, averageValue, taxFreeValue, taxFreeLimit, savingsValue, savingsLimit } = oki
  const taxName = t('investments.okiTax', { year })
  return (
    <>
      <Limit
        name={
          <>
            {t('investments.okiTaxFree')}
            <InfoTip name={t('investments.okiTaxFree')}>{t('investments.okiTaxFreeHint')}</InfoTip>
          </>
        }
        used={taxFreeValue === null ? null : Number(taxFreeValue)}
        limit={Number(taxFreeLimit)}
      >
        {t('accounts.ofLimit', { limit: format.price(taxFreeLimit, 'PLN') })}
        {Number(savingsValue) > 0 && (
          <span className="block">
            {t('investments.okiSavings', { value: format.money(savingsValue), limit: format.price(savingsLimit, 'PLN') })}
          </span>
        )}
      </Limit>
      <li className="flex justify-between gap-4">
        <span>
          {taxName}
          <InfoTip name={taxName}>
            {ratePct === null
              ? t('investments.okiTaxUnknownRate', { year })
              : t('investments.okiTaxHint', { average: format.money(averageValue), rate: format.rate(ratePct) })}
          </InfoTip>
        </span>
        <span className="font-semibold">{format.money(tax)}</span>
      </li>
    </>
  )
}
