import type { Transaction } from '@/api/instruments'
import { kindOf } from '@/lib/transactions'

/** Transactions of one kind on one day and account, such as an order filled in parts, shown as one. */
export type Merged = Transaction & {
  /** The newest first. One when nothing was merged. */
  parts: Transaction[]
}

type Amount = string | null

// Null is unknown, so it makes the total unknown too
const sum = (amounts: Amount[]): Amount =>
  amounts.some((each) => each === null) ? null : String(amounts.reduce((total, each) => total + Number(each), 0))

// For fees and taxes null means there was none
const sumOfSome = (amounts: Amount[]): Amount =>
  amounts.every((each) => each === null) ? null : sum(amounts.map((each) => each ?? '0'))

const same = <Each>(values: Each[]): Each | null => (values.every((each) => each === values[0]) ? values[0]! : null)

const merge = (parts: Transaction[]): Merged => {
  const [newest] = parts as [Transaction, ...Transaction[]]
  if (parts.length === 1) return { ...newest, parts }

  const isDividend = kindOf(newest) === 'DIVIDEND'
  const priceCurrency = same(parts.map((each) => each.priceCurrency))
  const quantity = isDividend ? same(parts.map((each) => each.quantity)) : sum(parts.map((each) => each.quantity))
  const prices = parts.map((each) => each.price)
  const costs = parts.map(({ quantity, price }) => (quantity === null || price === null ? null : Number(quantity) * Number(price)))
  const cost = costs.some((each) => each === null) ? null : costs.reduce<number>((total, each) => total + each!, 0)

  // A dividend's price is per share, so two of them on the same shares add up
  const price = () => {
    if (priceCurrency === null) return null
    if (isDividend) return quantity === null ? null : sum(prices)
    return quantity === null || cost === null || Number(quantity) === 0 ? null : String(cost / Number(quantity))
  }

  // Weighted by what each cost, it's the same as the change since the average price
  const priceChangePct = () => {
    const changes = parts.map((each) => each.priceChangePct)
    if (cost === null || cost === 0 || changes.some((each) => each === null)) return null
    return String(changes.reduce((total, each, index) => total + Number(each) * costs[index]!, 0) / cost)
  }

  return {
    ...newest,
    quantity,
    price: price(),
    priceCurrency,
    amount: sum(parts.map((each) => each.amount)) ?? newest.amount,
    currency: same(parts.map((each) => each.currency)) ?? newest.currency,
    convertedAmount: sum(parts.map((each) => each.convertedAmount)),
    exchangeRate: same(parts.map((each) => each.exchangeRate)),
    fee: sumOfSome(parts.map((each) => each.fee)),
    tax: sumOfSome(parts.map((each) => each.tax)),
    taxCurrency: same(parts.map((each) => each.taxCurrency)),
    priceChangePct: priceChangePct(),
    saleProfit: sum(parts.map((each) => each.saleProfit)),
    importId: same(parts.map((each) => each.importId)),
    parts,
  }
}

/** Keeps the order, so the newest stay first. */
export const mergeSameDay = (transactions: Transaction[]): Merged[] => {
  const groups = new Map<string, Transaction[]>()
  for (const transaction of transactions) {
    // Shares moved to another broker aren't part of a sale
    const kind = transaction.type === 'TRANSFER_OUT' ? transaction.type : kindOf(transaction)
    const key = `${transaction.date} ${kind} ${transaction.accountId}`
    const group = groups.get(key)
    if (group) group.push(transaction)
    else groups.set(key, [transaction])
  }
  return [...groups.values()].map(merge)
}

/** Also finds a merged transaction by the id of one of its parts, as in an older link. */
export const findMerged = (merged: Merged[], id: string | undefined) =>
  merged.find((each) => each.parts.some((part) => part.id === id))
