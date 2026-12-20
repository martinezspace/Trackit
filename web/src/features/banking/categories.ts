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
  Utensils,
  Zap,
  type LucideIcon,
} from 'lucide-react'
import type { TFunction } from 'i18next'
import type { BankTransaction, Category } from '@/api/banking'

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

/** The other party says the most. Without one, the bank's description has to do. */
export const transactionTitle = ({ merchantName, description }: Pick<BankTransaction, 'merchantName' | 'description'>) =>
  merchantName ?? description ?? ''

/** The categories every user has are named in the user's language, the user's own as they wrote them. */
export const categoryName = (category: Pick<Category, 'code' | 'name'> | undefined, t: TFunction) => {
  if (!category) return t('categories.none')
  return category.code ? t(`categories.${category.code}` as 'categories.none') : category.name
}

/** What "remember" means for a transaction: every one with the other account, or with the same shop or person. */
export const rememberText = (
  t: TFunction,
  { counterpartyAccount, merchantName }: { counterpartyAccount: string | null; merchantName: string | null },
): string | undefined => {
  const digits = counterpartyAccount?.replace(/\D/g, '') ?? ''
  if (digits.length >= 4) return t('banking.rememberAccount', { end: digits.slice(-4) })
  if (merchantName?.trim()) return t('banking.rememberFor', { merchant: merchantName.trim() })
  return undefined
}
