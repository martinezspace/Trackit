import { Users } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { HouseholdOwner, HouseholdPayment } from '@/api/household'
import type { Person } from '@/api/social'
import { CategoryIcon } from '@/components/CategoryIcon'
import { ListRow } from '@/components/ListRow'
import { householdCategoryName } from '@/lib/categoryLook'
import { useFormat } from '@/lib/format'
import { ownerColours, ownerName } from '@/lib/household'
import { useMainCurrency } from '@/lib/mainCurrency'
import { useBankingLink } from './link'
import { usePaidBackText } from './usePaidBackText'

/** Who paid, as the first letter of their name in their colour */
const PaidBy = ({ owner, partner }: { owner: HouseholdOwner; partner: Person | null }) => {
  const { t } = useTranslation()
  const name = ownerName(t, owner, partner)
  return (
    <span
      className="grid size-6.5 place-items-center rounded-full text-xs font-semibold text-(--chart-ink)"
      style={{ background: ownerColours[owner] }}
      title={name}
    >
      <span className="sr-only">{t('household.paidBy', { name })}</span>
      <span aria-hidden>{owner === 'JOINT' ? <Users size={14} /> : name.charAt(0).toUpperCase()}</span>
    </span>
  )
}

/** The user's own payment opens, to change its category or keep it Personal. The partner's can only be seen. */
export const PaymentRow = ({ payment, partner }: { payment: HouseholdPayment; partner: Person | null }) => {
  const { t } = useTranslation()
  const format = useFormat()
  const main = useMainCurrency()
  const link = useBankingLink()
  const paidBack = usePaidBackText()(payment.paidBack)
  const { amount, currency, categoryCode, categoryName } = payment
  const received = Number(amount) < 0
  return (
    <ListRow
      icon={<CategoryIcon code={categoryCode} own={Boolean(categoryName)} />}
      name={payment.title ?? t('household.payment')}
      detail={
        <>
          <span className={categoryCode || categoryName ? '' : 'text-primary'}>
            {householdCategoryName(t, { code: categoryCode, name: categoryName })}
          </span>
          {paidBack && `, ${paidBack}`}
        </>
      }
      aside={<PaidBy owner={payment.paidBy} partner={partner} />}
      value={
        <span className="block desktop:min-w-24">
          {format.change(-Number(amount))}
          {currency !== main && <span className="text-sm font-normal text-muted-foreground"> {currency}</span>}
        </span>
      }
      tone={received ? 'text-profit' : ''}
      to={payment.mine ? link(`/banking/transactions/${payment.id}`) : undefined}
    />
  )
}
