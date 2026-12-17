import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useOutletContext, useParams } from 'react-router'
import type { InstrumentPosition } from '@/api/instruments'
import { Fact, Facts } from '@/components/Facts'
import { InstrumentTile } from '@/components/InstrumentTile'
import { SidePanel } from '@/components/SidePanel'
import { DialogTitle } from '@/components/ui/dialog'
import { toneOf, useFormat } from '@/lib/format'
import { amountTone, signedAmount } from '@/lib/transactions'
import { useTransactionName } from '@/lib/useTransactionName'

/** What the instrument's page gives to the windows over it. */
export type InstrumentContext = {
  position: InstrumentPosition
  accountName: (id: string) => string
  linkBack: string
}

/** All the details of one transaction. */
export const TransactionPanel = () => {
  const { t } = useTranslation()
  const format = useFormat()
  const name = useTransactionName()
  const navigate = useNavigate()
  const { transactionId } = useParams()
  const { position, accountName, linkBack } = useOutletContext<InstrumentContext>()

  const transaction = position.transactions.find(({ id }) => id === transactionId)
  // For example when its account was just left out
  if (!transaction) return null

  const { type, date, accountId, importId, quantity, price, priceCurrency, currency, amount, priceChangePct } = transaction
  const { exchangeRate, fee, tax, taxCurrency } = transaction
  const isDividend = type === 'DIVIDEND'

  return (
    <SidePanel onClose={() => navigate(linkBack, { replace: true, preventScrollReset: true })}>
      <InstrumentTile id={position.instrumentId} name={position.name} size="large" />
      <div>
        <DialogTitle>
          {name(transaction)} {position.ticker ?? position.name}
        </DialogTitle>
        <p className={`mt-2 text-4xl font-light tracking-tight ${amountTone(transaction)}`}>
          {format.change(signedAmount(transaction))}{' '}
          <span className="text-base font-normal tracking-normal text-muted-foreground">{t('investments.currency')}</span>
        </p>
        <p className="mt-2 text-muted-foreground">{format.longDate(date)}</p>
      </div>
      <div>
        <h3 className="mb-1 text-sm font-semibold">{t('instruments.details')}</h3>
        <Facts>
          {quantity !== null && (
            <Fact name={t(isDividend ? 'instruments.sharesHeld' : 'instruments.shares')}>{format.quantity(quantity)}</Fact>
          )}
          {price !== null && priceCurrency !== null && (
            <Fact name={t(isDividend ? 'instruments.perShare' : 'instruments.price')}>
              {format.price(price, priceCurrency)}
            </Fact>
          )}
          {priceChangePct !== null && (
            <Fact name={t('instruments.priceSince')} className={toneOf(priceChangePct)}>
              {format.percentChange(priceChangePct)}
            </Fact>
          )}
          {currency !== 'PLN' && (
            <>
              <Fact name={t('instruments.onAccount')}>
                {format.money(amount)} {currency}
              </Fact>
              {exchangeRate !== null && (
                <Fact name={t('instruments.exchangeRate')}>
                  1 {currency} = {format.rate(exchangeRate)} PLN
                </Fact>
              )}
            </>
          )}
          {Number(fee) > 0 && (
            <Fact name={t('instruments.fee')}>
              {format.money(fee)} {currency}
            </Fact>
          )}
          {Number(tax) > 0 && (
            <Fact name={t('instruments.tax')}>
              {format.money(tax)} {taxCurrency ?? currency}
            </Fact>
          )}
          <Fact name={t('investments.account')}>{accountName(accountId)}</Fact>
          {importId !== null && (
            <Fact name={t('instruments.cameFrom')}>
              <Link className="text-primary hover:underline" to={`/investments/accounts/${accountId}/imports/${importId}`}>
                {t('instruments.importedFile')}
              </Link>
            </Fact>
          )}
        </Facts>
      </div>
    </SidePanel>
  )
}
