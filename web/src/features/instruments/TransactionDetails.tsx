import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { InstrumentTile } from '@/components/InstrumentTile'
import { SumLine } from '@/components/SumLine'
import { DialogTitle } from '@/components/ui/dialog'
import { toneOf, useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { amountTone, signedAmount } from '@/lib/transactions'
import { useTransactionName } from '@/lib/useTransactionName'
import type { Merged } from './sameDay'

type Props = {
  transaction: Merged
  instrument: { id: string; name: string }
  accountName: string
  /** Buttons at the end */
  children?: ReactNode
}

/** Everything about one transaction, in a panel at the side. */
export const TransactionDetails = ({ transaction, instrument, accountName, children }: Props) => {
  const { t } = useTranslation()
  const format = useFormat()
  const main = useMainCurrency()
  const name = useTransactionName()
  const { type, date, accountId, importId, quantity, price, priceCurrency, currency, amount, priceChangePct } = transaction
  const { exchangeRate, fee, tax, taxCurrency, saleProfit, parts } = transaction
  const isDividend = type === 'DIVIDEND'
  const isMerged = parts.length > 1

  return (
    <>
      <DialogTitle>{name(transaction)}</DialogTitle>
      <div className="flex items-center gap-3.5">
        <InstrumentTile id={instrument.id} name={instrument.name} />
        <div className="min-w-0 leading-snug">
          <p className="font-semibold break-words">{instrument.name}</p>
          <p className="text-sm text-muted-foreground">
            {format.longDate(date)}, {accountName}
          </p>
        </div>
      </div>
      <p className={`figure-mid ${amountTone(transaction)}`}>
        {format.change(signedAmount(transaction))}{' '}
        <span className="text-base tracking-normal text-muted-foreground">{main}</span>
      </p>
      {isMerged && <p className="text-muted-foreground">{t('instruments.merged', { count: parts.length })}</p>}
      <dl className="divide-y">
        {quantity !== null && (
          <SumLine name={t(isDividend ? 'instruments.sharesHeld' : 'instruments.shares')} plain>
            {format.quantity(quantity)}
          </SumLine>
        )}
        {price !== null && priceCurrency !== null && (
          <SumLine name={t(isDividend ? 'instruments.perShare' : isMerged ? 'instruments.averagePrice' : 'instruments.price')} plain>
            {format.price(price, priceCurrency)}
          </SumLine>
        )}
        {type === 'SELL' && (
          <SumLine name={t('instruments.saleProfit')} tone={toneOf(saleProfit)} plain>
            {saleProfit === null ? t('instruments.saleProfitUnknown') : format.change(saleProfit)}
          </SumLine>
        )}
        {priceChangePct !== null && (
          <SumLine name={t('instruments.priceSince')} tone={toneOf(priceChangePct)} plain>
            {format.percentChange(priceChangePct)}
          </SumLine>
        )}
        {currency !== main && (
          <SumLine name={t('instruments.onAccount')} plain>
            {format.money(amount)} {currency}
          </SumLine>
        )}
        {currency !== main && exchangeRate !== null && (
          <SumLine name={t('instruments.exchangeRate')} plain>
            1 {currency} = {format.rate(exchangeRate)} {main}
          </SumLine>
        )}
        {Number(fee) > 0 && (
          <SumLine name={t('instruments.fee')} plain>
            {format.money(fee)} {currency}
          </SumLine>
        )}
        {Number(tax) > 0 && (
          <SumLine name={t('instruments.tax')} plain>
            {format.money(tax)} {taxCurrency ?? currency}
          </SumLine>
        )}
        {importId !== null && (
          <SumLine name={t('instruments.cameFrom')} plain>
            <Link
              className="inline-flex min-h-11 items-center text-primary hover:underline desktop:min-h-0"
              to={`/investments/accounts/${accountId}/imports/${importId}`}
            >
              {t('instruments.importedFile')}
            </Link>
          </SumLine>
        )}
      </dl>
      {children}
    </>
  )
}
