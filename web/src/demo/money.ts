/** What one unit costs in PLN. Everything here is in PLN, and only shown in the main currency someone chose. */
const plnRates: Record<string, number> = { PLN: 1, EUR: 4.3, USD: 3.7 }

export const converter = (currency: string | null) => {
  const rate = plnRates[currency ?? 'PLN'] ?? 1
  return (pln: number) => (pln / rate).toFixed(2)
}

/** What someone typed in their main currency, in PLN */
export const plnFrom = (amount: number, currency: string) => round(amount * (plnRates[currency] ?? 1))

export const pln = (amount: number) => amount.toFixed(2)

export const round = (amount: number) => Math.round(amount * 100) / 100

/** 12.34 for 12.34%, or nothing when there was nothing to compare with */
export const percentOf = (part: number, whole: number) => (whole < 1 ? null : ((part / whole) * 100).toFixed(2))

export const sum = (amounts: number[]) => amounts.reduce((all, amount) => all + amount, 0)
