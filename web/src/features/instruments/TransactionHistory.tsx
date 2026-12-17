import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import type { Transaction } from '@/api/instruments'
import { Panel } from '@/components/Panel'
import { SegmentedControl } from '@/components/SegmentedControl'
import { Button } from '@/components/ui/button'
import { useFormat } from '@/lib/format'
import { useTransactionName } from './useTransactionName'
import {
  amountTone,
  filters,
  filterTransactions,
  kindColour,
  kindOf,
  signedAmount,
  type Filter,
  type Kind,
} from './transactions'

const shownAtFirst = 10

type Props = {
  transactions: Transaction[]
  accountName: (id: string) => string
  filter: Filter
  onFilter: (filter: Filter) => void
  highlighted?: string
  onHighlight: (id?: string) => void
  linkTo: (transaction: Transaction) => string
}

/** Every trade and dividend, whatever the chosen period is. */
export const TransactionHistory = (props: Props) => {
  const { transactions, accountName, filter, onFilter, highlighted, onHighlight, linkTo } = props
  const { t } = useTranslation()
  const [showAll, setShowAll] = useState(false)
  const chosen = filterTransactions(transactions, filter)
  const shown = showAll ? chosen : chosen.slice(0, shownAtFirst)

  return (
    <Panel
      title={t('instruments.history')}
      action={
        <SegmentedControl
          label={t('instruments.kind')}
          options={filters.map((each) => ({
            value: each,
            text: t(`instruments.filter.${each}`),
            count: filterTransactions(transactions, each).length,
          }))}
          value={filter}
          onChange={onFilter}
        />
      }
    >
      {chosen.length === 0 && <p className="py-4 text-muted-foreground">{t('instruments.noneOfKind')}</p>}
      <ul className="divide-y">
        {shown.map((transaction) => (
          <li
            key={transaction.id}
            className={`relative -mx-2 flex min-h-15.5 items-center gap-3.25 px-2 py-2 transition-colors ${highlighted === transaction.id ? 'bg-accent' : ''}`}
            onPointerEnter={() => onHighlight(transaction.id)}
            onPointerLeave={() => onHighlight()}
          >
            <Row transaction={transaction} account={accountName(transaction.accountId)} to={linkTo(transaction)} />
          </li>
        ))}
      </ul>
      {chosen.length > shown.length && (
        <Button variant="ghost" className="justify-self-start px-0 text-primary" onClick={() => setShowAll(true)}>
          {t('instruments.showMore', { count: chosen.length - shown.length })}
        </Button>
      )}
    </Panel>
  )
}

const Row = ({ transaction, account, to }: { transaction: Transaction; account: string; to: string }) => {
  const format = useFormat()
  const name = useTransactionName()
  const { date, quantity, price, priceCurrency } = transaction
  const { t } = useTranslation()
  const kind = kindOf(transaction)

  const priceText = () => {
    if (price === null || priceCurrency === null) return null
    const each = format.price(price, priceCurrency)
    if (kind !== 'DIVIDEND') return t('instruments.at', { price: each })
    return quantity === null || format.hidden ? each : `${format.quantity(quantity)} × ${each}`
  }

  return (
    <>
      <Badge kind={kind} />
      <span className="min-w-0 flex-1">
        {/* The whole row can be clicked */}
        <Link className="block font-semibold after:absolute after:inset-0" to={to} preventScrollReset>
          {name(transaction)}
        </Link>
        <span className="block text-sm text-muted-foreground">
          {format.date(date)}, {account}
        </span>
      </span>
      <span className="hidden text-sm text-muted-foreground desktop:block">{priceText()}</span>
      <span className={`w-30 text-right font-semibold ${amountTone(transaction)}`}>
        {format.change(signedAmount(transaction))}
      </span>
    </>
  )
}

const Badge = ({ kind }: { kind: Kind }) => {
  const { t } = useTranslation()
  return (
    <span
      className="grid size-8 shrink-0 place-items-center rounded-full border-2 text-sm font-bold"
      style={{ borderColor: kindColour[kind] }}
      aria-hidden
    >
      {t(`instruments.letter.${kind}`)}
    </span>
  )
}
