import type { BankTransaction, Category } from '@/api/banking'
import type { Rule } from '@/api/rules'
import { missing, type Answers } from './answers'

export type RulePlan = { field: Rule['matchField']; pattern: string; name?: string; direction?: 'INBOUND' | 'OUTBOUND'; code: string }

type Fitting = Pick<Rule, 'matchField' | 'matchPattern' | 'direction'>

const digits = (text: string | null) => (text ?? '').replace(/\D/g, '')

/** As the backend's Categoriser compares them */
const fits = ({ matchField, matchPattern, direction }: Fitting, { payee, merchantName, description, counterpartyAccount, ...each }: BankTransaction) => {
  if (direction && direction !== each.direction) return false
  const words = matchPattern.toLowerCase()
  const says = (text: string | null) => (text ?? '').toLowerCase().includes(words)
  if (matchField === 'PAYEE') return payee?.toLowerCase() === words
  if (matchField === 'ACCOUNT') return digits(matchPattern) !== '' && digits(counterpartyAccount) === digits(matchPattern)
  return (matchField !== 'MERCHANT' && says(description)) || (matchField !== 'DESCRIPTION' && says(merchantName))
}

type Bank = {
  plans: RulePlan[]
  categories: Category[]
  transactions: BankTransaction[]
  put: (transaction: BankTransaction, category: Category | undefined, status: BankTransaction['categorizationStatus']) => void
  createdAt: string
}

/** The user's rules. Changing one sorts again what they sorted, but never what the user chose. */
export const rulesOf = ({ plans, categories, transactions, put, createdAt }: Bank): Answers => {
  const categoryOf = (id: unknown) => {
    const found = categories.find((each) => each.id === id)
    if (!found) throw missing('Category')
    return found
  }
  let made = 0
  const rule = (draft: Pick<Rule, 'name' | 'matchField' | 'matchPattern' | 'direction' | 'categoryId'>): Rule => ({
    ...draft, id: `rule-${++made}`, userId: 'demo', categoryName: categoryOf(draft.categoryId).name, amountMin: null, amountMax: null,
    priority: 0, payments: 0, active: true, createdAt, updatedAt: createdAt,
  })
  const rules = plans.map(({ field, pattern, name = pattern, direction = null, code }) =>
    rule({ name, matchField: field, matchPattern: pattern, direction, categoryId: categories.find((each) => each.code === code || each.id === code)!.id }),
  )

  const chosen = (transaction: BankTransaction) => transaction.categorizationStatus === 'MANUAL' || transaction.repays !== null
  const firstFor = (transaction: BankTransaction, among: Rule[]) => among.find((each) => fits(each, transaction))
  const sortBy = (changed: Rule) => {
    for (const each of transactions) if (!chosen(each) && firstFor(each, rules) === changed) put(each, categoryOf(changed.categoryId), 'AUTO')
  }
  const find = (id: string | undefined) => {
    const found = rules.find((each) => each.id === id)
    if (!found) throw missing('Rule')
    return found
  }
  const draftOf = (body: Record<string, unknown>) => ({
    name: String(body.name),
    matchField: body.matchField as Rule['matchField'],
    matchPattern: String(body.matchPattern),
    direction: (body.direction as string | undefined) ?? null,
    categoryId: String(body.categoryId),
  })

  return {
    'GET /transaction-rules': () => {
      // A rule goes with its category
      const left = rules.filter(({ categoryId }) => categories.some(({ id }) => id === categoryId))
      return left.map((each) => ({
        ...each,
        categoryName: categoryOf(each.categoryId).name,
        payments: transactions.filter((transaction) => firstFor(transaction, left) === each).length,
      }))
    },
    'POST /transaction-rules': ({ body }) => {
      const added = rule(draftOf(body))
      rules.push(added)
      sortBy(added)
      return added
    },
    'POST /transaction-rules/preview': ({ body }) => {
      const draft = draftOf(body)
      const at = rules.findIndex(({ id }) => id === body.ruleId)
      const before = at < 0 ? rules : rules.slice(0, at)
      const fitting = transactions.filter((each) => fits(draft, each)).toSorted((a, b) => b.bookingDate.localeCompare(a.bookingDate))
      const others = fitting.filter(({ categoryId }) => categoryId !== draft.categoryId)
      const changes = others.filter((each) => !chosen(each) && !firstFor(each, before)).length
      return {
        fits: fitting.length,
        already: fitting.length - others.length,
        changes,
        kept: others.filter(({ categorizationStatus }) => categorizationStatus === 'MANUAL').length,
        newest: fitting.slice(0, 5),
      }
    },
    'PATCH /transaction-rules/*': ({ path: [id], body }) => {
      const changed = Object.assign(find(id), draftOf(body))
      sortBy(changed)
      return changed
    },
    'DELETE /transaction-rules/*': ({ path: [id] }) => {
      rules.splice(rules.indexOf(find(id)), 1)
    },
  }
}
