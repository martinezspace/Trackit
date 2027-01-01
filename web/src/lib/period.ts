import { addDays, formatISO, isValid, isWeekend, parseISO, startOfYear, subDays, subMonths, subYears } from 'date-fns'

export const presets = ['1D', '5D', '1M', '3M', 'YTD', '1Y', 'ALL'] as const
export type Preset = (typeof presets)[number]
export type Dates = { from: string; to: string }
export type Period = Preset | Dates

const defaultPeriod: Period = 'YTD'

export const toDay = (date: Date) => formatISO(date, { representation: 'date' })

/** The day that many days from today */
export const inDays = (count: number) => toDay(addDays(new Date(), count))

const isDay = (text: string | undefined): text is string =>
  text !== undefined && /^\d{4}-\d{2}-\d{2}$/.test(text) && isValid(parseISO(text))

/** Reads a period from the page's address. Anything that isn't one becomes the default. */
export const readPeriod = (text: string | null): Period => {
  const preset = presets.find((each) => each === text)
  if (preset) return preset

  const [from, to] = text?.split('_') ?? []
  return isDay(from) && isDay(to) && from < to ? { from, to } : defaultPeriod
}

/** How a period is written in the page's address. Nothing for the default one. */
export const writePeriod = (period: Period): string | undefined => {
  if (period === defaultPeriod) return undefined
  return typeof period === 'string' ? period : `${period.from}_${period.to}`
}

const previousWorkday = (date: Date) => {
  let day = subDays(date, 1)
  while (isWeekend(day)) day = subDays(day, 1)
  return day
}

/** The day a period is compared with, and its last day. Without a first day it covers everything, without a last one it runs until today. */
export const datesOf = (period: Period, today = new Date()): Partial<Dates> => {
  if (typeof period !== 'string') return period
  switch (period) {
    case '1D':
      return { from: toDay(previousWorkday(today)) }
    case '5D':
      return { from: toDay(subDays(today, 7)) }
    case '1M':
      return { from: toDay(subMonths(today, 1)) }
    case '3M':
      return { from: toDay(subMonths(today, 3)) }
    case 'YTD':
      return { from: toDay(subDays(startOfYear(today), 1)) }
    case '1Y':
      return { from: toDay(subYears(today, 1)) }
    case 'ALL':
      return {}
  }
}
