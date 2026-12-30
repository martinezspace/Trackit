import {
  ArrowLeftRight,
  Banknote,
  Briefcase,
  Car,
  CircleDashed,
  Tag,
  CircleEllipsis,
  CirclePlus,
  Clapperboard,
  HeartPulse,
  House,
  Landmark,
  Percent,
  Plane,
  Receipt,
  Repeat,
  ShoppingBag,
  ShoppingCart,
  TrendingUp,
  Undo2,
  Users,
  Utensils,
  Zap,
  type LucideIcon,
} from 'lucide-react'
import type { TFunction } from 'i18next'
import type { BankTransaction, Category } from '@/api/banking'
import { categoryName } from '@/lib/categories'

export { categoryName }

const icons: Record<string, LucideIcon> = {
  GROCERIES: ShoppingCart,
  EATING_OUT: Utensils,
  TRANSPORT: Car,
  HOUSING: House,
  BILLS: Zap,
  SHOPPING: ShoppingBag,
  HEALTH: HeartPulse,
  ENTERTAINMENT: Clapperboard,
  SUBSCRIPTIONS: Repeat,
  TRAVEL: Plane,
  CASH: Banknote,
  FAMILY_FRIENDS: Users,
  FEES: Receipt,
  TAXES: Landmark,
  OTHER_SPENDING: CircleEllipsis,
  SALARY: Briefcase,
  REFUNDS: Undo2,
  INTEREST: Percent,
  OTHER_INCOME: CirclePlus,
  INVESTING: TrendingUp,
  OWN_TRANSFER: ArrowLeftRight,
}

// Each colour stays with its category, whatever the amounts. The rest share one, and the circle adds them up.
const colours: Record<string, string> = {
  HOUSING: 'var(--chart-1)',
  GROCERIES: 'var(--chart-2)',
  EATING_OUT: 'var(--chart-3)',
  TRANSPORT: 'var(--chart-4)',
  BILLS: 'var(--chart-5)',
  SHOPPING: 'var(--chart-6)',
}

export const restColour = 'var(--chart-rest)'

export const hasOwnColour = (code: string | null | undefined) => Boolean(code && colours[code])

export const colourOf = (code: string | null | undefined) => (code && colours[code]) || restColour

/** A category every user has by its code, one of the user's own as a tag, and none as an empty circle */
export const iconOf = (code: string | null | undefined, own = false): LucideIcon =>
  (code && icons[code]) || (own ? Tag : CircleDashed)

/** Money received in one lowers its spending, instead of counting as income. The same as the backend's CategoryKind. */
export const isForSpending = (category: Pick<Category, 'code' | 'type'> | undefined) =>
  category?.type === 'DEBIT' || category?.code === 'FAMILY_FRIENDS'

/** Who it's with, as the backend cleans it. Without anyone, the bank's description has to do. */
export const transactionTitle = ({
  payee,
  merchantName,
  description,
}: Pick<BankTransaction, 'payee' | 'merchantName' | 'description'>) => payee ?? merchantName ?? description ?? ''

type Remembered = Pick<BankTransaction, 'counterpartyAccount' | 'payee'>

const accountEnd = ({ counterpartyAccount }: Remembered) => {
  const digits = counterpartyAccount?.replace(/\D/g, '') ?? ''
  return digits.length >= 4 ? digits.slice(-4) : undefined
}

/** What "remember" means for a transaction: every one with the other account, or with the same shop or person. */
export const rememberText = (t: TFunction, transaction: Remembered): string | undefined => {
  const end = accountEnd(transaction)
  if (end) return t('banking.rememberAccount', { end })
  if (transaction.payee) return t('banking.rememberFor', { merchant: transaction.payee })
  return undefined
}

/** The same for a group of them, which are all sorted at once. */
export const rememberAllText = (t: TFunction, transaction: Remembered, count: number): string => {
  const end = accountEnd(transaction)
  if (end) return t('banking.sortAllAccount', { count, end })
  return t('banking.sortAllFor', { count, payee: transaction.payee ?? '' })
}

type Named = { code: string | null; name: string | null }

/** What a household category is called: in the user's language, or as its owner wrote it */
export const householdCategoryName = (t: TFunction, { code, name }: Named) =>
  categoryName(code || name ? { code, name: name ?? '' } : undefined, t)
