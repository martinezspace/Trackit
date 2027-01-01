import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { InstrumentPosition } from '@/api/instruments'
import { InfoTip } from '@/components/InfoTip'
import { Panel } from '@/components/Panel'
import { SumLine } from '@/components/SumLine'
import { lowerFirst, toneOf, useFormat } from '@/lib/format'
import { useReturnOf } from '@/lib/returns'

type Props = Pick<InstrumentPosition, 'position' | 'performance' | 'type'> & {
  /** The period the performance is of, such as "This year" */
  periodName: string
}

/**
 * What the user has today and everything it earned so far. Profit from sales is apart from what the held shares would
 * bring, because only the first is taxed.
 */
export const PositionPanel = ({ position, performance, type, periodName }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const ofPeriod = useReturnOf()(performance)
  const { quantity, value, cost, profit, realisedProfit, dividends, taxThisYear, taxIfSold } = position
  // Tax is settled for each calendar year, and the server counts this one
  const [year] = useState(() => new Date().getFullYear())
  const isHeld = Number(quantity) > 0
  // The tax on these is taken before the money comes, and what's left after giving them back is in BondPanel
  const isBond = type === 'TREASURY_BOND'
  const everSold = realisedProfit === null || Number(realisedProfit) !== 0
  const withHint = (name: string, hint: string) => (
    <>
      {name}
      <InfoTip name={name}>{hint}</InfoTip>
    </>
  )

  return (
    <Panel title={t('instruments.position')}>
      <dl className="divide-y">
        {isHeld && (
          <>
            <SumLine name={t('investments.value')} plain>
              {format.money(value)}
            </SumLine>
            <SumLine name={t('instruments.paid')} plain>
              {format.money(cost)}
            </SumLine>
            <SumLine name={withHint(t('instruments.unrealised'), t('instruments.unrealisedHint'))} tone={toneOf(profit)} plain>
              {format.change(profit)}
            </SumLine>
          </>
        )}
        <SumLine name={t(isBond ? 'bonds.paidOut' : 'instruments.dividends')} tone={toneOf(dividends)} plain>
          {Number(dividends) === 0 && dividends !== null ? t('instruments.none') : format.change(dividends)}
        </SumLine>
        {(everSold || !isHeld) && (
          <SumLine
            name={withHint(t('instruments.realisedProfit'), t('instruments.realisedHint'))}
            tone={toneOf(realisedProfit)}
            plain
          >
            {format.change(realisedProfit)}
          </SumLine>
        )}
        <SumLine name={withHint(t('instruments.withSales'), t('instruments.withSalesHint'))} tone={toneOf(performance.earned)} plain>
          {format.change(performance.earned)}
          <span className="block text-sm font-normal text-muted-foreground">
            {[ofPeriod === null ? null : format.percentChange(ofPeriod), lowerFirst(periodName)].filter(Boolean).join(', ')}
          </span>
        </SumLine>
        {!isBond && (taxThisYear === null || Number(taxThisYear) !== 0) && (
          <SumLine name={withHint(t('instruments.taxThisYear', { year }), t('instruments.taxThisYearHint'))} plain>
            {format.money(taxThisYear)}
          </SumLine>
        )}
        {isHeld && !isBond && (
          <div className="flex items-baseline justify-between gap-4 pt-3">
            <dt>{withHint(t('instruments.taxIfSold'), t('instruments.taxIfSoldHint'))}</dt>
            <dd className="text-lg font-semibold">{format.money(taxIfSold)}</dd>
          </div>
        )}
      </dl>
    </Panel>
  )
}
