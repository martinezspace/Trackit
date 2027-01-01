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
import { circleColours } from './circleColours'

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

// Each colour stays with its category, whatever the amounts
const colours: Record<string, string> = {
  HOUSING: 'var(--chart-1)',
  GROCERIES: 'var(--chart-2)',
  EATING_OUT: 'var(--chart-3)',
  SHOPPING: 'var(--chart-4)',
  BILLS: 'var(--chart-5)',
}

/**
 * The colour of each of the biggest categories, five at most. The usual ones always have their own, and what's left goes
 * to the others, so that a big one is never hidden among the rest.
 */
export const categoryColours = (biggestFirst: { key: string; code: string | null | undefined }[]) => {
  const shown = biggestFirst.slice(0, circleColours.length)
  const own = new Map(shown.flatMap(({ key, code }) => (code && colours[code] ? [[key, colours[code]] as const] : [])))
  const free = circleColours.filter((colour) => ![...own.values()].includes(colour))
  return new Map(shown.map(({ key }) => [key, own.get(key) ?? free.shift()!]))
}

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
