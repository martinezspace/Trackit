import type { AccountType } from '@/api/accounts'

/** In the order they're offered when adding an account. */
export const accountTypes: AccountType[] = ['BROKERAGE', 'IKE', 'IKZE', 'OKI', 'PPK', 'PPE', 'EMPLOYEE_PLAN', 'OTHER']

// The most that can be paid in during one calendar year, in PLN. The minister announces each year's amount in
// Monitor Polski in the autumn before. A missing year hasn't been announced yet, so no limit is shown for it.
const yearlyLimits: Partial<Record<AccountType, Record<number, number>>> = {
  IKE: { 2025: 26_019, 2026: 28_260, 2027: 30_099 },
  IKZE: { 2025: 10_407.6, 2026: 11_304, 2027: 12_039.6 },
  PPE: { 2026: 42_390, 2027: 45_148.5 },
}

// IKZE allows more to people who run a business
const businessLimits: Record<number, number> = { 2025: 15_611.4, 2026: 16_956, 2027: 18_059.4 }

export type YearlyLimit = { limit: number; forBusiness?: number }

export const yearlyLimit = (type: AccountType, year: number): YearlyLimit | null => {
  const limit = yearlyLimits[type]?.[year]
  if (limit === undefined) return null
  return type === 'IKZE' ? { limit, forBusiness: businessLimits[year] } : { limit }
}
