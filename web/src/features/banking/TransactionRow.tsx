import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import type { BankTransaction } from '@/api/banking'
import { useFormat } from '@/lib/format'
import { categoryName, transactionTitle } from './categories'
import { CategoryIcon } from './CategoryIcon'
import { usePaidBackText } from './usePaidBackText'

/** In the account's own currency, with a sign, and green when money came in. */
export const TransactionAmount = ({ transaction }: { transaction: BankTransaction }) => {
  const format = useFormat()
  const inbound = transaction.direction === 'INBOUND'
  const amount = Number(transaction.amount) * (inbound ? 1 : -1)
  return (
    <span className={`shrink-0 text-right font-semibold whitespace-nowrap tabular-nums ${inbound ? 'text-profit' : ''}`}>
      {format.change(amount)} <span className="text-sm font-normal text-muted-foreground">{transaction.currency}</span>
    </span>
  )
}

type Props = { transaction: BankTransaction; accountName?: string }

/** Opens the transaction, to see it whole and change its category. */
export const TransactionRow = ({ transaction, accountName }: Props) => {
  const { t } = useTranslation()
  const { search } = useLocation()
  const paidBack = usePaidBackText()(transaction.paidBack)
  // What pays back an expense goes with it, so it needs no category
  const sorted = Boolean(transaction.categoryId || transaction.repays)
  const category = transaction.repays
    ? t('banking.paysBackShort', { title: transaction.repays.title ?? t('banking.transaction') })
    : transaction.categoryId
      ? categoryName({ code: transaction.categoryCode, name: transaction.categoryName ?? '' }, t)
      : t('categories.none')
  const title = transactionTitle(transaction)

  return (
    <li>
      <Link
        className="flex min-h-14 items-center gap-3 rounded-lg px-2 py-2 hover:bg-accent"
        to={{ pathname: `/banking/transactions/${transaction.id}`, search }}
        preventScrollReset
      >
        <CategoryIcon code={transaction.categoryCode} />
        <span className="grid min-w-0 flex-1">
          <span className="truncate font-medium" title={title}>
            {title}
          </span>
          <span className={`truncate text-sm ${sorted ? 'text-muted-foreground' : 'font-medium text-primary'}`}>
            {category}
            {paidBack && <span className="text-muted-foreground"> · {paidBack}</span>}
            {accountName && <span className="text-muted-foreground"> · {accountName}</span>}
            {transaction.personal && <span className="text-muted-foreground"> · {t('household.personal')}</span>}
          </span>
        </span>
        <TransactionAmount transaction={transaction} />
      </Link>
    </li>
  )
}
