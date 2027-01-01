type Day = { date: string; value: string | null; withoutEarnings?: string | null }

/** A round number close under an amount: steps of 5,000 up to 50,000, then of 10,000 up to 100,000, and so on */
export const roundUnder = (amount: number) => {
  if (amount < 1000) return 0
  const size = 10 ** Math.floor(Math.log10(amount))
  const step = amount < 5 * size ? size / 2 : size
  return Math.floor(amount / step) * step
}

/** The last round number the net worth passed and still has, with the day it first did */
export const passedOn = (days: Day[]) => {
  const now = Number(days.at(-1)?.value ?? 0)
  const mark = roundUnder(now)
  const day = mark > 0 && days.find(({ value }) => Number(value ?? 0) >= mark)
  // On the first day it wasn't passed, it was there already
  return day && day !== days[0] ? { mark, date: day.date } : undefined
}

/**
 * How many months in a row something was put in, up to this month or the last one, as this one isn't over. What was put
 * in is what the investments would be worth without their earnings.
 */
export const monthsInARow = (days: Day[]) => {
  const months = new Map<string, number>()
  let before = 0
  for (const { date, withoutEarnings } of days) {
    if (withoutEarnings == null) continue
    const month = date.slice(0, 7)
    months.set(month, (months.get(month) ?? 0) + Number(withoutEarnings) - before)
    before = Number(withoutEarnings)
  }
  const added = [...months.values()].map((amount) => amount > 0.005)
  if (added.length && !added.at(-1)) added.pop()
  return added.length - 1 - added.lastIndexOf(false)
}
