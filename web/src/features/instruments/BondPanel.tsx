import { useTranslation } from 'react-i18next'
import type { InstrumentPosition } from '@/api/instruments'
import { InfoTip } from '@/components/InfoTip'
import { Panel } from '@/components/Panel'
import { SumLine } from '@/components/SumLine'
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
      <dl className="divide-y">
        {!isOver && (
          <SumLine name={t('bonds.rateNow')} plain>
            {rateText(ratePct)}{' '}
            {changes && (
              <span className="block text-sm font-normal text-muted-foreground">
                {t('bonds.until', { date: format.date(rateUntil) })}
              </span>
            )}
          </SumLine>
        )}
        {changes && <SumLine name={t('bonds.later')} plain>{laterRateText(bond)}</SumLine>}
        <SumLine name={t('bonds.interest')} plain>{t(paysOut ? (monthly ? 'bonds.everyMonth' : 'bonds.everyYear') : 'bonds.atTheEnd')}</SumLine>
        <SumLine name={t('bonds.due')} plain>{format.date(maturesOn)}</SumLine>
        {isHeld && amountIfRedeemed !== null && (
          <>
            <SumLine
              name={
                <>
                  {t('bonds.ifRedeemed')}
                  <InfoTip name={t('bonds.ifRedeemed')}>{t('bonds.ifRedeemedHint')}</InfoTip>
                </>
              }
              plain
            >
              {format.money(amountIfRedeemed)}
            </SumLine>
            <SumLine name={t('bonds.fee')} plain>{format.money(feeIfRedeemed)}</SumLine>
            <SumLine name={t('bonds.tax')} plain>{format.money(taxIfRedeemed)}</SumLine>
          </>
        )}
      </dl>
      {isHeld && !isOver && amountIfRedeemed === null && ratePct !== null && (
        <p className="text-sm text-muted-foreground">{t('bonds.notRedeemable')}</p>
      )}
    </Panel>
  )
}
