import { useSyncExternalStore } from 'react'

/** What every amount can be shown in. Polish tax limits stay in PLN, because the law sets them in PLN. */
export const mainCurrencies = ['PLN', 'EUR', 'USD'] as const

export type MainCurrency = (typeof mainCurrencies)[number]

const key = 'mainCurrency'
const listeners = new Set<() => void>()

const read = (): MainCurrency => mainCurrencies.find((each) => each === localStorage.getItem(key)) ?? 'PLN'

const subscribe = (listener: () => void) => {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** Kept in this browser, like the other settings. Every page changes with it. */
export const setMainCurrency = (currency: MainCurrency) => {
  localStorage.setItem(key, currency)
  listeners.forEach((listener) => listener())
}

export const useMainCurrency = () => useSyncExternalStore(subscribe, read)
