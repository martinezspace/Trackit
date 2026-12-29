import { useTranslation } from 'react-i18next'
import type { InstrumentPosition } from '@/api/instruments'
import { Fact, Facts } from '@/components/Facts'
import { Panel } from '@/components/Panel'
import { useLaterRateText, useRateText } from '@/lib/bonds'
import { useFormat } from '@/lib/format'

type Props = { bond: NonNullable<InstrumentPosition['bond']>; isHeld: boolean }

/** What a treasury bond pays, and what the held ones would bring if they were given back today. */
export const BondPanel = ({ bond, isHeld }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const rateText = useRateText()
  const laterRateText = useLaterRateText()
  const { basedOn, kind, paysOut, ratePct, rateUntil, maturesOn, feeIfRedeemed, taxIfRedeemed, amountIfRedeemed } = bond
  const isOver = rateUntil === null
  // The last period has nothing after it
  const changes = basedOn !== 'FIXED' && !isOver && rateUntil !== maturesOn
  const monthly = kind === 'ROR' || kind === 'DOR'

  return (
    <Panel title={t('bonds.terms')}>
      <Facts>
        {!isOver && (
          <Fact name={t('bonds.rateNow')}>
            {rateText(ratePct)}{' '}
            {changes && (
              <span className="block text-sm font-normal text-muted-foreground">
                {t('bonds.until', { date: format.date(rateUntil) })}
              </span>
            )}
          </Fact>
        )}
        {changes && <Fact name={t('bonds.later')}>{laterRateText(bond)}</Fact>}
        <Fact name={t('bonds.interest')}>{t(paysOut ? (monthly ? 'bonds.everyMonth' : 'bonds.everyYear') : 'bonds.atTheEnd')}</Fact>
        <Fact name={t('bonds.due')}>{format.date(maturesOn)}</Fact>
        {isHeld && amountIfRedeemed !== null && (
          <>
            <Fact name={t('bonds.ifRedeemed')} hint={t('bonds.ifRedeemedHint')} separate>
              {format.money(amountIfRedeemed)}
            </Fact>
            <Fact name={t('bonds.fee')}>{format.money(feeIfRedeemed)}</Fact>
            <Fact name={t('bonds.tax')}>{format.money(taxIfRedeemed)}</Fact>
          </>
        )}
      </Facts>
      {isHeld && !isOver && amountIfRedeemed === null && ratePct !== null && (
        <p className="text-sm text-muted-foreground">{t('bonds.notRedeemable')}</p>
      )}
    </Panel>
  )
}
