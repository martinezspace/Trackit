import { storedFlag } from './storedFlag'

const hideAmounts = storedFlag('hideAmounts', false)

/** For using the app around other people. Percentages stay visible. */
export const setAmountsHidden = hideAmounts.set

export const useAmountsHidden = hideAmounts.use
