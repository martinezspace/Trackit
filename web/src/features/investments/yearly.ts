import type { AccountType } from '@/api/accounts'
import type { Portfolio } from '@/api/portfolio'
import type { AccountRow } from './rows'

/** Kinds of account with a limit of what can be paid in within a year */
export const limited: AccountType[] = ['IKE', 'IKZE', 'PPE']

/** Whether any of the accounts has a yearly limit, or a tax-free amount */
export const haveLimits = (rows: AccountRow[], { oki }: Portfolio) =>
  Boolean(oki) || rows.some(({ account }) => limited.includes(account.accountType))
