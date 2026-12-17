import { useTranslation } from 'react-i18next'
import type { InstrumentPosition } from '@/api/instruments'
import { Fact, Facts } from '@/components/Facts'
import { Panel } from '@/components/Panel'
import { toneOf, unknown, useFormat } from '@/lib/format'

/** What the user has today, and everything it earned so far. */
export const PositionPanel = ({ position, priceCurrency }: Pick<InstrumentPosition, 'position' | 'priceCurrency'>) => {
  const { t } = useTranslation()
  const format = useFormat()
  const { quantity, value, cost, profit, profitPct, realisedProfit, dividends, totalProfit } = position
  const isHeld = Number(quantity) > 0
  const everSold = realisedProfit === null || Number(realisedProfit) !== 0

  return (
    <Panel title={t('instruments.position')}>
      <p className="text-4xl font-light tracking-tight">
        {format.money(value)}{' '}
        {isHeld && (
          <span className={`text-xl font-semibold tracking-normal ${toneOf(profitPct)}`}>
            {format.percentChange(profitPct)}
          </span>
        )}
      </p>
      <Facts>
        {isHeld && (
          <>
            <Fact name={t('instruments.paid')}>{format.money(cost)}</Fact>
            <Fact name={t('instruments.profit')} className={toneOf(profit)}>
              {format.change(profit)}
            </Fact>
          </>
        )}
        {everSold && (
          <Fact name={t('instruments.realisedProfit')} className={toneOf(realisedProfit)}>
            {format.change(realisedProfit)}
          </Fact>
        )}
        <Fact name={t('instruments.dividends')} className={toneOf(dividends)}>
          {Number(dividends) === 0 && dividends !== null ? t('instruments.none') : format.change(dividends)}
        </Fact>
        <Fact name={t('instruments.totalProfit')} className={toneOf(totalProfit)} separate>
          {format.change(totalProfit)}
        </Fact>
        <Fact name={t('instruments.shares')} separate>
          {format.quantity(quantity)}
        </Fact>
        {isHeld && (
          <>
            <Fact name={t('instruments.averagePrice')}>
              {position.averagePrice === null || priceCurrency === null
                ? unknown
                : format.price(position.averagePrice, priceCurrency)}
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
