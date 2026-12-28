import { today } from '@/lib/netWorth'

export const addDays = (day: string, count: number) => {
  const date = new Date(`${day}T00:00:00Z`)
  date.setUTCDate(date.getUTCDate() + count)
  return date.toISOString().slice(0, 10)
}

/** How long the made-up past is. It ends today, so that the demo never looks old. */
const pastDays = 910

/** Every day of the past, oldest first. Amounts are kept in arrays with one place for each. */
export const days = Array.from({ length: pastDays + 1 }, (_, index) => addDays(today(), index - pastDays))

export const lastDay = days.length - 1

const places = new Map(days.map((day, index) => [day, index]))

/** The place of a day in the arrays. A day outside the past is taken to its nearest end. */
export const placeOf = (day: string) => places.get(day) ?? (day < days[0]! ? 0 : lastDay)

/** The places of one day of every month, such as each 10th */
export const everyMonthOn = (dayOfMonth: number) =>
  days.flatMap((day, index) => (Number(day.slice(8)) === dayOfMonth ? [index] : []))

export const isWeekend = (index: number) => [0, 6].includes(new Date(`${days[index]!}T00:00:00Z`).getUTCDay())

/** Random-looking numbers from 0 to 1 that are the same every time for the same seed */
export const randomFrom = (seed: number) => {
  let state = seed
  return () => {
    state = (state + 0x6d2b79f5) | 0
    let mixed = Math.imul(state ^ (state >>> 15), 1 | state)
    mixed = (mixed + Math.imul(mixed ^ (mixed >>> 7), 61 | mixed)) ^ mixed
    return ((mixed ^ (mixed >>> 14)) >>> 0) / 4294967296
  }
}
