import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Transaction } from '@/api/instruments'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { toneOf, useFormat } from '@/lib/format'
import { amountTone, filterTransactions, kindColour, kindOf, signedAmount, type Filter } from '@/lib/transactions'
import { usePriceText } from '@/lib/usePriceText'
import { useTransactionName } from '@/lib/useTransactionName'

// Deposits never belong to an instrument, and its taxes and fees are only in the full list
const filters = ['ALL', 'BUY', 'SELL', 'DIVIDEND'] as const
const shownAtFirst = 10

type Props = {
  transactions: Transaction[]
  /** Only with several accounts */
  accountName?: (id: string) => string
  filter: Filter
  onFilter: (filter: Filter) => void
  highlighted?: string
  onHighlight: (id?: string) => void
  linkTo: (transaction: Transaction) => string
}

/** Every trade and dividend, whatever the chosen period is. Each is a mark on the chart too. */
export const TransactionHistory = (props: Props) => {
  const { transactions, accountName, filter, onFilter, highlighted, onHighlight, linkTo } = props
  const { t } = useTranslation()
  const [showAll, setShowAll] = useState(false)
  const chosen = filterTransactions(transactions, filter)
  const shown = showAll ? chosen : chosen.slice(0, shownAtFirst)
  // A filter with nothing behind it is only in the way
  const used = filters.filter((each) => each === 'ALL' || each === filter || filterTransactions(transactions, each).length > 0)

  return (
    <section className="border-b px-4 pt-3 pb-5 desktop:px-7" aria-labelledby="history">
      <div className="flex min-h-12 flex-wrap items-center justify-between gap-x-5">
        <h2 id="history" className="text-lg font-semibold">
          {t('instruments.history')}
        </h2>
        {used.length > 2 && (
          <SegmentedControl
            label={t('instruments.kind')}
            options={used.map((each) => ({ value: each, text: t(`instruments.filter.${each}`) }))}
            value={filter}
            onChange={onFilter}
          />
        )}
      </div>
      {chosen.length === 0 ? (
        <p className="py-4 text-muted-foreground">{t('instruments.noneOfKind')}</p>
      ) : (
        <table className="w-full border-separate border-spacing-0">
          <thead className="text-sm text-muted-foreground max-desktop:sr-only [&_th]:border-b [&_th]:font-normal">
            <tr className="h-9">
              <th className="text-left" scope="col">
                {t('instruments.what')}
              </th>
              <th className="w-34 text-left" scope="col">
                {t('instruments.day')}
              </th>
              <th className="w-34 text-right" scope="col">
                {t('instruments.price')}
              </th>
              <th className="w-34 text-right" scope="col">
                {t('instruments.amount')}
              </th>
              <th className="w-34 text-right" scope="col">
                {t('instruments.priceSince')}
              </th>
            </tr>
          </thead>
          <tbody>
            {shown.map((transaction) => (
              <Row
                key={transaction.id}
                transaction={transaction}
                account={accountName?.(transaction.accountId)}
                to={linkTo(transaction)}
                highlighted={highlighted === transaction.id}
                onHighlight={onHighlight}
              />
            ))}
          </tbody>
        </table>
      )}
      {chosen.length > shown.length && (
        <Button variant="outline" className="mt-3.5" onClick={() => setShowAll(true)}>
          {t('instruments.showMore', { count: chosen.length - shown.length })}
        </Button>
      )}
    </section>
  )
}

type RowProps = {
  transaction: Transaction
  account?: string
  to: string
  highlighted: boolean
  onHighlight: (id?: string) => void
}

const Row = ({ transaction, account, to, highlighted, onHighlight }: RowProps) => {
  const format = useFormat()
  const name = useTransactionName()
  const { id, date, price, priceCurrency, priceChangePct } = transaction
  const priceText = usePriceText()
  const each = price === null ? null : priceText(price, priceCurrency)

  return (
    <tr
      className={`relative transition-colors [&>td]:h-13 [&>td]:border-b [&>td]:py-1.5 ${highlighted ? 'bg-accent' : ''}`}
      onPointerEnter={() => onHighlight(id)}
      onPointerLeave={() => onHighlight()}
    >
      <td className="leading-snug">
        <span className="flex items-center gap-2.5">
          {/* The same ring as on the chart */}
          <span
            className="size-2.5 shrink-0 rounded-full border-2"
            style={{ borderColor: kindColour[kindOf(transaction)] }}
            aria-hidden
          />
          <span>
            {/* The whole row can be clicked */}
            <Link className="font-medium after:absolute after:inset-0" to={to} preventScrollReset>
              {name(transaction)}
            </Link>
            {account && <span className="block text-sm text-muted-foreground max-desktop:hidden">{account}</span>}
            <span className="block text-sm text-muted-foreground desktop:hidden">
              {[format.date(date), each, account].filter(Boolean).join(', ')}
            </span>
          </span>
        </span>
      </td>
      <td className="text-muted-foreground max-desktop:hidden">{format.date(date)}</td>
      <td className="text-right text-muted-foreground max-desktop:hidden">{each}</td>
      <td className="pl-3 text-right leading-snug whitespace-nowrap">
        <span className={`block font-semibold ${amountTone(transaction)}`}>{format.change(signedAmount(transaction))}</span>
        {priceChangePct !== null && (
          <span className={`block text-sm desktop:hidden ${toneOf(priceChangePct)}`}>{format.percentChange(priceChangePct)}</span>
        )}
      </td>
      <td className={`text-right max-desktop:hidden ${toneOf(priceChangePct)}`}>
        {priceChangePct !== null && format.percentChange(priceChangePct)}
      </td>
    </tr>
  )
}
