import { useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { useAmountsHidden } from './hiddenAmounts'

type Amount = string | number | null

/** Also what a service doesn't send yet, because the app can be newer than it for a moment */
const isUnknown = (value: Amount): value is null => (value ?? null) === null

/** Stands in for an unknown amount. Never show 0 instead. */
export const unknown = '–'
const hiddenAmount = '••••'

// A real minus sign is as wide as a plus, so columns line up
const withMinus = (text: string) => text.replace('-', '−')

export const createFormat = (chosenLanguage: string, hidden: boolean) => {
  // Days before months, as in Polish
  const language = chosenLanguage === 'en' ? 'en-GB' : chosenLanguage

  const number = (value: number, options: Intl.NumberFormatOptions) =>
    withMinus(new Intl.NumberFormat(language, { useGrouping: 'always', ...options }).format(value))

  const digits = (count: number) => ({ minimumFractionDigits: count, maximumFractionDigits: count })

  const amount = (value: Amount, options: Intl.NumberFormatOptions) => {
    if (isUnknown(value)) return unknown
    return hidden ? hiddenAmount : number(Number(value), options)
  }

  const date = (iso: string, options: Intl.DateTimeFormatOptions) =>
    new Intl.DateTimeFormat(language, options).format(new Date(iso.length === 10 ? `${iso}T00:00` : iso))

  return {
    hidden,
    /** 1,234.56 */
    money: (value: Amount, decimals = 2) => amount(value, digits(decimals)),
    /** +1,234.56 */
    change: (value: Amount, decimals = 2) => amount(value, { ...digits(decimals), signDisplay: 'exceptZero' }),
    /** 12.5k, for the side of a chart */
    short: (value: number) => (hidden ? '••' : number(value, { notation: 'compact', maximumFractionDigits: 3 })),
    /** 238 or 0.25, for the side of a price chart. Not hidden either. */
    axisPrice: (value: number) => number(value, { maximumFractionDigits: 4 }),
    /** 12.345, without zeros at the end */
    quantity: (value: string) => amount(value, { maximumFractionDigits: 4 }),
    /** 6.3, for something that isn't an amount */
    decimal: (value: number) => number(value, { maximumFractionDigits: 1 }),
    /** What one share costs. Not hidden, because it's public. */
    price: (value: string | number, currency: string) =>
      number(Number(value), {
        style: 'currency',
        currency,
        currencyDisplay: language === 'pl' ? 'symbol' : 'code',
        minimumFractionDigits: 2,
        // Units of a fund can cost a fraction of a złoty
        maximumFractionDigits: Math.abs(Number(value)) < 1 ? 4 : 2,
      }),
    /** The same without the currency, where the page says which one it is */
    plainPrice: (value: string | number) =>
      number(Number(value), { minimumFractionDigits: 2, maximumFractionDigits: Math.abs(Number(value)) < 1 ? 4 : 2 }),
    /** 4.2712 */
    rate: (value: string) => number(Number(value), { maximumFractionDigits: 4 }),
    /** +5.4%, from 5.4 */
    percentChange: (value: Amount) =>
      isUnknown(value) ? unknown : number(Number(value) / 100, { style: 'percent', ...digits(1), signDisplay: 'exceptZero' }),
    /** 5.4%, from 0.054 */
    share: (value: number) => number(value, { style: 'percent', ...digits(1) }),
    /** 20%, from 0.2, for the side of a chart */
    percent: (value: number) => number(value, { style: 'percent', maximumFractionDigits: 1 }),
    /** 5 Mar 2026 */
    date: (iso: string) => date(iso, { day: 'numeric', month: 'short', year: 'numeric' }),
    /** Thursday, 5 March 2026 */
    longDate: (iso: string) => date(iso, { dateStyle: 'full' }),
    /** 17 December, and the year when it isn't this one */
    day: (iso: string, now = new Date()) =>
      date(iso, { day: 'numeric', month: 'long', year: iso.slice(0, 4) === String(now.getFullYear()) ? undefined : 'numeric' }),
    dayAndMonth: (iso: string) => date(iso, { day: 'numeric', month: 'short' }),
    month: (iso: string) => date(iso, { month: 'short' }),
    monthAndYear: (iso: string) => date(iso, { month: 'long', year: 'numeric' }),
    /** 1–17 Nov, 16 Nov – 15 Dec, and the year when it isn't this one */
    days: (from: string, to: string, now = new Date()) => {
      const year = to.slice(0, 4) === String(now.getFullYear()) ? undefined : 'numeric'
      const last = date(to, { day: 'numeric', month: 'short', year })
      if (from.slice(0, 7) === to.slice(0, 7)) return `${Number(from.slice(8))}–${last}`
      return `${date(from, { day: 'numeric', month: 'short', year: from.slice(0, 4) === to.slice(0, 4) ? undefined : 'numeric' })} – ${last}`
    },
    /** XTB and Trading 212 */
    list: (names: string[]) => new Intl.ListFormat(language).format(names),
    dateTime: (iso: string) => date(iso, { dateStyle: 'medium', timeStyle: 'short' }),
    /** 2 hours ago, yesterday, and the date after a week */
    ago: (iso: string, now = new Date()) => {
      const seconds = Math.round((new Date(iso).getTime() - now.getTime()) / 1000)
      const relative = new Intl.RelativeTimeFormat(language, { numeric: 'auto' })
      if (seconds > -60) return relative.format(0, 'second')
      if (seconds > -3600) return relative.format(Math.round(seconds / 60), 'minute')
      if (seconds > -86400) return relative.format(Math.round(seconds / 3600), 'hour')
      if (seconds > -7 * 86400) return relative.format(Math.round(seconds / 86400), 'day')
      return date(iso, { day: 'numeric', month: 'short', year: 'numeric' })
    },
  }
}

export type Format = ReturnType<typeof createFormat>

/** Numbers and dates in the user's language, with amounts hidden when they asked for that. */
export const useFormat = (): Format => {
  const { language } = useTranslation().i18n
  const hidden = useAmountsHidden()
  return useMemo(() => createFormat(language, hidden), [language, hidden])
}

/** A name in the middle of a sentence */
export const lowerFirst = (text: string) => text.charAt(0).toLowerCase() + text.slice(1)

/** Green for a gain and red for a loss. The text itself always has a sign too. */
export const toneOf = (value: Amount) => {
  if (isUnknown(value) || Number(value) === 0) return 'text-muted-foreground'
  return Number(value) > 0 ? 'text-profit' : 'text-loss'
}

/** The backend sends amounts as text. An unknown one stays null. */
export const toNumber = (amount: string | null) => (amount === null ? null : Number(amount))
