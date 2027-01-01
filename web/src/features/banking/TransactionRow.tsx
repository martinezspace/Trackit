import { useTranslation } from 'react-i18next'
import type { To } from 'react-router'
import type { BankTransaction } from '@/api/banking'
import { CategoryIcon } from '@/components/CategoryIcon'
import { ListRow } from '@/components/ListRow'
import { categoryName, transactionTitle } from '@/lib/categoryLook'
import { useFormat } from '@/lib/format'
import { useMainCurrency } from '@/lib/mainCurrency'
import { signedAmount, toneOfTransaction } from './amounts'
import { usePaidBackText } from './usePaidBackText'

type Amount = Pick<BankTransaction, 'amount' | 'direction' | 'currency'>

/** With a sign, and with the account's currency when it isn't the main one. */
export const TransactionAmount = ({ transaction }: { transaction: Amount }) => {
  const format = useFormat()
  const main = useMainCurrency()
  return (
    <>
      {format.change(signedAmount(transaction))}
      {transaction.currency !== main && <span className="text-sm font-normal text-muted-foreground"> {transaction.currency}</span>}
    </>
  )
}

type Props = {
  transaction: BankTransaction
  /** Worth naming only when there's more than one */
  accountName?: string
  to: To
}

/** Opens the transaction, to see it whole and change its category. */
export const TransactionRow = ({ transaction, accountName, to }: Props) => {
  const { t } = useTranslation()
  const paidBack = usePaidBackText()(transaction.paidBack)
  // What pays back an expense goes with it, so it needs no category
  const sorted = Boolean(transaction.categoryId || transaction.repays)
  const category = transaction.repays
    ? t('banking.paysBackShort', { title: transaction.repays.title ?? t('banking.transaction') })
    : transaction.categoryId
      ? categoryName({ code: transaction.categoryCode, name: transaction.categoryName ?? '' }, t)
      : t('categories.none')
  const more = [paidBack, transaction.personal && t('household.personal')].filter(Boolean).join(', ')

  return (
    <ListRow
      icon={<CategoryIcon code={transaction.categoryCode} own={sorted && !transaction.categoryCode} />}
      name={transactionTitle(transaction)}
      detail={
        <>
          <span className={sorted ? '' : 'text-primary'}>{category}</span>
          {more && `, ${more}`}
          {accountName && <span className="desktop:hidden">, {accountName}</span>}
        </>
      }
      aside={accountName && <span className="block w-40 truncate max-desktop:hidden">{accountName}</span>}
      value={
        // As wide in every row, so that the accounts before it are in a column
        <span className={accountName ? 'block desktop:min-w-24' : ''}>
          <TransactionAmount transaction={transaction} />
        </span>
      }
      tone={toneOfTransaction(transaction)}
      to={to}
    />
  )
}
