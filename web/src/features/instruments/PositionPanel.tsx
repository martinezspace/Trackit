import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { InstrumentPosition } from '@/api/instruments'
import { Fact, Facts } from '@/components/Facts'
import { Panel } from '@/components/Panel'
import { toneOf, unknown, useFormat } from '@/lib/format'
import { heldReturnOf, useReturnOf, useReturnText } from '@/lib/returns'

type Props = Pick<InstrumentPosition, 'position' | 'performance' | 'priceCurrency' | 'type'> & { periodName: string }

/**
 * What the user has today, what it earned during the period, and everything it earned so far.
 * Realised and unrealised profit are apart, because only realised profit is taxed.
 */
export const PositionPanel = ({ position, performance, priceCurrency, type, periodName }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const ofPeriod = useReturnOf()(performance)
  const returnText = useReturnText()
  const { quantity, value, cost, profit, realisedProfit, dividends, realised, taxThisYear, taxIfSold } = position
  // Tax is settled for each calendar year, and the server counts this one
  const [year] = useState(() => new Date().getFullYear())
  const isHeld = Number(quantity) > 0
  // The same number as in the table on the Investments page. With nothing held, only the period's is left.
  const headline = isHeld ? heldReturnOf({ heldReturnPct: position.profitPct }) : ofPeriod
  // The tax on these is taken before the money comes, and what's left after giving them back is in BondPanel
  const isBond = type === 'TREASURY_BOND'
  const everSold = realisedProfit === null || Number(realisedProfit) !== 0

  return (
    <Panel title={t('instruments.position')}>
      <p className="text-4xl font-light tracking-tight">
        {format.money(value)}{' '}
        <span className={`text-xl font-semibold tracking-normal ${toneOf(headline.pct)}`}>
          {returnText(headline)}
        </span>{' '}
        <span className="inline-block text-base font-normal tracking-normal text-muted-foreground">
          {isHeld ? t(isBond ? 'bonds.onHeld' : 'instruments.onHeld') : periodName}
        </span>
      </p>
      <Facts>
        {isHeld && (
          <Fact
            name={t('instruments.withSales')}
            hint={t('instruments.withSalesHint')}
            className={toneOf(performance.earned)}
          >
            {format.change(performance.earned)}{' '}
            <span className="block text-sm font-normal text-muted-foreground">
              {returnText(ofPeriod)} · <span>{periodName}</span>
            </span>
          </Fact>
        )}
        {isHeld && <Fact name={t('instruments.paid')}>{format.money(cost)}</Fact>}
        {everSold && (
          <Fact name={t('instruments.realisedProfit')} className={toneOf(realisedProfit)}>
            {format.change(realisedProfit)}
          </Fact>
        )}
        <Fact name={t(isBond ? 'bonds.paidOut' : 'instruments.dividends')} className={toneOf(dividends)}>
          {Number(dividends) === 0 && dividends !== null ? t('instruments.none') : format.change(dividends)}
        </Fact>
        <Fact name={t('instruments.realised')} hint={t('instruments.realisedHint')} className={toneOf(realised)} separate>
          {format.change(realised)}
        </Fact>
        {!isBond && (
          <Fact name={t('instruments.taxThisYear', { year })} hint={t('instruments.taxThisYearHint')}>
            {format.money(taxThisYear)}
          </Fact>
        )}
        {isHeld && (
          <>
            <Fact name={t('instruments.unrealised')} hint={t('instruments.unrealisedHint')} className={toneOf(profit)}>
              {format.change(profit)}
            </Fact>
            {!isBond && (
              <Fact name={t('instruments.taxIfSold')} hint={t('instruments.taxIfSoldHint')}>
                {format.money(taxIfSold)}
              </Fact>
            )}
          </>
        )}
        <Fact name={t(isBond ? 'bonds.quantity' : 'instruments.shares')} separate>
          {format.quantity(quantity)}
        </Fact>
        {isHeld && (
          <>
            <Fact name={t('instruments.averagePrice')}>
              {position.averagePrice === null || priceCurrency === null
                ? unknown
                : format.price(position.averagePrice, priceCurrency)}
            </Fact>
            <Fact name={t('instruments.currentPrice')}>
              {position.price === null || priceCurrency === null ? unknown : format.price(position.price, priceCurrency)}
            </Fact>
            <Fact name={t('instruments.share')}>
              {position.sharePct === null ? unknown : format.share(Number(position.sharePct) / 100)}
            </Fact>
          </>
        )}
      </Facts>
    </Panel>
  )
}
